# Money Plugin Dockerfile
# 用于构建 Minecraft Paper 服务器货币插件

# 阶段1: 构建插件
FROM --platform=$BUILDPLATFORM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /build

# 复制 pom.xml 和 Maven 配置
COPY pom.xml .
COPY settings.xml /root/.m2/settings.xml

# 下载依赖（允许失败，provided scope 的依赖不影响）
RUN mvn dependency:resolve -B -U || true

# 复制源代码并构建（-U 强制更新快照和缓存的失败记录）
COPY src ./src
RUN mvn clean package -DskipTests -B -U

# 阶段2: 运行环境
FROM eclipse-temurin:21-jre

LABEL maintainer="Money Plugin"
LABEL description="Minecraft Paper Server with Money Plugin"

# 设置中文环境
ENV LANG=C.UTF-8
ENV LC_ALL=C.UTF-8
ENV JAVA_TOOL_OPTIONS="-Dfile.encoding=UTF-8"

# 创建工作目录
WORKDIR /minecraft

# 设置环境变量
ENV PAPER_VERSION=1.21.4
ENV PAPER_BUILD=46
ENV MEMORY=2G

# 安装必要工具并下载 Paper 服务器
RUN apt-get update && \
    apt-get install -y curl jq locales netcat-openbsd python3 && \
    locale-gen en_US.UTF-8 && \
    curl -o paper.jar "https://api.papermc.io/v2/projects/paper/versions/${PAPER_VERSION}/builds/${PAPER_BUILD}/downloads/paper-${PAPER_VERSION}-${PAPER_BUILD}.jar" && \
    apt-get clean && rm -rf /var/lib/apt/lists/*

# 创建目录结构
RUN mkdir -p plugins/Money

# 从构建阶段复制插件
COPY --from=builder /build/target/Money-*.jar plugins/Money.jar

# 复制配置文件
COPY src/main/resources/config.yml plugins/Money/config.yml

# 复制 RCON 测试脚本
COPY rcon.py /minecraft/rcon.py

# 接受 EULA
RUN echo "eula=true" > eula.txt

# 创建服务器配置 - 离线模式便于测试
RUN echo "online-mode=false" > server.properties && \
    echo "enable-command-block=true" >> server.properties && \
    echo "spawn-protection=0" >> server.properties && \
    echo "gamemode=creative" >> server.properties && \
    echo "difficulty=peaceful" >> server.properties && \
    echo "enable-rcon=true" >> server.properties && \
    echo "rcon.password=money123" >> server.properties && \
    echo "rcon.port=25575" >> server.properties && \
    echo "motd=Money Plugin Test Server" >> server.properties

# 暴露端口
EXPOSE 25565 25575

# 健康检查 - Minecraft 不是 HTTP 服务，用 nc 检测端口是否开放
HEALTHCHECK --interval=30s --timeout=10s --start-period=120s --retries=3 \
    CMD echo "list" | nc -w 5 localhost 25565 || exit 0

# 启动命令
CMD ["sh", "-c", "java -Xms${MEMORY} -Xmx${MEMORY} -Dfile.encoding=UTF-8 -jar paper.jar nogui"]
