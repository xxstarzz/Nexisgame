@echo off
setlocal enabledelayedexpansion
title Nexi's Playground
cd /d "%~dp0pc-desktop"

set "ROOT_DIR=%~dp0"
set "PC_DIR=%ROOT_DIR%pc-desktop"
set "DIST_LAUNCHER=%PC_DIR%\build\compose\binaries\main\app\NexisPlayground\NexisPlayground.exe"
set "JARS_DIR=%PC_DIR%\build\compose\jars"

rem Resolve Java executable (JAVA_HOME takes precedence if set)
set "JAVA_EXE=java"
if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\java.exe" (
        set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
    )
)

"%JAVA_EXE%" -version >nul 2>&1
if %ERRORLEVEL% neq 0 (
    echo.
    echo [ERROR] Java was not found on PATH or in JAVA_HOME.
    echo Please install JDK 17+ and make sure "java" is available in your PATH.
    echo.
    pause
    exit /b 1
)

if /i "%~1"=="--gradle" goto run_gradle
if /i "%~1"=="--build" goto do_build
if /i "%~1"=="--rebuild" goto do_build

call :find_uber_jar
if defined UBER_JAR (
    echo Launching Nexi's Playground...
    "%JAVA_EXE%" -Dsun.java2d.dpiaware=true -jar "!UBER_JAR!" %*
    if !ERRORLEVEL! neq 0 (
        echo.
        echo Nexi's Playground exited with error code !ERRORLEVEL!.
        pause
        exit /b !ERRORLEVEL!
    )
    exit /b 0
)

if exist "%DIST_LAUNCHER%" (
    echo Launching Nexi's Playground...
    start "" "%DIST_LAUNCHER%" %*
    exit /b 0
)

:do_build
echo Building Nexi's Playground (first launch or --build)...
call "%PC_DIR%\gradlew.bat" --no-daemon packageUberJarForCurrentOS
if !ERRORLEVEL! neq 0 (
    echo.
    echo [ERROR] Build failed. Check JDK 17+ and the Gradle output above.
    pause
    exit /b !ERRORLEVEL!
)

call :find_uber_jar
if defined UBER_JAR (
    echo Launching Nexi's Playground...
    "%JAVA_EXE%" -Dsun.java2d.dpiaware=true -jar "!UBER_JAR!"
    if !ERRORLEVEL! neq 0 (
        echo.
        echo Nexi's Playground exited with error code !ERRORLEVEL!.
        pause
        exit /b !ERRORLEVEL!
    )
    exit /b 0
)

:run_gradle
echo Launching Nexi's Playground via Gradle...
call "%PC_DIR%\gradlew.bat" --no-daemon run
if !ERRORLEVEL! neq 0 (
    echo.
    echo [ERROR] Launch failed. Check JDK 17+ and the Gradle output above.
    pause
    exit /b !ERRORLEVEL!
)
exit /b 0

:find_uber_jar
set "UBER_JAR="
if exist "%JARS_DIR%" (
    for %%F in ("%JARS_DIR%\NexisPlayground-windows-*.jar") do (
        set "UBER_JAR=%%~fF"
    )
)
exit /b 0
