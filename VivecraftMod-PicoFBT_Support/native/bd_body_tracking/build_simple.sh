#!/bin/bash
# Simple direct build for Android

ANDROID_NDK="/mnt/c/Users/flori/AppData/Local/Android/Sdk/ndk/26.1.10909125"
TOOLCHAIN="$ANDROID_NDK/toolchains/llvm/prebuilt/windows-x86_64"
CC="$TOOLCHAIN/bin/aarch64-linux-android21-clang"
SYSROOT="$ANDROID_NDK/platforms/android-21/arch-arm64"
JNI_INCLUDE="$TOOLCHAIN/sysroot/usr/include"

echo "Building..."
"$CC" -shared -fPIC -O2 -Wall \
    -I"$JNI_INCLUDE" \
    BDBodyTracking.c \
    -o liblwjgl_bd_body_tracking.so \
    --sysroot="$SYSROOT" \
    -llog

if [ $? -eq 0 ]; then
    echo "Success!"
    ls -lh liblwjgl_bd_body_tracking.so
    file liblwjgl_bd_body_tracking.so
else
    echo "Build failed!"
    exit 1
fi

