@echo off
REM Windows build script for BDBodyTracking library

setlocal

REM Check for JAVA_HOME
if "%JAVA_HOME%"=="" (
    echo Error: JAVA_HOME is not set
    echo Please set JAVA_HOME to your JDK installation directory
    echo Example: set JAVA_HOME=C:\Program Files\Java\jdk-21
    exit /b 1
)

echo Building BDBodyTracking library for Windows...
echo JAVA_HOME: %JAVA_HOME%
echo.
echo Note: OpenXR libraries are already loaded by LWJGL, so we don't need to link against them.
echo This is just a minimal JNI stub to call function pointers.
echo No OpenXR headers needed - we use forward declarations.

REM Check for MinGW
where gcc >nul 2>&1
if %ERRORLEVEL% EQU 0 (
    echo Using MinGW GCC...
    gcc -shared -fPIC -O2 -Wall ^
        -I"%JAVA_HOME%\include" ^
        -I"%JAVA_HOME%\include\win32" ^
        BDBodyTracking.c ^
        -o lwjgl_bd_body_tracking.dll
    
    if %ERRORLEVEL% EQU 0 (
        echo Success! Built lwjgl_bd_body_tracking.dll
        echo.
        echo To use:
        echo   - Copy lwjgl_bd_body_tracking.dll to the same directory as the mod jar
        echo   - Or add its directory to PATH
    ) else (
        echo Build failed!
        exit /b 1
    )
) else (
    echo.
    echo MinGW GCC not found. You can:
    echo   1. Install MinGW-w64 and add it to PATH
    echo   2. Use Visual Studio Developer Command Prompt with MSVC
    echo   3. Use the manual build commands in README.md
    echo.
    echo For MSVC, use:
    echo   cl /LD /I"%%JAVA_HOME%%\include" /I"%%JAVA_HOME%%\include\win32" ^
    echo      BDBodyTracking.c /Fe:lwjgl_bd_body_tracking.dll
    exit /b 1
)

