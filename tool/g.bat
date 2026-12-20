@echo off
set JAVA_HOME=D:\App\toolchain\jdk17
cd /d D:\Dev\openleaf
call D:\App\toolchain\gradle\bin\gradle.bat %* --console=plain
echo BUILD_RC=%ERRORLEVEL%
