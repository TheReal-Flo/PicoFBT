package org.vivecraft.client_vr.provider.openxr;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.PointerBuffer;
import org.lwjgl.openxr.*;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.vivecraft.client.utils.FileUtils;
import org.vivecraft.client_vr.settings.VRSettings;

import java.io.File;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

import static org.lwjgl.system.MemoryStack.stackPush;
import static org.lwjgl.system.MemoryUtil.*;

/**
 * Wrapper for XR_BD_body_tracking OpenXR extension
 * Based on documentation:
 * https://pico.crx.moe/docs/pico-openxr/body-tracking-bd
 * 
 * Note: This implementation uses manual structure layout since LWJGL may not
 * have
 * bindings for this extension yet. Structures are created using MemoryStack.
 */
public class BDBodyTracking {
    public static final String XR_BD_BODY_TRACKING_EXTENSION_NAME = "XR_BD_body_tracking";

    // Structure types
    public static final int XR_TYPE_BODY_TRACKER_CREATE_INFO_BD = 1000385001;
    public static final int XR_TYPE_BODY_JOINTS_LOCATE_INFO_BD = 1000385002;
    public static final int XR_TYPE_BODY_JOINT_LOCATIONS_BD = 1000385003;
    public static final int XR_TYPE_SYSTEM_BODY_TRACKING_PROPERTIES_BD = 1000385004;

    // Joint set enums
    public static final int XR_BODY_JOINT_SET_DEFAULT_BD = 0;
    public static final int XR_BODY_JOINT_SET_BODY_WITHOUT_ARM_BD = 1; // 16 joints
    public static final int XR_BODY_JOINT_SET_FULL_BODY_JOINTS_BD = 2; // 24 joints

    // Joint indices (from XrBodyJointBD enum) - mapping to Vivecraft tracker
    // indices
    public static final int XR_BODY_JOINT_PELVIS_BD = 0; // -> WAIST_TRACKER
    public static final int XR_BODY_JOINT_LEFT_FOOT_BD = 10; // -> LEFT_FOOT_TRACKER
    public static final int XR_BODY_JOINT_RIGHT_FOOT_BD = 11; // -> RIGHT_FOOT_TRACKER
    public static final int XR_BODY_JOINT_LEFT_ELBOW_BD = 18; // -> LEFT_ELBOW_TRACKER
    public static final int XR_BODY_JOINT_RIGHT_ELBOW_BD = 19; // -> RIGHT_ELBOW_TRACKER
    public static final int XR_BODY_JOINT_LEFT_KNEE_BD = 4; // -> LEFT_KNEE_TRACKER
    public static final int XR_BODY_JOINT_RIGHT_KNEE_BD = 5; // -> RIGHT_KNEE_TRACKER
    public static final int XR_BODY_JOINT_COUNT_BD = 24;

    // Space location flags
    public static final long XR_SPACE_LOCATION_ORIENTATION_VALID_BIT = 0x00000001;
    public static final long XR_SPACE_LOCATION_POSITION_VALID_BIT = 0x00000002;
    public static final long XR_SPACE_LOCATION_ORIENTATION_TRACKED_BIT = 0x00000004;
    public static final long XR_SPACE_LOCATION_POSITION_TRACKED_BIT = 0x00000008;

    private XrInstance instance;
    private XrSession session;
    private XrSpace baseSpace;
    private long bodyTrackerHandle = 0;
    private boolean initialized = false;
    private boolean supported = false;

    // Function pointers (stored as longs, will be called via JNI)
    private static long xrCreateBodyTrackerBDFunc = 0;
    private static long xrDestroyBodyTrackerBDFunc = 0;
    private static long xrLocateBodyJointsBDFunc = 0;

    // Structure sizes (approximate, may need adjustment)
    private static final int SIZEOF_XR_BODY_TRACKER_CREATE_INFO_BD = 24; // type(8) + next(8) + jointSet(4) + padding(4)
    private static final int SIZEOF_XR_BODY_JOINTS_LOCATE_INFO_BD = 32; // type(8) + next(8) + baseSpace(8) + time(8)
    private static final int SIZEOF_XR_BODY_JOINT_LOCATION_BD = 40; // flags(8) + pose(28) + radius(4) -> 40 bytes
    private static final int SIZEOF_XR_BODY_JOINT_LOCATIONS_BD = 32; // type(8) + next(8) + allTracked(4) + count(4) +
                                                                     // locations(8)
    private static final int SIZEOF_XR_SYSTEM_BODY_TRACKING_PROPERTIES_BD = 24; // type(8) + next(8) + supported(4) +
                                                                                // padding(4)
    private static final int SIZEOF_XR_START_BODY_TRACKING_CALIB_APP_INFO_BD = 16; // type(8) + next(8)

