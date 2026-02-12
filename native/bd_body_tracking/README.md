# BDBodyTracking Native Library

This is a minimal JNI library that enables Pico body tracking support in QuestCraft/Vivecraft for Android.

**Note:** This library is specifically for Android (Pico headsets/QuestCraft). OpenXR libraries are already loaded by LWJGL, so we only need a minimal JNI stub to call function pointers.

## Building for Android

### Prerequisites

- Android NDK (r21 or later recommended)
- Set `ANDROID_NDK` environment variable to your NDK path

### Method 1: Using build_android.sh (Recommended)

```bash
# Set Android NDK path
export ANDROID_NDK=/path/to/android-ndk-r25c

# Set target ABI (arm64-v8a for most modern Android devices including Pico)
export ANDROID_ABI=arm64-v8a

# Build
cd native/bd_body_tracking
chmod +x build_android.sh
./build_android.sh
```

The library will be created as `liblwjgl_bd_body_tracking.so` for the specified ABI.

### Method 2: Using Android.mk (ndk-build)

```bash
# Set Android NDK path
export NDK_ROOT=/path/to/android-ndk-r25c

# Build
cd native/bd_body_tracking
$NDK_ROOT/ndk-build

# The library will be in: libs/arm64-v8a/liblwjgl_bd_body_tracking.so
```

### Method 3: Using CMake (if you prefer)

You can also use CMake with Android NDK, but the shell script is simpler for this small library.

## Installation in QuestCraft

After building for Android, you need to include the library in your QuestCraft mod:

### Option 1: Assets Directory (Recommended)
Place the library in your mod's assets:
```
assets/natives/android/arm64-v8a/liblwjgl_bd_body_tracking.so
```

### Option 2: JNI Library Path
The Java code will attempt to load the library via `System.loadLibrary("lwjgl_bd_body_tracking")`. Make sure the library is accessible from the Java library path.

### Option 3: APK Native Libraries
If building an APK, include the `.so` file in the APK's `lib/arm64-v8a/` directory.

## Dependencies

- **Android NDK** (r21 or later) - for building the native library
- **No OpenXR SDK needed** - OpenXR is already loaded by LWJGL in QuestCraft
- **No JDK needed** - JNI headers come with the Android NDK

## Troubleshooting

### "UnsatisfiedLinkError: no lwjgl_bd_body_tracking in java.library.path"
- Make sure the library file is in a location Java can find
- Check that the library name matches exactly (including `lib` prefix and extension)
- Verify the library was built for the correct architecture (32-bit vs 64-bit)

### "undefined reference to openxr functions"
- This shouldn't happen since we don't link against OpenXR
- OpenXR is loaded by LWJGL at runtime
- The function pointers are obtained via `xrGetInstanceProcAddr` in Java

### "Cannot find jni.h"
- Set `JAVA_HOME` environment variable to your JDK installation
- Make sure JDK (not just JRE) is installed

## What This Library Does

This library provides three simple JNI functions that:
1. Take a function pointer (obtained from `xrGetInstanceProcAddr`)
2. Cast it to the correct OpenXR function type
3. Call it with the provided arguments
4. Return the result

It's essentially a thin wrapper that allows Java to call native OpenXR extension functions through their function pointers.

