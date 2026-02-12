#!/bin/bash
# Android NDK build script for BDBodyTracking library (Pico/QuestCraft)

set -e

# Configuration
ANDROID_NDK="${ANDROID_NDK:-$NDK_ROOT}"
ANDROID_ABI="${ANDROID_ABI:-arm64-v8a}"
ANDROID_PLATFORM="${ANDROID_PLATFORM:-android-21}"
LIB_NAME="liblwjgl_bd_body_tracking.so"

# Check for Android NDK
if [ -z "$ANDROID_NDK" ]; then
    echo "Error: ANDROID_NDK is not set"
    echo "Please set ANDROID_NDK to your Android NDK installation directory"
    echo "Example: export ANDROID_NDK=/path/to/android-ndk-r25c"
    exit 1
fi

if [ ! -d "$ANDROID_NDK" ]; then
    echo "Error: Android NDK directory not found: $ANDROID_NDK"
    exit 1
fi

echo "Building BDBodyTracking library for Android..."
echo "NDK: $ANDROID_NDK"
echo "ABI: $ANDROID_ABI"
echo "Platform: $ANDROID_PLATFORM"
echo ""
echo "Note: OpenXR libraries are already loaded by LWJGL, so we don't need to link against them."
echo "This is just a minimal JNI stub to call function pointers."

# Set up NDK toolchain - detect platform
UNAME_S=$(uname -s 2>/dev/null || echo "Linux")
if [[ "$UNAME_S" == "Linux" ]]; then
    TOOLCHAIN_PLATFORM="linux-x86_64"
elif [[ "$UNAME_S" == "Darwin" ]]; then
    TOOLCHAIN_PLATFORM="darwin-x86_64"
elif [[ "$UNAME_S" == *"MINGW"* ]] || [[ "$UNAME_S" == *"MSYS"* ]] || [[ "$UNAME_S" == *"CYGWIN"* ]]; then
    TOOLCHAIN_PLATFORM="windows-x86_64"
else
    TOOLCHAIN_PLATFORM="linux-x86_64"
fi

TOOLCHAIN="$ANDROID_NDK/toolchains/llvm/prebuilt/$TOOLCHAIN_PLATFORM"

# If not found, try to auto-detect
if [ ! -d "$TOOLCHAIN" ]; then
    # Try to find any prebuilt directory (including platform subdirectories)
    PREBUILT_DIR=$(find "$ANDROID_NDK/toolchains/llvm/prebuilt" -maxdepth 2 -type d -name "bin" 2>/dev/null | head -1 | sed 's|/bin$||')
    if [ -n "$PREBUILT_DIR" ] && [ -d "$PREBUILT_DIR" ]; then
        TOOLCHAIN="$PREBUILT_DIR"
        echo "Auto-detected toolchain: $TOOLCHAIN"
    fi
fi

if [ ! -d "$TOOLCHAIN" ]; then
    echo "Error: Could not find NDK toolchain in $ANDROID_NDK"
    echo "Looked for: $ANDROID_NDK/toolchains/llvm/prebuilt/$TOOLCHAIN_PLATFORM"
    echo "Please check your NDK installation"
    exit 1
fi

