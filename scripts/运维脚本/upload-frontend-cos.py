#!/usr/bin/env python3
"""把前端构建产物（除 index.html 外的全部文件）上传到腾讯云 COS。

index.html 仍然由服务器提供；静态资源走对象存储，避免占用服务器公网带宽。

用法：
  python scripts/运维脚本/upload-frontend-cos.py                   # 增量上传（只传新增文件）
  python scripts/运维脚本/upload-frontend-cos.py --cors            # 同时配置存储桶 CORS（一次即可）
  python scripts/运维脚本/upload-frontend-cos.py --verify          # 上传后匿名校验对象可读
  python scripts/运维脚本/upload-frontend-cos.py --prune           # 删除 7 天前且当前构建不再引用的旧 assets
  python scripts/运维脚本/upload-frontend-cos.py --prune --prune-days 30

配置读取 scripts/生产发布/.env（该文件已被 *.env 规则忽略，不会提交）：
  COS_BUCKET=...
  COS_REGION=ap-chongqing
  COS_SECRET_ID=...
  COS_SECRET_KEY=...
"""

from __future__ import annotations

import argparse
import base64
import gzip
import hashlib
import hmac
import mimetypes
import sys
import time
import urllib.parse
import xml.etree.ElementTree as ET
from concurrent.futures import ThreadPoolExecutor, as_completed
from datetime import datetime, timedelta, timezone
from pathlib import Path

import requests

ROOT = Path(__file__).resolve().parents[2]
ENV_PATH = ROOT / "scripts" / "生产发布" / ".env"
DIST_DIR = ROOT / "frontend" / "dist"
# index.html 由服务器提供；version.json 也保留在服务器上，其余构建产物全部走 COS。
SKIP_FILES = {"index.html", "version.json"}

CONTENT_TYPES = {
    ".js": "application/javascript",
    ".mjs": "application/javascript",
    ".css": "text/css",
    ".json": "application/json",
    ".map": "application/json",
    ".svg": "image/svg+xml",
    ".png": "image/png",
    ".jpg": "image/jpeg",
    ".jpeg": "image/jpeg",
    ".gif": "image/gif",
    ".webp": "image/webp",
    ".ico": "image/x-icon",
    ".woff": "font/woff",
    ".woff2": "font/woff2",
    ".ttf": "font/ttf",
    ".otf": "font/otf",
    ".eot": "application/vnd.ms-fontobject",
}

# COS 不会像 Nginx 那样实时 gzip，这些文本类资源在本地预压缩后以
# Content-Encoding: gzip 存储，浏览器会透明解压，传输体积约为原来的 1/3。
GZIP_SUFFIXES = {".js", ".mjs", ".css", ".json", ".map", ".svg", ".txt", ".xml"}

CORS_XML = """<?xml version="1.0" encoding="UTF-8"?>
<CORSConfiguration>
  <CORSRule>
    <AllowedOrigin>*</AllowedOrigin>
    <AllowedMethod>GET</AllowedMethod>
    <AllowedMethod>HEAD</AllowedMethod>
    <AllowedHeader>*</AllowedHeader>
    <ExposeHeader>ETag</ExposeHeader>
    <MaxAgeSeconds>86400</MaxAgeSeconds>
  </CORSRule>
</CORSConfiguration>
"""


def load_env(path: Path) -> dict[str, str]:
    values: dict[str, str] = {}
    if not path.is_file():
        return values
    for line in path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, value = line.split("=", 1)
        values[key.strip()] = value.strip().strip('"').strip("'")
    return values


def cos_config() -> dict[str, str]:
    env = load_env(ENV_PATH)
    missing = [k for k in ("COS_BUCKET", "COS_REGION", "COS_SECRET_ID", "COS_SECRET_KEY") if not env.get(k)]
    if missing:
        raise SystemExit(f"缺少 COS 配置: {', '.join(missing)}（请写入 {ENV_PATH}）")
    host = f"{env['COS_BUCKET']}.cos.{env['COS_REGION']}.myqcloud.com"
    return {
        "bucket": env["COS_BUCKET"],
        "region": env["COS_REGION"],
        "secret_id": env["COS_SECRET_ID"],
        "secret_key": env["COS_SECRET_KEY"],
        "host": host,
        "base_url": f"https://{host}",
    }


