# ============================================================
# Vnollx OJ 后端生产镜像
# 复用宿主机已打包好的 target/*.jar，不在镜像内跑 Maven。
# 构建镜像前先在项目根目录执行：
#   mvn clean -DskipTests package
# ============================================================

FROM eclipse-temurin:21-jre-jammy

WORKDIR /app

COPY target/*.jar app.jar

RUN ln -sf /usr/share/zoneinfo/Asia/Shanghai /etc/localtime && \
    echo "Asia/Shanghai" > /etc/timezone

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
