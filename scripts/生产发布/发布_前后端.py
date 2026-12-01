#!/usr/bin/env python3
"""Vnollx OJ 生产发布：后端蓝绿更新 + 前端静态资源无感替换。

用法：
  python scripts/生产发布/发布_前后端.py
  python scripts/生产发布/发布_前后端.py --backend-and-frontend
  python scripts/生产发布/发布_前后端.py --only-backend
  python scripts/生产发布/发布_前后端.py --only-backend --yes
  python scripts/生产发布/发布_前后端.py --only-nginx
  python scripts/生产发布/发布_前后端.py --only-frontend
  python scripts/生产发布/发布_前后端.py --only-frontend --skip-build
  python scripts/生产发布/发布_前后端.py --skip-build
  python scripts/生产发布/发布_前后端.py --skip-build --skip-upload
  python scripts/生产发布/发布_前后端.py --skip-upload

默认（全量）：
  1. mvn clean -DskipTests package（复用本地 ~/.m2）+ docker compose build vnollx vnollx-web
  2. docker save -> dist/vnollx-prod-images.tar
  3. frontend: npm run build（产物 frontend/dist）
  4. scp 镜像包到服务器
  5. 交互确认后：同步 compose/nginx/脚本 -> 导入镜像 -> 蓝绿更新 vnollx
     -> reload 网关 vnollx-web -> 无感替换 static

首次运行：
  服务器无需预先启动编排。脚本检测到容器缺失时会自动：
  启动 mysql/redis/rabbitmq/minio/go-judge -> 等待 MySQL 健康
  -> 启动 vnollx + vnollx-web -> 等待健康。
  数据库初始化不在本脚本内；如为空请先自行导入建表 SQL。

配置：复制同目录 .env.example 为 .env（.env 已被 gitignore）。
"""

from __future__ import annotations

import argparse
import os
import shlex
import shutil
import subprocess
import sys
import tarfile
import time
from pathlib import Path

SCRIPT_DIR = Path(__file__).resolve().parent
ROOT = SCRIPT_DIR.parent.parent
ENV_PATH = SCRIPT_DIR / ".env"
ENV_EXAMPLE_PATH = SCRIPT_DIR / ".env.example"
FRONTEND_DIR = ROOT / "frontend"
FRONTEND_DIST = FRONTEND_DIR / "dist"
DIST_DIR = ROOT / "dist"

DEFAULT_BACKEND_IMAGE = "vnollx/vnollx:latest"
DEFAULT_GATEWAY_IMAGE = "vnollx/vnollx-web:latest"
DEFAULT_TAR_NAME = "vnollx-prod-images.tar"
DEFAULT_NGINX_CONTAINER = "vnollx-web"
DEFAULT_GATEWAY_PORT = "2791"

_TOOL_CACHE: dict[str, str] = {}

if hasattr(sys.stdout, "reconfigure"):
    try:
        sys.stdout.reconfigure(encoding="utf-8")
        sys.stderr.reconfigure(encoding="utf-8")
    except Exception:
        pass


def resolve_tool(name: str) -> str:
    """解析可执行文件；Windows 优先 .cmd/.bat/.exe，避免 WinError 2。"""
    if name in _TOOL_CACHE:
        return _TOOL_CACHE[name]

    if os.name == "nt":
        candidates = [f"{name}.cmd", f"{name}.bat", f"{name}.exe", name]
    else:
        candidates = [name]

    for candidate in candidates:
        path = shutil.which(candidate)
        if not path:
            continue
        if os.name == "nt" and Path(path).suffix.lower() not in {".cmd", ".bat", ".exe", ".com"}:
            continue
        _TOOL_CACHE[name] = path
        return path

    raise RuntimeError(f"未找到命令: {name}（已尝试: {', '.join(candidates)}）")


class FlowLog:
    """分步流程日志：进入 / 执行中 / 完成 / 跳过 / 失败。"""

    def __init__(self) -> None:
        self.index = 0
        self.current_title = ""
        self._started_at = 0.0

    def banner(self, title: str, lines: list[str] | None = None) -> None:
        print()
        print("═" * 56)
        print(f"  🚀  {title}")
        if lines:
            for line in lines:
                print(f"     {line}")
        print("═" * 56)

    def enter(self, title: str) -> None:
        self.index += 1
        self.current_title = title
        self._started_at = time.monotonic()
        print()
        print("─" * 56)
        print(f"  ▶  [{self.index}] 进入步骤：{title}")
        print("─" * 56)

    def doing(self, msg: str) -> None:
        print(f"  ⏳  正在执行：{msg}")

    def cmd(self, cmd: list[str], *, cwd: Path | None = None) -> None:
        where = f"  (cwd: {cwd})" if cwd else ""
        print(f"  💻  命令：{' '.join(cmd)}{where}")

    def info(self, msg: str) -> None:
        print(f"  ℹ️   {msg}")

    def warn(self, msg: str) -> None:
        print(f"  ⚠️   {msg}")

    def ok(self, msg: str = "完成") -> None:
        print(f"  ✅  {msg}")

    def skip(self, msg: str) -> None:
        print(f"  ⏭️   跳过：{msg}")

    def fail(self, msg: str) -> None:
        print(f"  ❌  失败：{msg}", file=sys.stderr)

    def done(self, msg: str | None = None, *, next_hint: str | None = None) -> None:
        elapsed = time.monotonic() - self._started_at if self._started_at else 0.0
        detail = msg or f"{self.current_title} 已完成"
        print(f"  ✅  [{self.index}] {detail}  （耗时 {elapsed:.1f}s）")
        if next_hint:
            print(f"  ➡️   下一步：{next_hint}")

    def success_banner(self, lines: list[str]) -> None:
        print()
        print("═" * 56)
        print("  🎉  生产迁移完成")
        for line in lines:
            print(f"     • {line}")
        print("═" * 56)