# Determine compiler and sysroot arch based on ABI
# Try different compiler naming conventions (NDK versions differ)
PLATFORM_NUM="${ANDROID_PLATFORM#android-}"
case "$ANDROID_ABI" in
    arm64-v8a)
        # Try different compiler names
        if [ -f "$TOOLCHAIN/bin/aarch64-linux-android${PLATFORM_NUM}-clang" ]; then
            CC="$TOOLCHAIN/bin/aarch64-linux-android${PLATFORM_NUM}-clang"
        elif [ -f "$TOOLCHAIN/bin/aarch64-linux-android${PLATFORM_NUM}-clang.exe" ]; then
            CC="$TOOLCHAIN/bin/aarch64-linux-android${PLATFORM_NUM}-clang.exe"
        elif [ -f "$TOOLCHAIN/bin/llvm-ar" ]; then
            # Use clang directly with target flag
            CC="$TOOLCHAIN/bin/clang"
            ARCH_FLAGS="-target aarch64-linux-android${PLATFORM_NUM} -march=armv8-a"
        else
            CC="$TOOLCHAIN/bin/aarch64-linux-android${PLATFORM_NUM}-clang"
        fi
        if [[ ! "$ARCH_FLAGS" == *"-target"* ]]; then
            ARCH_FLAGS="-march=armv8-a"
        fi
        SYSROOT_ARCH="arm64"
        ;;
    armeabi-v7a)
        if [ -f "$TOOLCHAIN/bin/armv7a-linux-androideabi${PLATFORM_NUM}-clang" ]; then
            CC="$TOOLCHAIN/bin/armv7a-linux-androideabi${PLATFORM_NUM}-clang"
        elif [ -f "$TOOLCHAIN/bin/armv7a-linux-androideabi${PLATFORM_NUM}-clang.exe" ]; then
            CC="$TOOLCHAIN/bin/armv7a-linux-androideabi${PLATFORM_NUM}-clang.exe"
        else
            CC="$TOOLCHAIN/bin/clang"
            ARCH_FLAGS="-target armv7a-linux-androideabi${PLATFORM_NUM} -march=armv7-a -mfloat-abi=softfp -mfpu=neon"
        fi
        if [[ ! "$ARCH_FLAGS" == *"-target"* ]]; then
            ARCH_FLAGS="-march=armv7-a -mfloat-abi=softfp -mfpu=neon"
        fi
        SYSROOT_ARCH="arm"
        ;;
    x86_64)
        if [ -f "$TOOLCHAIN/bin/x86_64-linux-android${PLATFORM_NUM}-clang" ]; then
            CC="$TOOLCHAIN/bin/x86_64-linux-android${PLATFORM_NUM}-clang"
        elif [ -f "$TOOLCHAIN/bin/x86_64-linux-android${PLATFORM_NUM}-clang.exe" ]; then
            CC="$TOOLCHAIN/bin/x86_64-linux-android${PLATFORM_NUM}-clang.exe"
        else
            CC="$TOOLCHAIN/bin/clang"
            ARCH_FLAGS="-target x86_64-linux-android${PLATFORM_NUM} -march=x86-64"
        fi
        if [[ ! "$ARCH_FLAGS" == *"-target"* ]]; then
            ARCH_FLAGS="-march=x86-64"
        fi
        SYSROOT_ARCH="x86_64"
        ;;
    x86)
        if [ -f "$TOOLCHAIN/bin/i686-linux-android${PLATFORM_NUM}-clang" ]; then
            CC="$TOOLCHAIN/bin/i686-linux-android${PLATFORM_NUM}-clang"
        elif [ -f "$TOOLCHAIN/bin/i686-linux-android${PLATFORM_NUM}-clang.exe" ]; then
            CC="$TOOLCHAIN/bin/i686-linux-android${PLATFORM_NUM}-clang.exe"
        else
            CC="$TOOLCHAIN/bin/clang"
            ARCH_FLAGS="-target i686-linux-android${PLATFORM_NUM} -march=i686"
        fi
        if [[ ! "$ARCH_FLAGS" == *"-target"* ]]; then
            ARCH_FLAGS="-march=i686"
        fi
        SYSROOT_ARCH="x86"
        ;;
    *)
        echo "Error: Unsupported ABI: $ANDROID_ABI"
        echo "Supported ABIs: arm64-v8a, armeabi-v7a, x86_64, x86"
        exit 1
        ;;
esac

if [ ! -f "$CC" ]; then
    echo "Error: Compiler not found: $CC"
    exit 1
fi

# Build flags
CFLAGS="-fPIC -O2 -Wall -fvisibility=hidden"
LDFLAGS="-shared -Wl,-soname,$LIB_NAME"

# Include paths (JNI headers from NDK)
# JNI headers are in the toolchain's sysroot
JNI_INCLUDES="-I$TOOLCHAIN/sysroot/usr/include"
if [ -d "$TOOLCHAIN/sysroot/usr/include/android" ]; then
    JNI_INCLUDES="$JNI_INCLUDES -I$TOOLCHAIN/sysroot/usr/include/android"
fi
# Also try the NDK's main sysroot as fallback
if [ -d "$ANDROID_NDK/sysroot/usr/include" ]; then
    JNI_INCLUDES="$JNI_INCLUDES -I$ANDROID_NDK/sysroot/usr/include"
fi
INCLUDES="$JNI_INCLUDES"

echo "Compiling..."
echo "Using compiler: $CC"
echo "Include paths: $INCLUDES"
echo "Sysroot: $ANDROID_NDK/platforms/$ANDROID_PLATFORM/arch-$SYSROOT_ARCH"

# Build the library
"$CC" $CFLAGS $ARCH_FLAGS $INCLUDES $LDFLAGS \
    BDBodyTracking.c \
    -o "$LIB_NAME" \
    --sysroot="$ANDROID_NDK/platforms/$ANDROID_PLATFORM/arch-$SYSROOT_ARCH" \
    -llog

if [ $? -eq 0 ]; then
    echo ""
    echo "Success! Built $LIB_NAME for $ANDROID_ABI"
    echo ""
    echo "To use in QuestCraft:"
    echo "  1. Copy $LIB_NAME to your QuestCraft mod's native library directory"
    echo "  2. The library should be in: assets/natives/android/$ANDROID_ABI/"
    echo "  3. Or place it where Java can find it via System.loadLibrary()"
    echo ""
    echo "Library location: $(pwd)/$LIB_NAME"
else
    echo "Build failed!"
    exit 1
fi

