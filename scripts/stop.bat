@echo off
chcp 65001 >nul
cd /d "%~dp0\.."

echo 停止 Minecraft 服务器...
docker-compose down

echo 服务器已停止
pause
