#!/usr/bin/env bash
# 蓝绿更新 Vnollx 后端：临时 vnollx-next 顶流量，结束后仍是 vnollx + 127.0.0.1:8164。
# 用法（在 /home/vnollx）：
#   ./scripts/deploy-backend.sh
#   ./scripts/deploy-backend.sh --skip-load
#   ./scripts/deploy-backend.sh --dry-run
set -euo pipefail

DEPLOY_DIR="${DEPLOY_DIR:-/home/vnollx}"
COMPOSE_FILE="${COMPOSE_FILE:-$DEPLOY_DIR/docker-compose.yml}"
IMAGE_TAR="${IMAGE_TAR:-$DEPLOY_DIR/vnollx-prod-images.tar}"
NGINX_CONTAINER="${NGINX_CONTAINER:-vnollx-web}"
TARGET_FILE="$DEPLOY_DIR/nginx/conf.d/includes/backend-target.conf"
HEALTH_TIMEOUT_SEC="${HEALTH_TIMEOUT_SEC:-240}"
DRAIN_SEC="${DRAIN_SEC:-8}"
GATEWAY_HEALTH_URL="${GATEWAY_HEALTH_URL:-http://127.0.0.1:2791/api/v1/problem/count}"
SKIP_LOAD=0
DRY_RUN=0

cd "$DEPLOY_DIR"

for arg in "$@"; do
  case "$arg" in
    --skip-load) SKIP_LOAD=1 ;;
    --dry-run) DRY_RUN=1 ;;
    -h|--help)
      echo "用法: $0 [--skip-load] [--dry-run]"
      exit 0
      ;;
    *)
      echo "未知参数: $arg" >&2
      exit 1
      ;;
  esac
done

log() { echo "[$(date '+%H:%M:%S')] $*"; }
die() { echo "ERROR: $*" >&2; exit 1; }

compose() {
  docker compose -f "$COMPOSE_FILE" "$@"
}

read_target() {
  if [[ -f "$TARGET_FILE" ]]; then
    grep -oE 'vnollx(-next)?' "$TARGET_FILE" | tail -1
  else
    echo vnollx
  fi
}

health_ok() {
  curl -sf --connect-timeout 5 "$1" >/dev/null
}

container_ip() {
  local name="$1"
  docker inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}} {{end}}' "$name" 2>/dev/null \
    | awk 'NF {print $1; exit}'
}

# 直接访问容器内部 8080，不依赖宿主机端口映射（兼容旧容器映射 8080/8164 的情况）
container_healthy() {
  local name="$1"
  local ip
  ip="$(container_ip "$name")"
  [[ -n "$ip" ]] || return 1
  curl -sf --connect-timeout 5 "http://$ip:8080/api/v1/problem/count" >/dev/null
}

wait_healthy() {
  local name="$1"
  local label="$2"
  local elapsed=0
  log "等待 ${label} 健康（最多 ${HEALTH_TIMEOUT_SEC}s）..."
  while (( elapsed < HEALTH_TIMEOUT_SEC )); do
    if container_healthy "$name"; then
      log "${label} 已健康"
      return 0
    fi
    sleep 3
    elapsed=$((elapsed + 3))
    echo "  ... ${elapsed}s"
  done
  return 1
}

write_backend_target() {
  local name="$1"
  local backup
  backup="$(mktemp)"
  case "$name" in
    vnollx|vnollx-next) ;;
    *) die "非法后端目标: $name" ;;
  esac
  if [[ -f "$TARGET_FILE" ]]; then
    cp "$TARGET_FILE" "$backup"
  fi
  cat > "$TARGET_FILE" <<EOF
# 当前 Nginx 转发的后端 Compose 服务名。日常必须是 vnollx。
# 由 scripts/deploy-backend.sh 在蓝绿切换时改写，结束后写回 vnollx。
set \$vnollx_backend ${name};
EOF
  if ! docker exec "$NGINX_CONTAINER" nginx -t >/dev/null; then
    if [[ -f "$backup" ]]; then
      mv "$backup" "$TARGET_FILE"
    fi
    die "Nginx 配置检查失败，已恢复原目标"
  fi
  rm -f "$backup"
  docker exec "$NGINX_CONTAINER" nginx -s reload >/dev/null
  log "Nginx 已指向 ${name}"
}

verify_via_nginx() {
  health_ok "$GATEWAY_HEALTH_URL"
}

cleanup_next() {
  compose --profile bluegreen stop vnollx-next >/dev/null 2>&1 || true
  compose --profile bluegreen rm -f vnollx-next >/dev/null 2>&1 || true
}

