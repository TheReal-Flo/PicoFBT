package dev.justfeli.picofbt.mixin;

import dev.justfeli.picofbt.PicoFBTMod;
import org.lwjgl.openxr.XrInstanceCreateInfo;
import org.vivecraft.client_vr.provider.MCVR;
import org.vivecraft.client_vr.provider.openxr.BDBodyTracking;
import org.vivecraft.client_vr.provider.openxr.MCOpenXR;
import org.vivecraft.client_vr.provider.DeviceSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.lwjgl.PointerBuffer;
import org.lwjgl.openxr.XR10;
import org.lwjgl.openxr.XrExtensionProperties;
import org.lwjgl.openxr.XrInstance;
import org.lwjgl.openxr.XrSession;
import org.lwjgl.openxr.XrSpace;
import org.lwjgl.system.MemoryStack;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import org.joml.Matrix4f;

@Mixin(MCOpenXR.class)
public abstract class MCOpenXRMixin {

    // Shadows from MCOpenXR (public)
    @Shadow
    public XrInstance instance;
    @Shadow
    public XrSession session;
    @Shadow
    public XrSpace xrAppSpace;
    @Shadow
    public long time;

    @Unique
    private BDBodyTracking bodyTracking;
    @Unique
    private final Matrix4f[] bodyTrackerPoses = new Matrix4f[7];
    @Unique
    private final boolean[] bodyTrackerTracking = new boolean[7];

    // 2. Add XR_BD_body_tracking to enabled extensions
    @ModifyArg(method = "initializeOpenXRInstance", at = @At(value = "INVOKE", target = "Lorg/lwjgl/openxr/XR10;xrCreateInstance(Lorg/lwjgl/openxr/XrInstanceCreateInfo;Lorg/lwjgl/PointerBuffer;)I"), index = 0)
    private XrInstanceCreateInfo addBDBodyTrackingExtension(XrInstanceCreateInfo createInfo) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            // Check if extension is available
            IntBuffer numExtensions = stack.callocInt(1);
            XR10.xrEnumerateInstanceExtensionProperties((ByteBuffer) null, numExtensions, null);
            XrExtensionProperties.Buffer properties = new XrExtensionProperties.Buffer(
                    org.lwjgl.system.MemoryUtil.memAlloc(numExtensions.get(0) * XrExtensionProperties.SIZEOF));
            XR10.xrEnumerateInstanceExtensionProperties((ByteBuffer) null, numExtensions, properties);

            boolean supported = false;
            while (properties.hasRemaining()) {
                if (properties.get().extensionNameString().equals(BDBodyTracking.XR_BD_BODY_TRACKING_EXTENSION_NAME)) {
                    supported = true;
                    break;
                }
            }
            org.lwjgl.system.MemoryUtil.memFree(properties);

