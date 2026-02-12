# Application.mk for BDBodyTracking library
# For building with Android NDK

# Build for all supported ABIs (or specify: APP_ABI := arm64-v8a armeabi-v7a)
APP_ABI := arm64-v8a

# Minimum Android API level (Android 5.0 Lollipop)
APP_PLATFORM := android-21

# Use clang compiler
APP_CLANG := true

# C++ standard (not needed for C, but good to have)
NDK_TOOLCHAIN_VERSION := clang