log = FlowLog()


def run(
    cmd: list[str],
    *,
    cwd: Path | None = None,
    check: bool = True,
    capture: bool = False,
) -> subprocess.CompletedProcess[str]:
    log.cmd(cmd, cwd=cwd)
    try:
        result = subprocess.run(
            cmd,
            cwd=str(cwd) if cwd else None,
            check=False,
            text=True,
            capture_output=capture,
        )
    except FileNotFoundError as exc:
        log.fail(f"系统找不到可执行文件: {cmd[0]}")
        raise RuntimeError(
            f"无法启动命令（WinError 2 常见原因：Windows 下应使用 .cmd）。命令: {' '.join(cmd)}"
        ) from exc
    if check and result.returncode != 0:
        if capture and result.stderr:
            print(result.stderr, file=sys.stderr)
        log.fail(f"命令退出码 {result.returncode}")
        raise RuntimeError(f"命令失败 (exit={result.returncode}): {' '.join(cmd)}")
    return result


def require_tools(names: list[str]) -> None:
    for name in names:
        path = resolve_tool(name)
        log.info(f"{name} → {path}")


def load_dotenv(path: Path) -> dict[str, str]:
    if not path.is_file():
        raise RuntimeError(
            f"缺少配置文件: {path}\n"
            f"请复制 {ENV_EXAMPLE_PATH.name} 为 .env 并填写服务器信息"
        )
    values: dict[str, str] = {}
    for raw in path.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, _, value = line.partition("=")
        key = key.strip()
        value = value.strip().strip("'").strip('"')
        if key:
            values[key] = value
    return values


def require_env(env: dict[str, str], key: str) -> str:
    value = (env.get(key) or "").strip()
    if not value:
        raise RuntimeError(f".env 缺少必填项: {key}")
    return value


def env_or_default(env: dict[str, str], key: str, default: str) -> str:
    value = (env.get(key) or "").strip()
    return value or default


def normalize_host(value: str) -> str:
    host = value.strip()
    if host.startswith("https://"):
        host = host[len("https://"):]
    elif host.startswith("http://"):
        host = host[len("http://"):]
    return host.strip("/")


def ensure_windows_key_permissions(key: Path) -> None:
    """Windows OpenSSH 会拒绝 ACL 过宽的私钥，自动收紧到当前用户可读。"""
    if os.name != "nt":
        return
    icacls = resolve_tool("icacls")
    log.doing(f"收紧私钥 ACL: {key}")
    run([icacls, str(key), "/inheritance:r"], check=False)
    run([icacls, str(key), "/remove:g", "*S-1-5-11", "*S-1-5-32-545"], check=False)
    username = os.environ.get("USERNAME")
    if username:
        run([icacls, str(key), "/grant:r", f"{username}:R"], check=False)


def ssh_base(user: str, host: str, key: Path) -> list[str]:
    return [
        resolve_tool("ssh"),
        "-i",
        str(key),
        "-o",
        "StrictHostKeyChecking=no",
        "-o",
        "BatchMode=yes",
        f"{user}@{host}",
    ]


def scp_base(key: Path) -> list[str]:
    return [
        resolve_tool("scp"),
        "-i",
        str(key),
        "-o",
        "StrictHostKeyChecking=no",
        "-o",
        "BatchMode=yes",
    ]


def remote_run(user: str, host: str, key: Path, script: str, *, doing: str) -> None:
    log.doing(doing)
    # 整段远程命令必须作为 ssh 的「一个」参数，避免 Windows OpenSSH 拆词。
    remote_cmd = f"bash -lc {shlex.quote(script)}"
    run([*ssh_base(user, host, key), remote_cmd])


def remote_ok(user: str, host: str, key: Path, script: str) -> bool:
    cmd = [*ssh_base(user, host, key), f"bash -lc {shlex.quote(script)}"]
    result = subprocess.run(cmd, text=True, capture_output=True)
    return result.returncode == 0


