@echo off
setlocal
title Nexi's Playground (PC Desktop)
cd /d "%~dp0pc-desktop"

set "DIST_LAUNCHER=%~dp0pc-desktop\build\compose\binaries\main\app\NexisPlayground\NexisPlayground.exe"
set "UBER_JAR=%~dp0pc-desktop\build\compose\jars\NexisPlayground-windows-x64-1.0.0.jar"

if "%~1"=="--build" goto do_build

if exist "%UBER_JAR%" (
    echo Launching Nexi's Playground...
    java -Dsun.java2d.dpiaware=true -jar "%UBER_JAR%" %*
    exit /b %ERRORLEVEL%
)

if exist "%DIST_LAUNCHER%" (
    echo Launching Nexi's Playground...
    start "" "%DIST_LAUNCHER%" %*
    exit /b 0
)

:do_build
echo Building Nexi's Playground PC Desktop (first launch or --build)...
call "%~dp0pc-desktop\gradlew.bat" --no-daemon packageUberJarForCurrentOS
if %ERRORLEVEL% neq 0 (
    echo.
    echo Build failed! Check Java 25 and Gradle output above.
    pause
    exit /b %ERRORLEVEL%
)
if exist "%UBER_JAR%" (
    echo Launching Nexi's Playground...
    java -Dsun.java2d.dpiaware=true -jar "%UBER_JAR%" %*
    exit /b %ERRORLEVEL%
)
echo Fallback: launching via Gradle...
call "%~dp0pc-desktop\gradlew.bat" --no-daemon run
exit /b %ERRORLEVEL%