def authorization(
    cfg: dict[str, str],
    method: str,
    path: str,
    params: dict[str, str],
    extra_headers: dict[str, str] | None = None,
) -> str:
    """腾讯云 COS 请求签名（签名算法 v5，sha1）。"""
    now = int(time.time())
    sign_time = f"{now - 60};{now + 600}"
    sign_key = hmac.new(
        cfg["secret_key"].encode("utf-8"), sign_time.encode("utf-8"), hashlib.sha1
    ).hexdigest()

    signed_headers = {"host": cfg["host"]}
    for name, value in (extra_headers or {}).items():
        signed_headers[name.lower()] = value

    header_names = sorted(signed_headers)
    header_list = ";".join(header_names)
    header_params = "&".join(
        f"{name}={urllib.parse.quote(str(signed_headers[name]), safe='')}"
        for name in header_names
    )
    param_names = sorted(params.keys())
    param_list = ";".join(param_names)
    param_params = "&".join(
        f"{urllib.parse.quote(name, safe='')}={urllib.parse.quote(str(params[name]), safe='')}"
        for name in param_names
    )
    canonical_uri = urllib.parse.quote(path, safe="/")
    request_info = "\n".join([method.lower(), canonical_uri, param_params, header_params]) + "\n"
    string_to_sign = (
        "sha1\n" + sign_time + "\n" + hashlib.sha1(request_info.encode("utf-8")).hexdigest() + "\n"
    )
    signature = hmac.new(
        sign_key.encode("utf-8"), string_to_sign.encode("utf-8"), hashlib.sha1
    ).hexdigest()
    return (
        f"q-sign-algorithm=sha1&q-ak={cfg['secret_id']}&q-sign-time={sign_time}"
        f"&q-key-time={sign_time}&q-header-list={header_list}"
        f"&q-url-param-list={param_list}&q-signature={signature}"
    )


def content_type(path: Path) -> str:
    suffix = path.suffix.lower()
    if suffix in CONTENT_TYPES:
        return CONTENT_TYPES[suffix]
    guessed, _ = mimetypes.guess_type(path.name)
    return guessed or "application/octet-stream"


def upload_one(session: requests.Session, cfg: dict[str, str], local: Path, rel: str) -> int:
    path = "/" + rel
    url = f"{cfg['base_url']}{urllib.parse.quote(path, safe='/')}"
    data = local.read_bytes()
    extra_headers: dict[str, str] = {}
    if local.suffix.lower() in GZIP_SUFFIXES:
        data = gzip.compress(data, compresslevel=9, mtime=0)
        extra_headers["content-encoding"] = "gzip"
    headers = {
        "Host": cfg["host"],
        "Content-Type": content_type(local),
        "Cache-Control": "public, max-age=31536000, immutable",
        "x-cos-acl": "public-read",
        "Authorization": authorization(cfg, "PUT", path, {}, extra_headers),
    }
    if "content-encoding" in extra_headers:
        headers["Content-Encoding"] = "gzip"
    response = session.put(url, data=data, headers=headers, timeout=60)
    if response.status_code != 200:
        raise RuntimeError(f"上传失败 {rel}: HTTP {response.status_code} {response.text[:200]}")
    return len(data)


def configure_cors(session: requests.Session, cfg: dict[str, str]) -> None:
    url = f"{cfg['base_url']}/?cors"
    body = CORS_XML.encode("utf-8")
    content_md5 = base64.b64encode(hashlib.md5(body).digest()).decode("ascii")
    signed = {"content-md5": content_md5, "content-type": "application/xml"}
    headers = {
        "Host": cfg["host"],
        "Content-Type": "application/xml",
        "Content-MD5": content_md5,
        "Authorization": authorization(cfg, "PUT", "/", {"cors": ""}, signed),
    }
    response = session.put(url, data=body, headers=headers, timeout=30)
    if response.status_code not in (200, 204):
        raise RuntimeError(f"CORS 配置失败: HTTP {response.status_code} {response.text[:200]}")
    print("CORS 已配置（GET/HEAD，允许任意来源）")


def _child_text(element: ET.Element, name: str) -> str:
    for child in element:
        if child.tag.split("}")[-1] == name:
            return child.text or ""
    return ""


def list_remote_objects(session: requests.Session, cfg: dict[str, str]) -> dict[str, tuple[int, str]]:
    """列出桶内全部对象：key -> (size, last_modified)。用于增量上传与旧文件清理。"""
    remote: dict[str, tuple[int, str]] = {}
    marker = ""
    while True:
        params = {"max-keys": "1000"}
        if marker:
            params["marker"] = marker
        query = "&".join(
            f"{urllib.parse.quote(k, safe='')}={urllib.parse.quote(v, safe='')}"
            for k, v in sorted(params.items())
        )
        url = f"{cfg['base_url']}/?{query}"
        headers = {
            "Host": cfg["host"],
            "Authorization": authorization(cfg, "GET", "/", params),
        }
        response = session.get(url, headers=headers, timeout=30)
        if response.status_code != 200:
            raise RuntimeError(f"列举 COS 对象失败: HTTP {response.status_code} {response.text[:200]}")
        root = ET.fromstring(response.content)
        for element in root:
            if element.tag.split("}")[-1] != "Contents":
                continue
            key = _child_text(element, "Key")
            if key:
                remote[key] = (int(_child_text(element, "Size") or 0), _child_text(element, "LastModified"))
        truncated = _child_text(root, "IsTruncated").lower() == "true"
        if not truncated:
            break
        marker = _child_text(root, "NextMarker")
        if not marker:
            break
    return remote


def delete_object(session: requests.Session, cfg: dict[str, str], key: str) -> None:
    path = "/" + key
    url = f"{cfg['base_url']}{urllib.parse.quote(path, safe='/')}"
    headers = {
        "Host": cfg["host"],
        "Authorization": authorization(cfg, "DELETE", path, {}),
    }
    response = session.delete(url, headers=headers, timeout=30)
    if response.status_code not in (200, 204):
        raise RuntimeError(f"删除失败 {key}: HTTP {response.status_code} {response.text[:200]}")


