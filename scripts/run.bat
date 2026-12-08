@echo off
setlocal enabledelayedexpansion

cd /d "%~dp0\.."

if exist ".env" (
  for /f "usebackq tokens=1,* delims==" %%A in (".env") do (
    set "line=%%A"
    if not "!line:~0,1!"=="#" if not "%%A"=="" set "%%A=%%B"
  )
)

set "JAR=target\orbit-mission-control-1.0.0-all.jar"
if not exist "%JAR%" (
  echo Building ORBIT executable package...
  call mvn -q clean package -DskipTests
  if errorlevel 1 exit /b 1
)

java -jar "%JAR%" %*
