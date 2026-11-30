# go-judge 评测镜像：在官方镜像基础上补齐各语言工具链。
# 官方 go-judge 沙箱默认挂载容器的 /usr、/bin、/lib、/etc/alternatives，
# 因此工具链必须装在镜像内，路径需与后端 LanguageRunner 保持一致。
FROM criyle/go-judge:latest

# 使用国内 Debian 镜像源，安装 C++ / Python / Java 21 / Go / Node
RUN sed -i 's|deb.debian.org|mirrors.tuna.tsinghua.edu.cn|g' /etc/apt/sources.list.d/debian.sources \
 && apt-get update \
 && apt-get install -y --no-install-recommends \
      g++ \
      python3 \
      openjdk-21-jdk-headless \
      golang-go \
      nodejs \
      npm \
      ca-certificates \
 && rm -rf /var/lib/apt/lists/* \
 && if ! command -v node >/dev/null 2>&1 && command -v nodejs >/dev/null 2>&1; then \
      ln -s /usr/bin/nodejs /usr/bin/node; \
    fi \
 && npm config set registry https://registry.npmmirror.com \
 && npm install -g typescript \
 && if [ -x /usr/local/bin/tsc ] && [ ! -e /usr/bin/tsc ]; then \
      ln -s /usr/local/bin/tsc /usr/bin/tsc; \
    fi \
 && npm cache clean --force

# 构建期校验后端 LanguageRunner 实际使用的路径
RUN for p in /usr/bin/g++ /usr/bin/python3 /usr/bin/javac /usr/bin/java /usr/bin/go /usr/bin/node /usr/bin/tsc; do \
      test -x "$p" || { echo "missing $p"; exit 1; }; \
    done