def prune_old_assets(
    session: requests.Session,
    cfg: dict[str, str],
    remote: dict[str, tuple[int, str]],
    current_keys: set[str],
    days: int,
) -> None:
    """删除当前构建已不再引用、且超过保留期的旧 assets 文件。"""
    cutoff = datetime.now(timezone.utc) - timedelta(days=days)
    removed = 0
    for key, (_, last_modified) in remote.items():
        if not key.startswith("assets/") or key in current_keys or not last_modified:
            continue
        try:
            stamp = datetime.strptime(last_modified, "%Y-%m-%dT%H:%M:%S.%fZ")
        except ValueError:
            try:
                stamp = datetime.strptime(last_modified, "%Y-%m-%dT%H:%M:%SZ")
            except ValueError:
                continue
        if stamp.replace(tzinfo=timezone.utc) >= cutoff:
            continue
        delete_object(session, cfg, key)
        removed += 1
    print(f"清理旧文件：删除 {removed} 个（保留最近 {days} 天）")


def verify(session: requests.Session, cfg: dict[str, str]) -> None:
    sample = next((p for p in sorted((DIST_DIR / "assets").rglob("*.js")) if p.is_file()), None)
    if sample is None:
        raise RuntimeError("dist/assets 为空，请先构建前端")
    rel = sample.relative_to(DIST_DIR).as_posix()
    url = f"{cfg['base_url']}/{urllib.parse.quote(rel, safe='/')}"
    response = session.get(url, headers={"Origin": "http://42.193.130.159:2791"}, timeout=30)
    allow_origin = response.headers.get("Access-Control-Allow-Origin")
    print(f"匿名访问校验: {rel} -> HTTP {response.status_code}, ACAO={allow_origin}")
    if response.status_code != 200:
        raise RuntimeError("对象匿名读取失败：请把对象 ACL 设为公有读（脚本已按 public-read 上传）")
    if not allow_origin:
        raise RuntimeError("CORS 未生效：请执行 --cors 或检查存储桶 CORS 配置")


def main() -> int:
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
        sys.stderr.reconfigure(encoding="utf-8")
    parser = argparse.ArgumentParser(description="上传前端静态资源到腾讯云 COS")
    parser.add_argument("--cors", action="store_true", help="同时配置存储桶 CORS")
    parser.add_argument("--verify", action="store_true", help="上传后匿名校验对象可读")
    parser.add_argument("--prune", action="store_true", help="删除当前构建不再引用且超过保留期的旧 assets")
    parser.add_argument("--prune-days", type=int, default=7, help="旧文件保留天数（默认 7）")
    args = parser.parse_args()

    if not (DIST_DIR / "assets").is_dir():
        raise SystemExit(f"缺少构建产物: {DIST_DIR / 'assets'}，请先执行 npm run build")
    cfg = cos_config()

    files = sorted(
        p for p in DIST_DIR.rglob("*")
        if p.is_file() and p.relative_to(DIST_DIR).as_posix() not in SKIP_FILES
    )
    if not files:
        raise SystemExit(f"{DIST_DIR} 中没有可上传的文件")

    with requests.Session() as session:
        if args.cors:
            configure_cors(session, cfg)

        remote = list_remote_objects(session, cfg)
        # assets/ 下的文件名带内容 hash：COS 上已存在即内容相同，可以跳过；
        # 桶根的公开文件（如 oj-cover.jpg）文件名不带 hash，每次都覆盖上传。
        to_upload: list[tuple[Path, str]] = []
        for local in files:
            rel = local.relative_to(DIST_DIR).as_posix()
            if rel not in remote or not rel.startswith("assets/"):
                to_upload.append((local, rel))
        skipped = len(files) - len(to_upload)
        print(f"共 {len(files)} 个文件：需上传 {len(to_upload)} 个，已存在跳过 {skipped} 个 -> {cfg['host']}")

        uploaded = 0
        total_bytes = 0
        if to_upload:
            with ThreadPoolExecutor(max_workers=8) as pool:
                futures = {
                    pool.submit(upload_one, session, cfg, local, rel): rel
                    for local, rel in to_upload
                }
                for future in as_completed(futures):
                    total_bytes += future.result()
                    uploaded += 1
                    if uploaded % 20 == 0 or uploaded == len(to_upload):
                        print(f"  已上传 {uploaded}/{len(to_upload)}")
        else:
            print("  没有需要上传的新文件")

        if args.verify:
            verify(session, cfg)
        if args.prune:
            prune_old_assets(
                session, cfg, remote,
                {local.relative_to(DIST_DIR).as_posix() for local in files},
                args.prune_days,
            )

    print(f"完成：上传 {uploaded} 个文件，共 {total_bytes / 1024 / 1024:.2f} MB")
    return 0


if __name__ == "__main__":
    sys.exit(main())
