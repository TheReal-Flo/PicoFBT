package dev.justfeli.picofbt.mixin;

import dev.justfeli.picofbt.PicoFBTMod;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.vivecraft.client.gui.screens.FBTCalibrationScreen;
import org.vivecraft.client_vr.ClientDataHolderVR;
import org.vivecraft.client_vr.settings.AutoCalibration;
import org.vivecraft.client_vr.provider.MCVR;

@Mixin(FBTCalibrationScreen.class)
public class FBTCalibrationScreenMixin {

    @Unique
    private long fbtStableTrackingStartTime = 0;

    @Inject(method = "tick", at = @At("TAIL"))
    private void onTick(CallbackInfo ci) {
        ClientDataHolderVR dataHolder = ClientDataHolderVR.getInstance();

        if (!dataHolder.vr.hasFBT()) {
            this.fbtStableTrackingStartTime = 0;
            return;
        }

        // Check if core trackers are tracking - use accessor to get tracking array
        MCVRAccessor vrAccessor = (MCVRAccessor) dataHolder.vr;
        boolean[] tracking = vrAccessor.getControllerTracking();
        boolean allTracking = tracking[MCVR.WAIST_TRACKER] &&
                tracking[MCVR.LEFT_FOOT_TRACKER] &&
                tracking[MCVR.RIGHT_FOOT_TRACKER];

        // Also check extended trackers if present
        if (dataHolder.vr.hasExtendedFBT()) {
            allTracking &= tracking[MCVR.LEFT_ELBOW_TRACKER] &&
                    tracking[MCVR.RIGHT_ELBOW_TRACKER] &&
                    tracking[MCVR.LEFT_KNEE_TRACKER] &&
                    tracking[MCVR.RIGHT_KNEE_TRACKER];
        }

        if (allTracking) {
            if (this.fbtStableTrackingStartTime == 0) {
                this.fbtStableTrackingStartTime = System.currentTimeMillis();
                PicoFBTMod.LOGGER.info("Vivecraft: FBT Auto-Calibration: All trackers tracking. Starting timer...");
            } else if (System.currentTimeMillis() - this.fbtStableTrackingStartTime > 3000) {
                PicoFBTMod.LOGGER.info("Vivecraft: FBT Auto-Calibration: ✅ CALIBRATION SUCCESSFUL!");

                // Trigger Calibration
                float yaw = dataHolder.vrPlayer.vrdata_room_post.hmd.getYawRad();
                AutoCalibration.calibrateManual();
                dataHolder.vr.calibrateFBT(yaw + (float) Math.PI);
                dataHolder.vrSettings.saveOptions();

                // Send chat message using reflection
                try {
                    // Get minecraft field from Screen (parent class)
                    java.lang.reflect.Field minecraftField = this.getClass().getSuperclass()
                            .getDeclaredField("minecraft");
                    minecraftField.setAccessible(true);
                    Object minecraft = minecraftField.get(this);

                    if (minecraft != null) {
                        // Get player field
                        java.lang.reflect.Field playerField = minecraft.getClass().getField("player");
                        Object player = playerField.get(minecraft);

                        if (player != null) {
                            // Create message Component
                            Class<?> componentClass = Class.forName("net.minecraft.network.chat.Component");
                            java.lang.reflect.Method literalMethod = componentClass.getMethod("literal", String.class);
                            Object message = literalMethod.invoke(null, "✅ FBT Auto-Calibration Successful!");

                            // Send message
                            java.lang.reflect.Method displayMethod = player.getClass().getMethod("displayClientMessage",
                                    componentClass, boolean.class);
                            displayMethod.invoke(player, message, false);
                        }
                    }
                } catch (Exception e) {
                    PicoFBTMod.LOGGER.warn("Failed to send chat message: " + e.getMessage());
                }

                this.fbtStableTrackingStartTime = 0; // Reset
            }
        } else {
            if (this.fbtStableTrackingStartTime != 0) {
                PicoFBTMod.LOGGER.info("Vivecraft: FBT Auto-Calibration: Tracking lost. Resetting timer.");
            }
            this.fbtStableTrackingStartTime = 0;
        }
    }
}