def upload_file(key: Path, local: Path, remote_target: str, *, doing: str) -> None:
    log.doing(doing)
    run([*scp_base(key), str(local), remote_target])


def upload_dir_as_tar(
    key: Path, local_dir: Path, remote_tar: str, archive: Path, *, doing: str
) -> None:
    """把前端 dist 打成一个 tar.gz 上传，避免逐文件 scp 在 Windows 上丢文件/太慢。"""
    if archive.exists():
        archive.unlink()
    log.doing(f"打包 {local_dir} → {archive.name}")
    with tarfile.open(archive, "w:gz") as tar:
        for item in sorted(local_dir.iterdir()):
            tar.add(item, arcname=item.name)
    try:
        upload_file(key, archive, remote_tar, doing=doing)
    finally:
        archive.unlink(missing_ok=True)


def cleanup_remote_tar(*, user: str, host: str, key: Path, remote_dir: str, tar_name: str) -> None:
    try:
        remote_run(
            user,
            host,
            key,
            f"rm -f {remote_dir}/{tar_name}",
            doing=f"清理服务器镜像包 {tar_name}",
        )
        log.ok(f"服务器镜像包已清理：{remote_dir}/{tar_name}")
    except Exception as exc:
        log.warn(f"服务器镜像包清理失败（不影响发布）：{exc}")


def build_backend_image(backend_image: str) -> None:
    prod_cfg = ROOT / "src" / "main" / "resources" / "application-prod.yml"
    if not prod_cfg.is_file():
        raise RuntimeError("缺少 src/main/resources/application-prod.yml，构建出的后端镜像不会包含生产配置")
    log.enter("Maven 打包后端")
    log.doing("mvn clean -DskipTests package（复用本地 ~/.m2 缓存）")
    run([resolve_tool("mvn"), "clean", "-DskipTests", "package"], cwd=ROOT)
    jars = sorted((ROOT / "target").glob("*.jar"))
    if not jars:
        raise RuntimeError("Maven 未生成 target/*.jar")
    log.ok(f"已生成 {jars[0].name}")
    log.done(next_hint="构建后端 Docker 镜像")
    log.enter("构建后端镜像")
    log.doing("docker compose build vnollx（只复制 jar，不在镜像内跑 Maven）")
    run([resolve_tool("docker"), "compose", "build", "vnollx"], cwd=ROOT)
    log.done(msg=f"后端镜像已构建：{backend_image}")


def build_gateway_image(gateway_image: str) -> None:
    log.enter("构建前端网关镜像")
    log.doing("docker compose build vnollx-web")
    run([resolve_tool("docker"), "compose", "build", "vnollx-web"], cwd=ROOT)
    log.done(msg=f"网关镜像已构建：{gateway_image}")


def upload_frontend_assets_to_cos() -> None:
    """把 dist/assets 上传到 COS；未配置 COS 时跳过，保持旧的纯服务器静态部署。"""
    uploader = SCRIPT_DIR.parent / "运维脚本" / "upload-frontend-cos.py"
    if not uploader.is_file() or not ENV_PATH.is_file():
        return
    env_text = ENV_PATH.read_text(encoding="utf-8", errors="ignore")
    if "COS_SECRET_ID=" not in env_text or "COS_SECRET_KEY=" not in env_text:
        return
    log.doing("上传前端静态资源到 COS（增量，并清理 7 天前的旧文件）")
    run([sys.executable, str(uploader), "--prune"], cwd=ROOT)
    log.ok("前端静态资源已同步 COS")


def build_frontend_dist() -> None:
    log.enter("构建前端生产包")
    if not (FRONTEND_DIR / "node_modules").is_dir():
        log.doing("npm ci")
        run([resolve_tool("npm"), "ci"], cwd=FRONTEND_DIR)
    log.doing("npm run build")
    run([resolve_tool("npm"), "run", "build"], cwd=FRONTEND_DIR)
    index_html = FRONTEND_DIST / "index.html"
    if not index_html.is_file():
        raise RuntimeError(f"缺少前端产物: {index_html}")
    log.ok(f"产物已生成：{index_html}")
    log.done()


def save_images(tar_name: str, image_names: list[str]) -> Path:
    if not image_names:
        raise RuntimeError("没有需要导出的镜像")
    DIST_DIR.mkdir(parents=True, exist_ok=True)
    tar_path = DIST_DIR / tar_name
    if tar_path.exists():
        log.info(f"删除旧的本地 tar：{tar_path}")
        tar_path.unlink()
    log.enter("导出镜像包")
    log.doing(f"docker save → {tar_path}（{', '.join(image_names)}）")
    run([resolve_tool("docker"), "save", "-o", str(tar_path), *image_names], cwd=ROOT)
    if not tar_path.is_file():
        raise RuntimeError(f"未生成镜像包: {tar_path}")
    size_mb = tar_path.stat().st_size / (1024 * 1024)
    log.ok(f"已导出 {tar_path.name}（{size_mb:.1f} MB）")
    log.done()
    return tar_path


