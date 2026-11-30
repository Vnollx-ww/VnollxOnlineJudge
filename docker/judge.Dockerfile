# ============================================================
# 基于现有 vnollx-judge 镜像生成 C++ 预编译头（PCH）。
# 编译参数必须与 CppRunner / SpecialMode 完全一致，否则 GCC 不会复用 PCH。
# 构建后替换 compose 使用的 vnollx-judge:latest：
#   docker build -t vnollx-judge:pch -f docker/judge.Dockerfile .
#   docker tag vnollx-judge:pch vnollx-judge:latest
#   docker compose up -d --no-deps --force-recreate go-judge
# ============================================================

FROM vnollx-judge:latest

RUN set -eux; \
    GCC_VER="$(g++ -dumpversion | cut -d. -f1)"; \
    HEADER="/usr/include/x86_64-linux-gnu/c++/${GCC_VER}/bits/stdc++.h"; \
    test -f "$HEADER"; \
    g++ -std=gnu++23 -O0 -pipe \
        -x c++-header "$HEADER" \
        -o "${HEADER}.gch"
