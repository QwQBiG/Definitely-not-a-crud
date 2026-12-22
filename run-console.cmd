@echo off
rem 终端版启动脚本：和网页版共用同一个 jar、同一套业务和同一个 MySQL。
rem 请先设置环境变量 DB_PASSWORD 与 REDIS_PASSWORD，再运行本脚本。
chcp 65001 >nul
setlocal
set "ROOT=%~dp0"
set "JAR=%ROOT%backend\car-sales-boot\target\car-sales-boot.jar"
if not exist "%JAR%" (
  echo [提示] 还没有构建后端，请先在 backend 目录执行 mvn clean package
  pause
  exit /b 1
)
java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -jar "%JAR%" --console
endlocal
