#!/usr/bin/env bash
# 把已上传完整的 NEXT 目录切进 LIVE，不先清空线上目录，避免 Nginx 403。
# 旧的 hash 资源暂不删除，避免已打开的旧页面懒加载时请求不到旧 chunk。
# 旧资源应在确认没有旧页面使用后，再通过单独的清理任务删除。
# 用法: ./scripts/deploy-frontend-static.sh /home/vnollx/static /home/vnollx/static.next
set -euo pipefail

LIVE="${1:?用法: $0 <线上目录> <新包目录>}"
NEXT="${2:?用法: $0 <线上目录> <新包目录>}"

[[ -d "$NEXT" ]] || { echo "ERROR: 缺少新包目录 $NEXT" >&2; exit 1; }
[[ -f "$NEXT/index.html" ]] || { echo "ERROR: 新包缺少 index.html" >&2; exit 1; }

mkdir -p "$LIVE"

if command -v rsync >/dev/null 2>&1; then
  # 先铺带 hash 的新资源，旧 index.html 仍可用
  rsync -a --exclude index.html --exclude version.json "$NEXT"/ "$LIVE"/
  # 再换入口页
  [[ -f "$NEXT/index.html" ]] && cp -a "$NEXT/index.html" "$LIVE/index.html"
  [[ -f "$NEXT/version.json" ]] && cp -a "$NEXT/version.json" "$LIVE/version.json"
else
  # 无 rsync 时同样先复制除入口页之外的资源，入口页最后切换。
  (
    cd "$NEXT"
    find . -mindepth 1 ! -path './index.html' ! -path './version.json' -print0
  ) | while IFS= read -r -d '' rel; do
    src="$NEXT/$rel"
    dest="$LIVE/$rel"
    if [[ -d "$src" ]]; then
      mkdir -p "$dest"
    else
      mkdir -p "$(dirname "$dest")"
      cp -a "$src" "$dest"
    fi
  done
  cp -a "$NEXT/index.html" "$LIVE/index.html"
  [[ -f "$NEXT/version.json" ]] && cp -a "$NEXT/version.json" "$LIVE/version.json"
fi

rm -rf "$NEXT"
echo "已无感切换: $LIVE"
