@echo off
setlocal
set VERSION=8.9
set BASE=%USERPROFILE%\.gradle\burgundy-dist
set HOME_DIR=%BASE%\gradle-%VERSION%
set BIN=%HOME_DIR%\bin\gradle.bat
if not exist "%BIN%" (
  if not exist "%BASE%" mkdir "%BASE%"
  echo Downloading Gradle %VERSION%...
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$u='https://services.gradle.org/distributions/gradle-%VERSION%-bin.zip'; $z='%BASE%\gradle-%VERSION%-bin.zip'; Invoke-WebRequest -Uri $u -OutFile $z; Expand-Archive -Force $z '%BASE%'; Remove-Item $z"
  if errorlevel 1 exit /b 1
)
call "%BIN%" %*
endlocal
