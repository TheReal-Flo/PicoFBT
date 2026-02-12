# Android.mk for BDBodyTracking library
# For building with Android NDK

LOCAL_PATH := $(call my-dir)

include $(CLEAR_VARS)

LOCAL_MODULE := lwjgl_bd_body_tracking
LOCAL_SRC_FILES := BDBodyTracking.c

# Compiler flags
LOCAL_CFLAGS := -fPIC -O2 -Wall -fvisibility=hidden

# Note: OpenXR libraries are already loaded by LWJGL, so we don't need to link against them
# This is just a minimal JNI stub to call function pointers

# Include JNI headers from NDK
LOCAL_C_INCLUDES := $(NDK_ROOT)/sysroot/usr/include

# Build as shared library
include $(BUILD_SHARED_LIBRARY)