    public BDBodyTracking(XrInstance instance, XrSession session, XrSpace baseSpace) {
        this.instance = instance;
        this.session = session;
        this.baseSpace = baseSpace;
    }

    /**
     * Check if body tracking is supported by the system
     */
    public boolean checkSupport() {
        if (!initialized) {
            try (MemoryStack stack = stackPush()) {
                // Get system ID first
                XrSystemGetInfo systemGetInfo = XrSystemGetInfo.calloc(stack);
                systemGetInfo.type(XR10.XR_TYPE_SYSTEM_GET_INFO);
                systemGetInfo.formFactor(XR10.XR_FORM_FACTOR_HEAD_MOUNTED_DISPLAY);

                LongBuffer systemIdBuffer = stack.callocLong(1);
                int error = XR10.xrGetSystem(instance, systemGetInfo, systemIdBuffer);
                if (error < 0) {
                    supported = false;
                    initialized = true;
                    return false;
                }

                long systemId = systemIdBuffer.get(0);

                // Allocate system properties with body tracking chain
                ByteBuffer propertiesBuffer = stack.malloc(SIZEOF_XR_SYSTEM_BODY_TRACKING_PROPERTIES_BD);
                propertiesBuffer.putLong(0, XR_TYPE_SYSTEM_BODY_TRACKING_PROPERTIES_BD);
                propertiesBuffer.putLong(8, NULL); // next
                propertiesBuffer.putInt(16, 0); // supportsBodyTracking (will be set by runtime)

                XrSystemProperties systemProperties = XrSystemProperties.calloc(stack);
                systemProperties.type(XR10.XR_TYPE_SYSTEM_PROPERTIES);
                systemProperties.next(memAddress(propertiesBuffer));

                error = XR10.xrGetSystemProperties(instance, systemId, systemProperties);
                if (error >= 0) {
                    // Check if supportsBodyTracking is true (non-zero)
                    int supports = propertiesBuffer.getInt(16);
                    supported = (supports != 0);
                    if (supported) {
                        VRSettings.LOGGER.info("Vivecraft: XR_BD_body_tracking extension is supported");
                    } else {
                        VRSettings.LOGGER.debug("Vivecraft: XR_BD_body_tracking extension not supported by system");
                    }
                } else {
                    supported = false;
                    VRSettings.LOGGER.debug("Vivecraft: Could not query body tracking properties: {}", error);
                }
            } catch (Exception e) {
                VRSettings.LOGGER.warn("Vivecraft: Error checking body tracking support", e);
                supported = false;
            }
            initialized = true;
        }
        return supported;
    }

    /**
     * Create the body tracker
     */
    public boolean createBodyTracker(int jointSet) {
        if (!supported) {
            return false;
        }

        if (bodyTrackerHandle != 0) {
            return true; // Already created
        }

        try (MemoryStack stack = stackPush()) {
            // Create XrBodyTrackerCreateInfoBD structure
            ByteBuffer createInfoBuffer = stack.malloc(SIZEOF_XR_BODY_TRACKER_CREATE_INFO_BD);
            createInfoBuffer.putLong(0, XR_TYPE_BODY_TRACKER_CREATE_INFO_BD);
            createInfoBuffer.putLong(8, NULL); // next
            createInfoBuffer.putInt(16, jointSet); // jointSet

            // Load functions if not already loaded
            loadFunctions(instance);

            if (xrCreateBodyTrackerBDFunc == 0) {
                VRSettings.LOGGER.warn("Vivecraft: xrCreateBodyTrackerBD function not available");
                return false;
            }

            LongBuffer bodyTrackerBuffer = stack.callocLong(1);
            int error = invokeCreateBodyTrackerBD(xrCreateBodyTrackerBDFunc, session.address(),
                    memAddress(createInfoBuffer), memAddress(bodyTrackerBuffer));
            if (error >= 0) {
                bodyTrackerHandle = bodyTrackerBuffer.get(0);
                VRSettings.LOGGER.info("Vivecraft: Created body tracker with joint set {}", jointSet);
                return true;
            } else {
                VRSettings.LOGGER.warn("Vivecraft: Failed to create body tracker: {}", error);
                return false;
            }
        } catch (Exception e) {
            VRSettings.LOGGER.error("Vivecraft: Exception creating body tracker", e);
            return false;
        }
    }

