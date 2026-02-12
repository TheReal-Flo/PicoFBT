#!/bin/bash
# Simple build script for BDBodyTracking library

set -e

# Detect platform
OS="$(uname -s)"
ARCH="$(uname -m)"

# Default paths (adjust as needed)
JAVA_HOME="${JAVA_HOME:-$(readlink -f $(which java) | sed "s:bin/java::")}"

echo "Building BDBodyTracking library..."
echo "Platform: $OS $ARCH"
echo "JAVA_HOME: $JAVA_HOME"
echo ""
echo "Note: OpenXR libraries are already loaded by LWJGL, so we don't need to link against them."
echo "This is just a minimal JNI stub to call function pointers."
echo "No OpenXR headers needed - we use forward declarations."

case "$OS" in
    Linux)
        LIB_NAME="liblwjgl_bd_body_tracking.so"
        JAVA_PLATFORM="linux"
        ;;
    Darwin)
        LIB_NAME="liblwjgl_bd_body_tracking.dylib"
        JAVA_PLATFORM="darwin"
        ;;
    *)
        echo "Unsupported platform: $OS"
        exit 1
        ;;
esac

# Check for required files
if [ ! -f "BDBodyTracking.c" ]; then
    echo "Error: BDBodyTracking.c not found"
    exit 1
fi

if [ ! -d "$JAVA_HOME/include" ]; then
    echo "Error: JAVA_HOME not set correctly or JDK not found"
    echo "Set JAVA_HOME to your JDK installation directory"
    exit 1
fi

# Build
echo "Compiling..."
gcc -shared -fPIC -O2 -Wall \
    -I"$JAVA_HOME/include" \
    -I"$JAVA_HOME/include/$JAVA_PLATFORM" \
    BDBodyTracking.c \
    -o "$LIB_NAME"

if [ $? -eq 0 ]; then
    echo "Success! Built $LIB_NAME"
    echo ""
    echo "To use:"
    echo "  - Copy $LIB_NAME to your Java library path"
    echo "  - Or place it in the same directory as the mod jar"
    echo "  - Or add its directory to LD_LIBRARY_PATH (Linux) or DYLD_LIBRARY_PATH (macOS)"
else
    echo "Build failed!"
    exit 1
fi

