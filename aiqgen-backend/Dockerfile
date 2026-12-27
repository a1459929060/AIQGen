# syntax=docker/dockerfile:1
# ============ 构建阶段：Maven 打包 ============
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build

# 先只拷 pom 以复用依赖缓存（go-offline 失败不阻断，后续 package 会补齐）
COPY pom.xml ./
RUN mvn -q -B -DskipTests dependency:go-offline || true

# 拷贝源码并打包（跳过测试，测试走 tests/ 工程）
COPY src ./src
RUN mvn -q -B -DskipTests package

# ============ 运行阶段：JRE ============
FROM eclipse-temurin:17-jre
# 装 curl 用于容器健康检查
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY --from=build /build/target/*.jar app.jar

ENV TZ=Asia/Shanghai
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