def sync_infra(*, user: str, host: str, key: Path, remote_dir: str) -> None:
    remote = f"{user}@{host}"
    files = [
        (ROOT / "docker-compose.yml", f"{remote_dir}/docker-compose.yml"),
        (ROOT / "nginx/conf.d/default.conf", f"{remote_dir}/nginx/conf.d/default.conf"),
        (
            ROOT / "nginx/conf.d/includes/backend-target.conf",
            f"{remote_dir}/nginx/conf.d/includes/backend-target.conf",
        ),
        (ROOT / "scripts/运维脚本/deploy-backend.sh", f"{remote_dir}/scripts/deploy-backend.sh"),
        (
            ROOT / "scripts/运维脚本/deploy-frontend-static.sh",
            f"{remote_dir}/scripts/deploy-frontend-static.sh",
        ),
    ]
    for local, _ in files:
        if not local.is_file():
            raise RuntimeError(f"缺少文件: {local}")

    log.enter("同步服务器编排、Nginx 与运维脚本")
    remote_run(
        user,
        host,
        key,
        f"mkdir -p {remote_dir}/nginx/conf.d/includes {remote_dir}/scripts {remote_dir}/static",
        doing=f"确保 {remote_dir} 目录结构存在",
    )
    for local, target in files:
        upload_file(key, local, f"{remote}:{target}", doing=f"上传 {local.name} → {target}")
    remote_run(
        user,
        host,
        key,
        rf"""
set -e
cd {remote_dir}
sed -i 's/\r$//' scripts/deploy-backend.sh scripts/deploy-frontend-static.sh
chmod +x scripts/deploy-backend.sh scripts/deploy-frontend-static.sh
""".strip(),
        doing="处理脚本换行并赋权",
    )
    log.done(msg="编排、Nginx 配置与运维脚本已同步")


def load_remote_images(*, user: str, host: str, key: Path, remote_dir: str, tar_name: str) -> None:
    log.enter("服务器导入镜像")
    remote_run(
        user,
        host,
        key,
        f"cd {remote_dir} && docker load -i {remote_dir}/{tar_name}",
        doing=f"docker load -i {remote_dir}/{tar_name}",
    )
    log.done()


def required_containers(nginx_container: str) -> list[str]:
    return ["mysql", "redis", "rabbitmq", "minio", "vnollxoj-go-judge", "vnollx", nginx_container]


def stack_ready(*, user: str, host: str, key: Path, nginx_container: str) -> bool:
    checks = " && ".join(
        f"docker inspect {name} >/dev/null 2>&1" for name in required_containers(nginx_container)
    )
    return remote_ok(user, host, key, checks)


def ensure_middleware_images(*, user: str, host: str, key: Path) -> None:
    log.enter("检查服务器中间件镜像")
    remote_run(
        user,
        host,
        key,
        """
set -e
pull_image() {
  image="$1"
  if ! docker image inspect "$image" >/dev/null 2>&1; then
    echo "拉取 $image"
    docker pull "$image"
  fi
}
pull_image mysql:8.0
pull_image redis:7
pull_image rabbitmq:3-management
if ! docker image inspect minio/minio:RELEASE.2025-04-22T22-12-26Z >/dev/null 2>&1; then
  echo "拉取 MinIO（华为云 SWR 镜像）"
  docker pull swr.cn-north-4.myhuaweicloud.com/ddn-k8s/docker.io/minio/minio:RELEASE.2025-04-22T22-12-26Z
  docker tag swr.cn-north-4.myhuaweicloud.com/ddn-k8s/docker.io/minio/minio:RELEASE.2025-04-22T22-12-26Z minio/minio:RELEASE.2025-04-22T22-12-26Z
fi
if ! docker image inspect vnollx-judge:latest >/dev/null 2>&1; then
  echo "缺少 vnollx-judge:latest 镜像，请先执行 docker load 导入该镜像" >&2
  exit 1
fi
""".strip(),
        doing="检查/拉取 mysql、redis、rabbitmq、minio、vnollx-judge",
    )
    log.done(msg="中间件镜像已就绪")


def wait_mysql_healthy(*, user: str, host: str, key: Path) -> None:
    log.doing("等待 MySQL 健康")
    remote_run(
        user,
        host,
        key,
        """
set -e
for i in $(seq 1 90); do
  if docker exec mysql sh -c 'mysqladmin ping -h 127.0.0.1 -P 3306 -uroot -p"$MYSQL_ROOT_PASSWORD" --silent' >/dev/null 2>&1; then
    exit 0
  fi
  sleep 2
done
echo "MySQL 健康检查超时（180s）" >&2
exit 1
""".strip(),
        doing="mysqladmin ping",
    )