    /**
     * Destroy the body tracker
     */
    public void destroy() {
        if (bodyTrackerHandle != 0 && xrDestroyBodyTrackerBDFunc != 0) {
            invokeDestroyBodyTrackerBD(xrDestroyBodyTrackerBDFunc, bodyTrackerHandle);
            bodyTrackerHandle = 0;
        }
    }

    /**
     * Query body joint locations and update tracker poses
     * 
     * @param time            The time to query at
     * @param trackerPoses    Array to fill with tracker poses (indices: WAIST,
     *                        LEFT_FOOT, RIGHT_FOOT, LEFT_ELBOW, RIGHT_ELBOW,
     *                        LEFT_KNEE, RIGHT_KNEE)
     * @param trackerTracking Array to fill with tracking state
     * @return true if successful
     */
    public boolean locateBodyJoints(long time, Matrix4f[] trackerPoses, boolean[] trackerTracking) {
        if (bodyTrackerHandle == 0 || !supported) {
            return false;
        }

        try (MemoryStack stack = stackPush()) {
            // Allocate joint locations buffer
            ByteBuffer jointLocationsBuffer = stack.malloc(SIZEOF_XR_BODY_JOINT_LOCATION_BD * XR_BODY_JOINT_COUNT_BD);

            // Create XrBodyJointLocationsBD structure
            ByteBuffer locationsStructBuffer = stack.malloc(SIZEOF_XR_BODY_JOINT_LOCATIONS_BD);
            locationsStructBuffer.putLong(0, XR_TYPE_BODY_JOINT_LOCATIONS_BD);
            locationsStructBuffer.putLong(8, NULL); // next
            locationsStructBuffer.putInt(16, 0); // allJointPosesTracked (will be set by runtime)
            locationsStructBuffer.putInt(20, XR_BODY_JOINT_COUNT_BD); // jointLocationCount
            locationsStructBuffer.putLong(24, memAddress(jointLocationsBuffer)); // jointLocations

            // Create XrBodyJointsLocateInfoBD
            ByteBuffer locateInfoBuffer = stack.malloc(SIZEOF_XR_BODY_JOINTS_LOCATE_INFO_BD);
            locateInfoBuffer.putLong(0, XR_TYPE_BODY_JOINTS_LOCATE_INFO_BD);
            locateInfoBuffer.putLong(8, NULL); // next
            locateInfoBuffer.putLong(16, baseSpace.address()); // baseSpace
            locateInfoBuffer.putLong(24, time); // time (at offset 24, but may need adjustment)

            if (xrLocateBodyJointsBDFunc == 0) {
                loadFunctions(instance);
            }

            if (xrLocateBodyJointsBDFunc == 0) {
                return false;
            }

            int error = invokeLocateBodyJointsBD(xrLocateBodyJointsBDFunc, bodyTrackerHandle,
                    memAddress(locateInfoBuffer), memAddress(locationsStructBuffer));
            if (error >= 0) {
                boolean allTracked = locationsStructBuffer.getInt(16) != 0;

                // Map joints to tracker indices
                updateTrackerFromJoint(jointLocationsBuffer, XR_BODY_JOINT_PELVIS_BD, trackerPoses[0], trackerTracking,
                        0);
                updateTrackerFromJoint(jointLocationsBuffer, XR_BODY_JOINT_LEFT_FOOT_BD, trackerPoses[1],
                        trackerTracking, 1);
                updateTrackerFromJoint(jointLocationsBuffer, XR_BODY_JOINT_RIGHT_FOOT_BD, trackerPoses[2],
                        trackerTracking, 2);
                updateTrackerFromJoint(jointLocationsBuffer, XR_BODY_JOINT_LEFT_ELBOW_BD, trackerPoses[3],
                        trackerTracking, 3);
                updateTrackerFromJoint(jointLocationsBuffer, XR_BODY_JOINT_RIGHT_ELBOW_BD, trackerPoses[4],
                        trackerTracking, 4);
                updateTrackerFromJoint(jointLocationsBuffer, XR_BODY_JOINT_LEFT_KNEE_BD, trackerPoses[5],
                        trackerTracking, 5);
                updateTrackerFromJoint(jointLocationsBuffer, XR_BODY_JOINT_RIGHT_KNEE_BD, trackerPoses[6],
                        trackerTracking, 6);

                // Debug: log tracker states
                int trackedCount = 0;
                for (int i = 0; i < trackerTracking.length; i++) {
                    if (trackerTracking[i])
                        trackedCount++;
                }
                VRSettings.LOGGER.debug("Vivecraft: locateBodyJoints succeeded. All tracked: {}, Tracked joints: {}/7",
                        allTracked, trackedCount);

                // Log waist tracker position if tracked
                if (trackerTracking[0] && trackerPoses[0] != null) {
                    Vector3f pos = trackerPoses[0].getTranslation(new Vector3f());
                    VRSettings.LOGGER.debug("Vivecraft: Waist tracker position: ({}, {}, {})", pos.x, pos.y, pos.z);
                }

                return allTracked;
            } else {
                VRSettings.LOGGER.warn("Vivecraft: Failed to locate body joints: {}", error);
                return false;
            }
        } catch (Exception e) {
            VRSettings.LOGGER.warn("Vivecraft: Exception locating body joints", e);
            return false;
        }
    }

