#!/bin/bash
# Money Plugin 停止脚本

cd "$(dirname "$0")/.."

echo "停止 Minecraft 服务器..."
docker-compose down

echo "服务器已停止"