def wait_backend_healthy(
    *, user: str, host: str, key: Path, container: str, timeout_sec: int = 300
) -> None:
    tries = max(1, timeout_sec // 3)
    script = """
set -e
for i in $(seq 1 __TRIES__); do
  ip=$(docker inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}} {{end}}' __CONTAINER__ 2>/dev/null | awk 'NF {print $1; exit}')
  if [ -n "$ip" ] && curl -sf --connect-timeout 3 "http://$ip:8080/api/v1/problem/count" >/dev/null; then
    exit 0
  fi
  sleep 3
done
echo "__CONTAINER__ 健康检查超时" >&2
exit 1
""".replace("__CONTAINER__", container).replace("__TRIES__", str(tries)).strip()
    log.doing(f"等待 {container} 健康")
    remote_run(user, host, key, script, doing=f"等待 {container} 健康")


def bootstrap_stack(
    *,
    user: str,
    host: str,
    key: Path,
    remote_dir: str,
    nginx_container: str,
    gateway_port: str,
    upload_static: bool,
    dist: Path,
) -> None:
    """服务器首次初始化：启动完整编排、导入空库、拉起后端和网关。"""
    log.enter("服务器首次初始化")
    ensure_middleware_images(user=user, host=host, key=key)
    if upload_static:
        replace_remote_static(
            user=user, host=host, key=key, remote_dir=remote_dir, dist=dist
        )
    remote_run(
        user,
        host,
        key,
        f"cd {remote_dir} && docker compose up -d --no-build mysql redis rabbitmq minio go-judge",
        doing="启动 mysql / redis / rabbitmq / minio / go-judge",
    )
    wait_mysql_healthy(user=user, host=host, key=key)
    log.info("数据库不会由本脚本处理；如为空请先自行导入建表 SQL，否则后端健康检查会失败")
    remote_run(
        user,
        host,
        key,
        f"cd {remote_dir} && docker compose up -d --no-build vnollx vnollx-web",
        doing="启动 vnollx + vnollx-web",
    )
    wait_backend_healthy(user=user, host=host, key=key, container="vnollx")
    wait_gateway_healthy(user=user, host=host, key=key, gateway_port=gateway_port)
    log.done(msg="首次初始化完成")


def gateway_image_exists(*, user: str, host: str, key: Path, gateway_image: str) -> bool:
    return remote_ok(user, host, key, f"docker image inspect {gateway_image} >/dev/null 2>&1")


def wait_gateway_healthy(
    *, user: str, host: str, key: Path, gateway_port: str
) -> None:
    log.doing("等待网关健康")
    remote_run(
        user,
        host,
        key,
        f"""
set -e
for i in $(seq 1 60); do
  if curl -sf --connect-timeout 2 http://127.0.0.1:{gateway_port}/nginx-health >/dev/null; then
    exit 0
  fi
  sleep 2
done
echo "网关健康检查超时（120s）" >&2
exit 1
""".strip(),
        doing="curl /nginx-health",
    )


def ensure_gateway(
    *,
    user: str,
    host: str,
    key: Path,
    remote_dir: str,
    nginx_container: str,
    gateway_port: str,
    force_recreate: bool = False,
) -> None:
    if force_recreate:
        log.enter("重建前端网关 vnollx-web")
        remote_run(
            user,
            host,
            key,
            f"cd {remote_dir} && docker compose up -d --no-deps --force-recreate --pull never vnollx-web",
            doing="docker compose up -d --no-deps --force-recreate vnollx-web",
        )
    else:
        log.enter("reload 前端网关 vnollx-web")
        remote_run(
            user,
            host,
            key,
            f"docker exec {nginx_container} nginx -t && docker exec {nginx_container} nginx -s reload",
            doing="nginx -t && nginx -s reload（mounted 配置热更新，不重启容器）",
        )
    wait_gateway_healthy(user=user, host=host, key=key, gateway_port=gateway_port)
    log.done(msg="网关已重建并健康" if force_recreate else "网关已 reload 并健康")


def replace_remote_static(
    *, user: str, host: str, key: Path, remote_dir: str, dist: Path
) -> None:
    if not (dist / "index.html").is_file():
        raise RuntimeError(f"缺少前端产物: {dist / 'index.html'}")
    remote = f"{user}@{host}"
    next_remote = f"{remote_dir}/static.next"
    log.enter("无感替换前端静态资源")
    remote_tar = f"{remote_dir}/static-dist.tar.gz"
    remote_run(
        user,
        host,
        key,
        f"rm -rf {next_remote} && mkdir -p {next_remote} {remote_dir}/static",
        doing=f"准备 {next_remote}",
    )
    upload_dir_as_tar(
        key,
        dist,
        f"{remote}:{remote_tar}",
        DIST_DIR / "static-dist.tar.gz",
        doing=f"上传前端 dist 压缩包 → {remote}:{remote_tar}",
    )
    remote_run(
        user,
        host,
        key,
        f"tar -xzf {remote_tar} -C {next_remote} && rm -f {remote_tar}",
        doing=f"解压 {remote_tar} → {next_remote}",
    )
    remote_run(
        user,
        host,
        key,
        f"cd {remote_dir} && ./scripts/deploy-frontend-static.sh {remote_dir}/static {next_remote}",
        doing="static.next → static（先资源后 index.html）",
    )
    log.done(msg="前端已无感更新")


def deploy_backend(*, user: str, host: str, key: Path, remote_dir: str) -> None:
    log.enter("蓝绿更新后端 vnollx")
    remote_run(
        user,
        host,
        key,
        f"cd {remote_dir} && ./scripts/deploy-backend.sh",
        doing=f"在 {remote_dir} 执行 ./scripts/deploy-backend.sh（脚本内先 docker load）",
    )
    log.done(msg="后端蓝绿更新完成，容器仍是 vnollx")


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Vnollx OJ 生产发布：后端蓝绿 + 前端静态资源无感替换",
        formatter_class=argparse.RawDescriptionHelpFormatter,
        epilog="""用法：
  python scripts/生产发布/发布_前后端.py
  python scripts/生产发布/发布_前后端.py --backend-and-frontend
  python scripts/生产发布/发布_前后端.py --only-backend
  python scripts/生产发布/发布_前后端.py --only-backend --yes
  python scripts/生产发布/发布_前后端.py --only-nginx
  python scripts/生产发布/发布_前后端.py --only-frontend
  python scripts/生产发布/发布_前后端.py --only-frontend --skip-build
  python scripts/生产发布/发布_前后端.py --skip-build
  python scripts/生产发布/发布_前后端.py --skip-build --skip-upload
  python scripts/生产发布/发布_前后端.py --skip-upload
""",
    )
    scope = parser.add_mutually_exclusive_group()
    scope.add_argument(
        "--backend-and-frontend",
        action="store_true",
        help="发布后端并替换前端 dist（不重建网关）",
    )
    scope.add_argument(
        "--only-backend",
        action="store_true",
        help="仅发布后端（蓝绿，不更新前端）",
    )
    scope.add_argument(
        "--only-frontend",
        action="store_true",
        help="仅构建并替换前端 dist（不更新后端）",
    )
    scope.add_argument(
        "--only-nginx",
        action="store_true",
        help="仅同步配置并重建前端网关容器（网关镜像本身变更时使用）",
    )
    parser.add_argument("--skip-build", action="store_true", help="跳过本地构建，使用已有 tar / dist")
    parser.add_argument("--skip-upload", action="store_true", help="跳过 scp，使用服务器已有镜像包")
    parser.add_argument("--yes", action="store_true", help="跳过正式迁移前的交互确认")
    return parser.parse_args()


