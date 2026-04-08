#!/bin/bash
# Money Plugin 快速启动脚本

set -e

echo "=========================================="
echo "  Money Plugin - Minecraft Server 启动器"
echo "=========================================="

# 检查 Docker 是否安装
if ! command -v docker &> /dev/null; then
    echo "错误: Docker 未安装, 请先安装 Docker"
    exit 1
fi

# 检查 docker-compose 是否安装
if ! command -v docker-compose &> /dev/null && ! docker compose version &> /dev/null; then
    echo "错误: docker-compose 未安装, 请先安装 docker-compose"
    exit 1
fi

# 进入项目根目录
cd "$(dirname "$0")/.."

echo ""
echo "[1/3] 清理旧容器..."
docker-compose down 2>/dev/null || true

echo ""
echo "[2/3] 构建并启动服务器..."
docker-compose up --build -d

echo ""
echo "[3/3] 等待服务器启动..."
echo "服务器正在启动中, 请稍候约 60-90 秒..."

# 等待服务器启动
sleep 10

echo ""
echo "=========================================="
echo "  启动完成!"
echo "=========================================="
echo ""
echo "服务器地址: localhost:25565"
echo "服务器模式: 离线模式 (可使用任意用户名)"
echo ""
echo "查看日志: docker-compose logs -f minecraft"
echo "停止服务: docker-compose down"
echo "进入控制台: docker attach money-minecraft-server"
echo "  (退出控制台: Ctrl+P, Ctrl+Q)"
echo ""
echo "测试步骤:"
echo "1. 使用 Minecraft 1.21.x 客户端连接 localhost:25565"
echo "2. 进入游戏后输入 /op <你的用户名> 获取OP权限"
echo "3. 按照 scripts/test-commands.txt 中的命令进行测试"
echo ""