            if (supported) {
                PicoFBTMod.LOGGER.info("Vivecraft: Enabling " + BDBodyTracking.XR_BD_BODY_TRACKING_EXTENSION_NAME);
                PointerBuffer oldExtensions = createInfo.enabledExtensionNames();
                int oldSize = oldExtensions != null ? oldExtensions.remaining() : 0;
                PointerBuffer newExtensions = org.lwjgl.system.MemoryUtil.memAllocPointer(oldSize + 1);
                if (oldExtensions != null) {
                    newExtensions.put(oldExtensions);
                }
                newExtensions.put(org.lwjgl.system.MemoryUtil
                        .memAddress(stack.UTF8(BDBodyTracking.XR_BD_BODY_TRACKING_EXTENSION_NAME)));
                newExtensions.flip();
                createInfo.enabledExtensionNames(newExtensions);
            }
        }
        return createInfo;
    }

    // 3. Initialize BDBodyTracking in initializeOpenXRSpace
    @Inject(method = "initializeOpenXRSpace", at = @At("TAIL"))
    private void initBodyTracking(CallbackInfo ci) {
        // Initialize body tracking
        try {
            this.bodyTracking = new BDBodyTracking(this.instance, this.session, this.xrAppSpace);

            // Init pose matrices
            for (int i = 0; i < 7; i++) {
                this.bodyTrackerPoses[i] = new Matrix4f();
            }

            if (this.bodyTracking.checkSupport()) {
                if (this.bodyTracking.createBodyTracker(BDBodyTracking.XR_BODY_JOINT_SET_FULL_BODY_JOINTS_BD)) {
                    PicoFBTMod.LOGGER.info("Vivecraft: Pico body tracking initialized successfully");

                    // Register device sources so Vivecraft knows these trackers are active
                    // Use reflection to access DeviceSource.Source.OPENXR enum value
                    try {
                        MCVRAccessor accessor = (MCVRAccessor) this;
                        Class<?> sourceClass = Class.forName("org.vivecraft.client_vr.provider.DeviceSource$Source");
                        Object openvrSource = Enum.valueOf((Class<Enum>) sourceClass, "OPENVR");

                        // Use reflection to call set(Source, int) method
                        java.lang.reflect.Method setMethod = DeviceSource.class.getMethod("set", sourceClass,
                                int.class);
                        setMethod.invoke(accessor.getDeviceSource()[MCVR.WAIST_TRACKER], openvrSource, 0);
                        setMethod.invoke(accessor.getDeviceSource()[MCVR.LEFT_FOOT_TRACKER], openvrSource, 1);
                        setMethod.invoke(accessor.getDeviceSource()[MCVR.RIGHT_FOOT_TRACKER], openvrSource, 2);
                        setMethod.invoke(accessor.getDeviceSource()[MCVR.LEFT_ELBOW_TRACKER], openvrSource, 3);
                        setMethod.invoke(accessor.getDeviceSource()[MCVR.RIGHT_ELBOW_TRACKER], openvrSource, 4);
                        setMethod.invoke(accessor.getDeviceSource()[MCVR.LEFT_KNEE_TRACKER], openvrSource, 5);
                        setMethod.invoke(accessor.getDeviceSource()[MCVR.RIGHT_KNEE_TRACKER], openvrSource, 6);

                        PicoFBTMod.LOGGER.info("Vivecraft: Registered all 7 body trackers");
                    } catch (Exception e) {
                        PicoFBTMod.LOGGER.error("Vivecraft: Failed to register body tracker device sources", e);
                    }
                } else {
                    PicoFBTMod.LOGGER.warn("Vivecraft: Failed to create Pico body tracker");
                    this.bodyTracking = null;
                }
            } else {
                PicoFBTMod.LOGGER.info("Vivecraft: Pico body tracking not supported on this system");
                this.bodyTracking = null;
            }
        } catch (Exception e) {
            PicoFBTMod.LOGGER.error("Vivecraft: Error initializing Pico body tracking", e);
            this.bodyTracking = null;
        }
    }

    // 4. Update loop injection for tracking data
    @Inject(method = "updatePose", at = @At(value = "INVOKE", target = "Lorg/vivecraft/client_vr/provider/openxr/MCOpenXR;updateAim()V"))
    private void updateBodyTracking(CallbackInfo ci) {
        if (this.bodyTracking != null) {
            if (this.bodyTracking.locateBodyJoints(this.time, this.bodyTrackerPoses, this.bodyTrackerTracking)) {
                // Map to Vivecraft trackers
                updateTracker(MCVR.WAIST_TRACKER, 0);
                updateTracker(MCVR.LEFT_FOOT_TRACKER, 1);
                updateTracker(MCVR.RIGHT_FOOT_TRACKER, 2);
                updateTracker(MCVR.LEFT_ELBOW_TRACKER, 3);
                updateTracker(MCVR.RIGHT_ELBOW_TRACKER, 4);
                updateTracker(MCVR.LEFT_KNEE_TRACKER, 5);
                updateTracker(MCVR.RIGHT_KNEE_TRACKER, 6);
            }
        }
    }

    @Unique
    private void updateTracker(int trackerIndex, int internalIndex) {
        MCVRAccessor accessor = (MCVRAccessor) this;
        if (this.bodyTrackerTracking[internalIndex]) {
            // Set controller pose (this is the field that holds the tracker transform)
            accessor.getControllerPose()[trackerIndex].set(this.bodyTrackerPoses[internalIndex]);
            // Extract position for aim source
            this.bodyTrackerPoses[internalIndex].getTranslation(accessor.getAimSource()[trackerIndex]);
            accessor.getControllerTracking()[trackerIndex] = true;
            // Ensure device source is valid so it shows up in FBT menu
            if (!accessor.getDeviceSource()[trackerIndex].isValid()) {
                try {
                    Class<?> sourceClass = Class.forName("org.vivecraft.client_vr.provider.DeviceSource$Source");
                    Object openvrSource = Enum.valueOf((Class<Enum>) sourceClass, "OPENVR");
                    java.lang.reflect.Method setMethod = DeviceSource.class.getMethod("set", sourceClass, int.class);
                    setMethod.invoke(accessor.getDeviceSource()[trackerIndex], openvrSource, internalIndex);
                } catch (Exception e) {
                    PicoFBTMod.LOGGER.error("Failed to set device source", e);
                }
            }
        } else {
            accessor.getControllerTracking()[trackerIndex] = false;
        }
    }

    // Helper method to check if extended FBT (elbows and knees) is available
    @Unique
    private boolean hasExtendedFBT() {
        // For Pico body tracking, we always have all 7 trackers
        return this.bodyTracking != null;
    }

    // 5. Cleanup in destroy
    @Inject(method = "destroy", at = @At("HEAD"))
    private void destroyBodyTracking(CallbackInfo ci) {
        if (this.bodyTracking != null) {
            this.bodyTracking.destroy();
            this.bodyTracking = null;
            MCVRAccessor accessor = (MCVRAccessor) this;
            accessor.getDeviceSource()[MCVR.WAIST_TRACKER].reset();
            accessor.getDeviceSource()[MCVR.LEFT_FOOT_TRACKER].reset();
            accessor.getDeviceSource()[MCVR.RIGHT_FOOT_TRACKER].reset();
            accessor.getDeviceSource()[MCVR.LEFT_ELBOW_TRACKER].reset();
            accessor.getDeviceSource()[MCVR.RIGHT_ELBOW_TRACKER].reset();
            accessor.getDeviceSource()[MCVR.LEFT_KNEE_TRACKER].reset();
            accessor.getDeviceSource()[MCVR.RIGHT_KNEE_TRACKER].reset();
        }
    }
}