    /**
     * Extract pose from joint location buffer and convert to Matrix4f
     */
    private void updateTrackerFromJoint(ByteBuffer jointLocationsBuffer, int jointIndex, Matrix4f out,
            boolean[] tracking, int trackerIndex) {
        int offset = jointIndex * SIZEOF_XR_BODY_JOINT_LOCATION_BD;
        long locationFlags = jointLocationsBuffer.getLong(offset);

        boolean isValid = (locationFlags
                & (XR_SPACE_LOCATION_ORIENTATION_VALID_BIT | XR_SPACE_LOCATION_POSITION_VALID_BIT)) != 0;
        tracking[trackerIndex] = isValid;

        if (isValid) {
            // Extract pose (offset 8 for flags, then pose at offset 8)
            int poseOffset = offset + 8;

            // Read quaternion (x, y, z, w at offsets 0, 4, 8, 12)
            float qx = jointLocationsBuffer.getFloat(poseOffset);
            float qy = jointLocationsBuffer.getFloat(poseOffset + 4);
            float qz = jointLocationsBuffer.getFloat(poseOffset + 8);
            float qw = jointLocationsBuffer.getFloat(poseOffset + 12);

            // Read position (x, y, z at offsets 16, 20, 24)
            float px = jointLocationsBuffer.getFloat(poseOffset + 16);
            float py = jointLocationsBuffer.getFloat(poseOffset + 20);
            float pz = jointLocationsBuffer.getFloat(poseOffset + 24);

            // Convert to matrix
            Quaternionf quat = new Quaternionf(qx, qy, qz, qw);
            out.rotation(quat);
            out.setTranslation(px, py, pz);
        } else {
            out.identity();
        }
    }

    /**
     * Load function pointers from OpenXR runtime
     */
    public static void loadFunctions(XrInstance instance) {
        if (xrCreateBodyTrackerBDFunc != 0) {
            return; // Already loaded
        }

        try (MemoryStack stack = stackPush()) {
            // Load function pointers using xrGetInstanceProcAddr
            // LWJGL requires a PointerBuffer to receive the function pointer
            PointerBuffer funcPtrBuffer = stack.callocPointer(1);

            int error = XR10.xrGetInstanceProcAddr(instance, "xrCreateBodyTrackerBD", funcPtrBuffer);
            if (error >= 0 && funcPtrBuffer.get(0) != 0) {
                xrCreateBodyTrackerBDFunc = funcPtrBuffer.get(0);
            }

            funcPtrBuffer.rewind();
            error = XR10.xrGetInstanceProcAddr(instance, "xrDestroyBodyTrackerBD", funcPtrBuffer);
            if (error >= 0 && funcPtrBuffer.get(0) != 0) {
                xrDestroyBodyTrackerBDFunc = funcPtrBuffer.get(0);
            }

            funcPtrBuffer.rewind();
            error = XR10.xrGetInstanceProcAddr(instance, "xrLocateBodyJointsBD", funcPtrBuffer);
            if (error >= 0 && funcPtrBuffer.get(0) != 0) {
                xrLocateBodyJointsBDFunc = funcPtrBuffer.get(0);
            }

            if (xrCreateBodyTrackerBDFunc != 0 && xrDestroyBodyTrackerBDFunc != 0 && xrLocateBodyJointsBDFunc != 0) {
                VRSettings.LOGGER.info("Vivecraft: Loaded XR_BD_body_tracking function pointers");
            } else {
                VRSettings.LOGGER.warn("Vivecraft: Could not load XR_BD_body_tracking function pointers");
            }
        }

    }

