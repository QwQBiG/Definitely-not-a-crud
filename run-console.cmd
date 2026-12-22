@echo off
rem Console launcher. Keep this batch file ASCII-only for cmd.exe compatibility.
rem Set DB_PASSWORD and REDIS_PASSWORD before running this script.
chcp 65001 >nul
setlocal
set "ROOT=%~dp0"
set "JAR=%ROOT%backend\car-sales-boot\target\car-sales-boot.jar"
if not exist "%JAR%" (
  echo [INFO] Backend jar not found. Build it first.
  pause
  exit /b 1
)
java -Dfile.encoding=UTF-8 -Dstdin.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -jar "%JAR%" --console
endlocal