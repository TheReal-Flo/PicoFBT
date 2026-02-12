package dev.justfeli.picofbt.mixin;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.vivecraft.client_vr.provider.MCVR;
import org.vivecraft.client_vr.provider.DeviceSource;

@Mixin(MCVR.class)
public interface MCVRAccessor {
    @Accessor("poseMatrices")
    Matrix4f[] getPoseMatrices();

    @Accessor("controllerPose")
    Matrix4f[] getControllerPose();

    @Accessor("controllerTracking")
    boolean[] getControllerTracking();

    @Accessor("aimSource")
    Vector3f[] getAimSource();

    @Accessor("deviceSource")
    DeviceSource[] getDeviceSource();
}
