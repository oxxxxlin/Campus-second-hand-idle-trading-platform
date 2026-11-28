# =====================================================================
# 校园闲置集市 · Docker 镜像
# 用途：Render / Railway / Koyeb 等容器平台一键部署
#
# 构建：docker build -t campus-trade .
# 运行：docker run -p 8080:8080 -e SPRING_PROFILES_ACTIVE=prod \
#         -e SPRING_DATASOURCE_URL="jdbc:mysql://host:3306/campus_trade?..." \
#         -e SPRING_DATASOURCE_USERNAME=xxx -e SPRING_DATASOURCE_PASSWORD=xxx \
#         campus-trade
# =====================================================================

# ---------- 阶段一：编译打包 ----------
# 项目目标字节码是 Java 8（major 52），用 JDK 21 编译可保持向后兼容；
# 限制 Maven 堆内存，避免在 512MB 的免费构建机上被 OOM Kill
FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /build
ENV MAVEN_OPTS="-Xmx384m -XX:+UseSerialGC"

# 先只拷 pom，利用 Docker 层缓存：源码改动时不必重新下载依赖
COPY pom.xml .
RUN mvn -B -q dependency:go-offline || mvn -B -q dependency:resolve

COPY src ./src
RUN mvn -B -q -DskipTests package \
    && cp target/campus-trade.jar /build/app.jar

# ---------- 阶段二：运行 ----------
FROM eclipse-temurin:17-jre
WORKDIR /app

ENV TZ=Asia/Shanghai \
    LANG=C.UTF-8 \
    UPLOAD_PATH=/tmp/uploads/ \
    LOGGING_FILE_NAME=/tmp/logs/campus-trade.log

# 免费容器只有 512MB：堆按 60% 封顶，串行 GC 减少线程与内存开销
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60 -XX:MaxMetaspaceSize=128m -XX:+UseSerialGC -Xss512k -Duser.timezone=Asia/Shanghai -Dfile.encoding=UTF-8"

COPY --from=builder /build/app.jar /app/app.jar
RUN mkdir -p /tmp/uploads /tmp/logs

EXPOSE 8080

# Render 会注入 PORT（默认 10000），本地运行时回落到 8080；
# JAVA_TOOL_OPTIONS 由 JVM 自动读取，不必在命令行重复传
ENTRYPOINT ["sh", "-c", "exec java -Dserver.port=${PORT:-8080} -jar /app/app.jar"]
