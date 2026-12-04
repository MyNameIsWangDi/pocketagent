@echo off
chcp 65001 >nul
cd /d "%~dp0"
echo ============================================
echo   PocketAgent Windows - 打包安装程序
echo ============================================
if not exist node_modules (
  echo [1/4] 安装依赖...
  call npm install --no-audit --no-fund
)
if not exist node_modules\electron\dist\electron.exe (
  echo [2/4] 下载 Electron...
  set ELECTRON_MIRROR=https://npmmirror.com/mirrors/electron/
  node node_modules\electron\install.js
)
echo [3/4] 生成图标与界面...
call npm run icon
call npm run build:ui
echo [4/4] 打包 NSIS 安装包...
set ELECTRON_MIRROR=https://npmmirror.com/mirrors/electron/
set ELECTRON_BUILDER_BINARIES_MIRROR=https://npmmirror.com/mirrors/electron-builder-binaries/
call npx electron-builder --config electron-builder.json --win nsis
echo.
echo 完成！安装包在 release\ 目录。
explorer release
pause