    /**
     * Call function pointers directly using JNI
     * 
     * These are minimal JNI functions that just call the function pointer.
     * Since LWJGL's OpenXR library is already loaded, we can use a tiny JNI stub
     * that gets compiled into LWJGL's existing shared library or a small companion
     * library.
     * 
     * The implementation is just a few lines of C that cast and call the function
     * pointer.
     * This is much simpler than a full native library - just 3 small functions.
     */
    private static native int invokeCreateBodyTrackerBD(long funcPtr, long session, long createInfo, long bodyTracker);

    private static native int invokeDestroyBodyTrackerBD(long funcPtr, long bodyTracker);

    private static native int invokeLocateBodyJointsBD(long funcPtr, long bodyTracker, long locateInfo, long locations);

    static {
        // Load the native library from the mod jar
        // Similar to how KATVR and Infinadeck libraries are loaded
        boolean libraryLoaded = false;
        try {
            String libName = "lwjgl_bd_body_tracking";

            // Try to load from system library path first (for development/testing)
            try {
                System.loadLibrary(libName);
                VRSettings.LOGGER.info("Vivecraft: Loaded BDBodyTracking library from system path");
                libraryLoaded = true;
            } catch (UnsatisfiedLinkError e) {
                // Not in system path, try extracting from jar
            }

            // Extract and load from mod jar (for QuestCraft/Android)
            if (!libraryLoaded) {
                try {
                    // Detect platform
                    String osName = System.getProperty("os.name", "").toLowerCase();
                    String osArch = System.getProperty("os.arch", "").toLowerCase();

                    String nativePath = null;

                    if (osName.contains("android") || osName.contains("linux")) {
                        // Android (QuestCraft) - use arm64-v8a
                        if (osArch.contains("aarch64") || osArch.contains("arm64")) {
                            nativePath = "natives/android/arm64-v8a";
                        }
                    }

                    if (nativePath != null) {
                        // Extract library from jar to temp file (avoids Android namespace restrictions)
                        String libFileName = "lib" + libName + ".so";
                        String sourcePath = nativePath + "/" + libFileName;

                        // Use getResourceAsStream to read from JAR
                        InputStream in = BDBodyTracking.class.getResourceAsStream("/" + sourcePath);
                        if (in != null) {
                            try {
                                // Create temp file in app's private temp directory (works on Android)
                                File tempFile = File.createTempFile("lib" + libName, ".so");
                                // Don't delete on exit - library needs to stay loaded

                                // Copy from JAR to temp file
                                Files.copy(in, tempFile.toPath(), StandardCopyOption.REPLACE_EXISTING);

                                // Load from temp file
                                System.load(tempFile.getAbsolutePath());
                                VRSettings.LOGGER.info("Vivecraft: Loaded BDBodyTracking library from temp file: {}",
                                        tempFile.getAbsolutePath());
                                libraryLoaded = true;
                            } catch (Exception e) {
                                VRSettings.LOGGER.warn("Vivecraft: Failed to extract/load BDBodyTracking library: {}",
                                        e.getMessage());
                            } finally {
                                in.close();
                            }
                        } else {
                            VRSettings.LOGGER.debug("Vivecraft: Library not found in JAR at: {}", sourcePath);
                        }
                    }
                } catch (Exception e) {
                    VRSettings.LOGGER.debug("Vivecraft: Could not load BDBodyTracking from jar", e);
                }
            }

            // If we get here, library wasn't found
            if (!libraryLoaded) {
                VRSettings.LOGGER.warn("Vivecraft: BDBodyTracking library not found. Body tracking will be disabled.");
                VRSettings.LOGGER
                        .warn("Vivecraft: The library should be included in the mod jar at natives/android/arm64-v8a/");
            }

        } catch (Exception e) {
            VRSettings.LOGGER.warn("Vivecraft: Error loading BDBodyTracking library", e);
        }
    }
}
