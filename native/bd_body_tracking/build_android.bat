@echo off
REM Android NDK build script for Windows

setlocal

set ANDROID_NDK=%LOCALAPPDATA%\Android\Sdk\ndk\26.1.10909125
set ANDROID_ABI=arm64-v8a
set ANDROID_PLATFORM=android-21

if not exist "%ANDROID_NDK%" (
    echo Error: Android NDK not found at %ANDROID_NDK%
    exit /b 1
)

set TOOLCHAIN=%ANDROID_NDK%\toolchains\llvm\prebuilt\windows-x86_64
set CC=%TOOLCHAIN%\bin\aarch64-linux-android21-clang.cmd
set SYSROOT=%ANDROID_NDK%\platforms\%ANDROID_PLATFORM%\arch-arm64
set JNI_INCLUDE=%TOOLCHAIN%\sysroot\usr\include

echo Building BDBodyTracking library for Android...
echo NDK: %ANDROID_NDK%
echo ABI: %ANDROID_ABI%
echo.
echo Compiling...

REM Note: We don't actually need to link against log or other libs since we only call function pointers
REM OpenXR is already loaded by LWJGL, so we just need to compile the JNI stub
"%CC%" -shared -fPIC -O2 -Wall ^
    -I"%JNI_INCLUDE%" ^
    BDBodyTracking.c ^
    -o liblwjgl_bd_body_tracking.so ^
    --sysroot="%SYSROOT%" ^
    -nostdlib ^
    -Wl,-shared,-soname,liblwjgl_bd_body_tracking.so

if %ERRORLEVEL% EQU 0 (
    echo.
    echo Success! Built liblwjgl_bd_body_tracking.so
    dir liblwjgl_bd_body_tracking.so
) else (
    echo Build failed!
    exit /b 1
)

