@echo off
chcp 65001 >nul
cd /d "%~dp0"
echo ============================================
echo   PocketAgent Windows - 一键启动
echo ============================================
if not exist node_modules (
  echo [1/3] 安装依赖...
  call npm install --no-audit --no-fund
)
if not exist node_modules\electron\dist\electron.exe (
  echo [2/3] 下载 Electron...
  set ELECTRON_MIRROR=https://npmmirror.com/mirrors/electron/
  node node_modules\electron\install.js
)
echo [3/3] 构建界面并启动...
call npm start
pause
