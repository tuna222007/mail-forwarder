@echo off
cd /d %~dp0
if not exist config\app.properties (
  echo Chua co config\app.properties. Hay tao theo README.md truoc.
  pause
  exit /b 1
)
if not exist target\mail-forwarder-java21-1.0.0.jar (
  echo Dang build project...
  call mvn clean package
  if errorlevel 1 pause & exit /b 1
)
java -jar target\mail-forwarder-java21-1.0.0.jar
pause
