@echo off
set JAVA_HOME=D:\App\toolchain\jdk17
set OPENLEAF_CN_MIRRORS=true
cd /d D:\Dev\openleaf
call D:\App\toolchain\gradle\bin\gradle.bat %* --console=plain
echo BUILD_RC=%ERRORLEVEL%