def main() -> int:
    args = parse_args()
    env = load_dotenv(ENV_PATH)

    host = normalize_host(require_env(env, "SSH_HOST"))
    user = require_env(env, "SSH_USER")
    key = Path(require_env(env, "SSH_KEY"))
    remote_dir = require_env(env, "REMOTE_DIR").rstrip("/")
    backend_image = env_or_default(env, "BACKEND_IMAGE", DEFAULT_BACKEND_IMAGE)
    gateway_image = env_or_default(env, "GATEWAY_IMAGE", DEFAULT_GATEWAY_IMAGE)
    tar_name = env_or_default(env, "TAR_NAME", DEFAULT_TAR_NAME)
    nginx_container = env_or_default(env, "NGINX_CONTAINER", DEFAULT_NGINX_CONTAINER)
    gateway_port = env_or_default(env, "GATEWAY_PORT", DEFAULT_GATEWAY_PORT)

    only_backend = bool(args.only_backend)
    only_frontend = bool(args.only_frontend)
    only_nginx = bool(args.only_nginx)
    backend_and_frontend = bool(args.backend_and_frontend)

    needs_tar = not only_frontend
    needs_backend_image = not (only_frontend or only_nginx)
    needs_gateway_image = needs_tar
    needs_dist = only_frontend or backend_and_frontend or not (only_backend or only_nginx)

    if backend_and_frontend:
        mode_title, mode_flag = "backend + 前端 dist", "--backend-and-frontend"
    elif only_backend:
        mode_title, mode_flag = "仅 backend", "--only-backend"
    elif only_frontend:
        mode_title, mode_flag = "仅前端 dist", "--only-frontend"
    elif only_nginx:
        mode_title, mode_flag = "仅网关", "--only-nginx"
    else:
        mode_title, mode_flag = "backend + 网关 + 前端 dist", "全量"

    tar_path = DIST_DIR / tar_name
    remote = f"{user}@{host}"

    log.banner(
        f"Vnollx OJ 生产发布（{mode_title}）",
        [
            f"项目根目录: {ROOT}",
            f"配置文件:   {ENV_PATH}",
            f"目标服务器: {remote}",
            f"远程目录:   {remote_dir}",
            f"模式:       {mode_flag}",
            *([f"跳过上传:   是（使用服务器已有 {tar_name}）"] if args.skip_upload and needs_tar else []),
            f"backend:    {backend_image if needs_backend_image else '（跳过）'}",
            f"gateway:    {gateway_image if needs_gateway_image else '（跳过）'}",
            f"前端 dist:  {FRONTEND_DIST if needs_dist else '（跳过）'}",
        ],
    )

    log.enter("检查本地工具与配置")
    tools = ["docker", "ssh", "scp"]
    if needs_dist and not args.skip_build:
        tools.append("npm")
    if needs_backend_image and not args.skip_build:
        tools.append("mvn")
    log.doing(f"检查 {' / '.join(tools)}")
    require_tools(tools)
    log.ok("所需命令均已就绪")
    if not key.is_file():
        raise RuntimeError(f"SSH 私钥不存在: {key}")
    ensure_windows_key_permissions(key)
    log.ok(f"SSH 私钥存在: {key}")
    if needs_tar and not (ROOT / "docker-compose.yml").is_file():
        raise RuntimeError("缺少 docker-compose.yml")
    if needs_dist and not (ROOT / "scripts/运维脚本/deploy-frontend-static.sh").is_file():
        raise RuntimeError("缺少 scripts/运维脚本/deploy-frontend-static.sh")
    log.done(next_hint="本地构建" if not args.skip_build else "校验已有产物")

    if args.skip_build:
        log.enter("跳过本地构建（--skip-build）")
        if needs_tar and not args.skip_upload:
            if not tar_path.is_file():
                raise RuntimeError(f"缺少镜像包: {tar_path}")
            log.ok(f"找到镜像包: {tar_path}")
        if needs_tar and args.skip_upload:
            log.skip("不校验本地 tar（--skip-upload，将使用服务器已有镜像包）")
        if needs_dist:
            if not (FRONTEND_DIST / "index.html").is_file():
                raise RuntimeError(f"缺少前端产物: {FRONTEND_DIST / 'index.html'}")
            log.ok(f"找到前端产物: {FRONTEND_DIST / 'index.html'}")
        log.done(next_hint="测试 SSH 并上传")
    else:
        if needs_backend_image:
            build_backend_image(backend_image)
        if needs_gateway_image:
            build_gateway_image(gateway_image)
        if needs_dist:
            build_frontend_dist()
        if needs_tar:
            images: list[str] = []
            if needs_backend_image:
                images.append(backend_image)
            if needs_gateway_image:
                images.append(gateway_image)
            save_images(tar_name, images)
        log.done(next_hint="测试 SSH 并上传")

    # 无论是否 --skip-build，只要本次要发布前端，就把现有 dist 同步到 COS，
    # 保证服务器上的 index.html 引用到的静态资源一定存在于 COS。
    if needs_dist:
        upload_frontend_assets_to_cos()

    log.enter("测试 SSH 连接")
    remote_run(
        user,
        host,
        key,
        "echo ok",
        doing=f"连接 {remote}",
    )
    log.ok("SSH 连接正常")
    log.done(next_hint="上传镜像包" if needs_tar and not args.skip_upload else "等待确认")

    if needs_tar and args.skip_upload:
        log.enter("跳过上传镜像包（--skip-upload）")
        remote_run(
            user,
            host,
            key,
            f"test -f {remote_dir}/{tar_name}",
            doing=f"校验服务器已有 {remote_dir}/{tar_name}",
        )
        log.ok(f"服务器已有镜像包: {remote_dir}/{tar_name}")
        if not args.skip_build:
            log.warn("本次本地新构建的镜像不会同步到服务器，请确认远端 tar 已是目标版本")
        log.done()
    elif needs_tar:
        log.enter("上传镜像包到服务器")
        remote_run(user, host, key, f"mkdir -p {remote_dir}", doing=f"确保 {remote_dir} 存在")
        upload_file(
            key,
            tar_path,
            f"{remote}:{remote_dir}/{tar_name}",
            doing=f"scp {tar_name} → {remote}:{remote_dir}/",
        )
        log.ok("镜像上传完成")
        log.done()

    print()
    print("═" * 56)
    print("  🛑  本地构建与上传已完成")
    print("     接下来将执行正式迁移：")
    if only_frontend:
        print("       • 无感替换前端 static（.next → live）")
    elif only_backend:
        print("       • 蓝绿更新 vnollx")
    elif only_nginx:
        print("       • 同步配置并重建 vnollx-web 网关")
    elif backend_and_frontend:
        print("       • 蓝绿更新 vnollx")
        print("       • 无感替换前端 static")
    else:
        print("       • 蓝绿更新 vnollx")
        print("       • reload vnollx-web 网关（配置热更新）")
        print("       • 无感替换前端 static")
    print("═" * 56)
    if args.yes:
        log.ok("已通过 --yes 确认正式迁移")
        confirm = "Y"
    else:
        confirm = input("  ❓  是否开始执行正式迁移？输入 Y 继续，其他键取消: ").strip()
    if confirm.upper() != "Y":
        log.warn("已取消正式迁移")
        if needs_tar:
            log.info(f"镜像仍保留在服务器 {remote_dir}/{tar_name}")
        if needs_dist:
            log.info("前端产物仅在本地，未上传")
        return 0

    log.ok("已确认，开始正式迁移")

    try:
        if only_frontend:
            sync_infra(user=user, host=host, key=key, remote_dir=remote_dir)
            if not stack_ready(
                user=user, host=host, key=key, nginx_container=nginx_container
            ):
                raise RuntimeError(
                    "服务器编排尚未启动。首次请执行全量发布或 --only-backend，"
                    "由脚本自动完成初始化。"
                )
            replace_remote_static(
                user=user, host=host, key=key, remote_dir=remote_dir, dist=FRONTEND_DIST
            )
            log.success_banner([f"前端静态: {remote_dir}/static", "更新方式: .next → live 无感切换"])

        else:
            sync_infra(user=user, host=host, key=key, remote_dir=remote_dir)
            load_remote_images(
                user=user, host=host, key=key, remote_dir=remote_dir, tar_name=tar_name
            )

            bootstrapped = False
            if not stack_ready(
                user=user, host=host, key=key, nginx_container=nginx_container
            ):
                if not needs_backend_image:
                    raise RuntimeError(
                        "服务器尚未初始化，首次请执行全量发布或 --only-backend。"
                    )
                bootstrap_stack(
                    user=user,
                    host=host,
                    key=key,
                    remote_dir=remote_dir,
                    nginx_container=nginx_container,
                    gateway_port=gateway_port,
                    upload_static=needs_dist,
                    dist=FRONTEND_DIST,
                )
                bootstrapped = True

            if bootstrapped:
                log.success_banner(
                    [
                        f"backend 镜像: {backend_image}",
                        f"gateway 镜像: {gateway_image}",
                        (
                            f"前端静态:     {remote_dir}/static"
                            if needs_dist
                            else "前端静态:     未上传（可再执行 --only-frontend）"
                        ),
                        f"访问地址:     http://{host}:{gateway_port}",
                        "更新方式:     首次初始化（完整编排已启动）",
                    ]
                )

            elif only_nginx:
                if not gateway_image_exists(
                    user=user, host=host, key=key, gateway_image=gateway_image
                ):
                    raise RuntimeError(f"服务器缺少网关镜像: {gateway_image}")
                ensure_gateway(
                    user=user,
                    host=host,
                    key=key,
                    remote_dir=remote_dir,
                    nginx_container=nginx_container,
                    gateway_port=gateway_port,
                    force_recreate=True,
                )
                log.success_banner([f"gateway 镜像: {gateway_image}", "更新方式: 重建 vnollx-web"])

            elif only_backend:
                deploy_backend(user=user, host=host, key=key, remote_dir=remote_dir)
                log.success_banner(
                    [
                        f"backend 镜像: {backend_image}",
                        f"镜像包路径:   {remote_dir}/{tar_name}",
                        "更新方式:     蓝绿（结束后仍是 vnollx）",
                        "未更新:       nginx / 前端 dist",
                    ]
                )

            elif backend_and_frontend:
                deploy_backend(user=user, host=host, key=key, remote_dir=remote_dir)
                replace_remote_static(
                    user=user, host=host, key=key, remote_dir=remote_dir, dist=FRONTEND_DIST
                )
                log.success_banner(
                    [
                        f"backend 镜像: {backend_image}",
                        f"前端静态:     {remote_dir}/static",
                        "更新方式:     蓝绿 + .next → live（不重建网关）",
                    ]
                )

            else:
                deploy_backend(user=user, host=host, key=key, remote_dir=remote_dir)
                ensure_gateway(
                    user=user,
                    host=host,
                    key=key,
                    remote_dir=remote_dir,
                    nginx_container=nginx_container,
                    gateway_port=gateway_port,
                )
                replace_remote_static(
                    user=user, host=host, key=key, remote_dir=remote_dir, dist=FRONTEND_DIST
                )
                log.success_banner(
                    [
                        f"backend 镜像: {backend_image}",
                        f"gateway 镜像: {gateway_image}",
                        f"前端静态:     {remote_dir}/static",
                        f"镜像包路径:   {remote_dir}/{tar_name}",
                        "更新方式:     后端蓝绿 + 网关 reload + 前端无感替换",
                    ]
                )

        if needs_tar and not args.skip_upload:
            cleanup_remote_tar(
                user=user, host=host, key=key, remote_dir=remote_dir, tar_name=tar_name
            )
    except Exception:
        log.fail("迁移中断，服务器镜像包已保留以便重试")
        raise

    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except KeyboardInterrupt:
        log.fail("用户中断 (Ctrl+C)")
        raise SystemExit(130)
    except Exception as exc:
        log.fail(str(exc))
        raise SystemExit(1)
