#include <jni.h>

/**
 * Minimal JNI implementation for Pico body tracking functions
 * 
 * These functions simply cast the function pointer and call it.
 * 
 * Note: OpenXR libraries are already loaded by LWJGL, so we don't need to link against them.
 * We use forward declarations for OpenXR types since the function pointers are already in memory.
 * 
 * The XR_BD_body_tracking extension types are defined here based on the Pico OpenXR documentation.
 */

// Forward declarations for OpenXR types (these are already loaded by LWJGL)
typedef int XrResult;
typedef void* XrSession;
typedef long long XrTime;
typedef void* XrSpace;
typedef int XrStructureType;

// OpenXR calling convention
#ifdef _WIN32
    #define XRAPI_PTR __stdcall
#else
    #define XRAPI_PTR
#endif

// Forward declarations for extension types
typedef struct XrBodyTrackerBD_T* XrBodyTrackerBD;
typedef struct XrBodyTrackerCreateInfoBD {
    XrStructureType type;
    const void* next;
    int jointSet;
} XrBodyTrackerCreateInfoBD;
typedef struct XrBodyJointsLocateInfoBD {
    XrStructureType type;
    const void* next;
    XrSpace baseSpace;
    XrTime time;
} XrBodyJointsLocateInfoBD;
typedef struct XrBodyJointLocationsBD {
    XrStructureType type;
    void* next;
    int allJointPosesTracked;
    uint32_t jointLocationCount;
    void* jointLocations;
} XrBodyJointLocationsBD;

JNIEXPORT jint JNICALL
Java_org_vivecraft_client_1vr_provider_openxr_BDBodyTracking_invokeCreateBodyTrackerBD
  (JNIEnv *env, jclass clazz, jlong funcPtr, jlong session, jlong createInfo, jlong bodyTracker)
{
    if (funcPtr == 0) {
        return -1; // XR_ERROR_FUNCTION_UNSUPPORTED
    }
    
    typedef XrResult (XRAPI_PTR *PFN_xrCreateBodyTrackerBD)(
        XrSession session,
        const XrBodyTrackerCreateInfoBD* createInfo,
        XrBodyTrackerBD* bodyTracker);
    
    PFN_xrCreateBodyTrackerBD func = (PFN_xrCreateBodyTrackerBD)funcPtr;
    return func((XrSession)session, (const XrBodyTrackerCreateInfoBD*)createInfo, (XrBodyTrackerBD*)bodyTracker);
}

JNIEXPORT jint JNICALL
Java_org_vivecraft_client_1vr_provider_openxr_BDBodyTracking_invokeDestroyBodyTrackerBD
  (JNIEnv *env, jclass clazz, jlong funcPtr, jlong bodyTracker)
{
    if (funcPtr == 0) {
        return -1; // XR_ERROR_FUNCTION_UNSUPPORTED
    }
    
    typedef XrResult (XRAPI_PTR *PFN_xrDestroyBodyTrackerBD)(
        XrBodyTrackerBD bodyTracker);
    
    PFN_xrDestroyBodyTrackerBD func = (PFN_xrDestroyBodyTrackerBD)funcPtr;
    return func((XrBodyTrackerBD)bodyTracker);
}

JNIEXPORT jint JNICALL
Java_org_vivecraft_client_1vr_provider_openxr_BDBodyTracking_invokeLocateBodyJointsBD
  (JNIEnv *env, jclass clazz, jlong funcPtr, jlong bodyTracker, jlong locateInfo, jlong locations)
{
    if (funcPtr == 0) {
        return -1; // XR_ERROR_FUNCTION_UNSUPPORTED
    }
    
    typedef XrResult (XRAPI_PTR *PFN_xrLocateBodyJointsBD)(
        XrBodyTrackerBD bodyTracker,
        const XrBodyJointsLocateInfoBD* locateInfo,
        XrBodyJointLocationsBD* locations);
    
    PFN_xrLocateBodyJointsBD func = (PFN_xrLocateBodyJointsBD)funcPtr;
    return func((XrBodyTrackerBD)bodyTracker, (const XrBodyJointsLocateInfoBD*)locateInfo, (XrBodyJointLocationsBD*)locations);
}
