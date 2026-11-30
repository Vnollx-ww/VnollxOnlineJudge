# ============================================================
# Vnollx OJ 前端网关镜像
# 只包含 Nginx 配置；前端静态资源与配置目录由 docker-compose 挂载：
#   ./static        -> /usr/share/nginx/html
#   ./nginx/conf.d  -> /etc/nginx/conf.d
# 前端构建产物由生产发布脚本上传到宿主机 static/ 后无感替换。
# ============================================================

FROM nginx:alpine

RUN rm -f /etc/nginx/conf.d/default.conf
COPY nginx/conf.d /etc/nginx/conf.d

EXPOSE 3000

CMD ["nginx", "-g", "daemon off;"]
