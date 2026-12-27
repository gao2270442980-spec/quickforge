@echo off
chcp 65001 >nul
setlocal

set GRADLE_USER_HOME=G:\ModDev\gradle-home
set GRADLE=G:\ModDev\tools\gradle-8.5\bin\gradle.bat

echo ================================
echo   QuickForge 构建
echo   缓存目录: %GRADLE_USER_HOME%
echo ================================
echo.

call "%GRADLE%" build --console=plain
set CODE=%ERRORLEVEL%

echo.
if %CODE%==0 (
    echo [成功] jar 输出目录: build\libs
    dir /b build\libs\*.jar
) else (
    echo [失败] 退出码 %CODE%，看上面的日志
)
pause