[[ -f "$COMPOSE_FILE" ]] || die "找不到 $COMPOSE_FILE"
grep -q 'vnollx-next:' "$COMPOSE_FILE" || die "docker-compose.yml 缺少 vnollx-next，请先同步编排文件"
[[ -f "$TARGET_FILE" ]] || die "缺少 $TARGET_FILE，请先同步 nginx 配置"
grep -q 'vnollx_backend' "$DEPLOY_DIR/nginx/conf.d/default.conf" || die "Nginx 尚未改为可切换后端，请先同步 nginx/conf.d"
docker exec "$NGINX_CONTAINER" test -f /etc/nginx/conf.d/includes/backend-target.conf >/dev/null 2>&1 \
  || die "Nginx 容器未挂载 includes/backend-target.conf，请先执行一次全量发布"
command -v curl >/dev/null || die "宿主机缺少 curl"

backend_image="$(awk '/^  vnollx:/{p=1} p&&/image:/{print $2; exit}' "$COMPOSE_FILE")"
[[ -n "$backend_image" ]] || die "无法从 compose 读取 vnollx 镜像名"

if [[ "$DRY_RUN" -eq 1 ]]; then
  log "只读预检，不会启容器、切流量或导入镜像"
  compose --profile bluegreen config --quiet
  docker exec "$NGINX_CONTAINER" nginx -t >/dev/null
  container_healthy vnollx || die "正式 vnollx 当前不健康"
  verify_via_nginx || die "经 Nginx 的健康检查失败"
  docker image inspect "$backend_image" >/dev/null || die "本地没有镜像 ${backend_image}"
  current="$(read_target)"
  [[ "$current" == "vnollx" ]] || die "Nginx 当前指向 ${current}，不是正式 vnollx，请先人工确认"
  log "预检通过。当前目标=${current}，可以执行正式蓝绿更新"
  compose ps vnollx vnollx-web
  exit 0
fi

if [[ "$SKIP_LOAD" -eq 0 ]]; then
  [[ -f "$IMAGE_TAR" ]] || die "找不到镜像包 $IMAGE_TAR"
  log "导入镜像 $IMAGE_TAR"
  docker load -i "$IMAGE_TAR"
else
  log "跳过 docker load（--skip-load）"
fi

current="$(read_target)"
log "当前 Nginx 目标: ${current}"

if [[ "$current" == "vnollx-next" ]]; then
  if container_healthy vnollx-next; then
    log "检测到上次未收尾，流量已在 vnollx-next，直接转正正式 vnollx"
  else
    die "流量指向 vnollx-next，但该容器不健康，请人工处理后再跑"
  fi
else
  if ! container_healthy vnollx; then
    die "正式 vnollx 当前不健康，放弃更新以免扩大故障"
  fi
  cleanup_next
  log "启动临时后端 vnollx-next"
  compose --profile bluegreen up -d --no-deps --force-recreate --pull never vnollx-next
  if ! wait_healthy vnollx-next "vnollx-next"; then
    cleanup_next
    die "临时后端未在 ${HEALTH_TIMEOUT_SEC}s 内健康，已保持旧 vnollx"
  fi
  write_backend_target vnollx-next
  if ! verify_via_nginx; then
    write_backend_target vnollx
    cleanup_next
    die "切换到 vnollx-next 后网关健康检查失败，已切回 vnollx"
  fi
  log "等待 ${DRAIN_SEC}s，让前端 WebSocket 重连到新后端"
  sleep "$DRAIN_SEC"
fi

log "用新镜像重建正式 vnollx（流量仍在 vnollx-next）"
compose up -d --no-deps --force-recreate --pull never vnollx
if ! wait_healthy vnollx "vnollx"; then
  echo "ERROR: 正式 vnollx 未起来。流量仍在 vnollx-next，不要关它。" >&2
  echo "排查: docker compose logs --tail=200 vnollx" >&2
  echo "恢复后可重跑: $0 --skip-load" >&2
  exit 1
fi

write_backend_target vnollx
if ! verify_via_nginx; then
  write_backend_target vnollx-next
  die "切回 vnollx 后网关健康检查失败，已重新指向 vnollx-next"
fi

log "等待 ${DRAIN_SEC}s 后删除临时容器"
sleep "$DRAIN_SEC"
cleanup_next

log "蓝绿更新完成：vnollx + 127.0.0.1:8164"
compose ps vnollx vnollx-web
