package com.mashk273.fpvfreecam;

import com.mashk273.fpvfreecam.config.FpvConfig;
import com.mashk273.fpvfreecam.hud.FpvHudOverlay;
import com.mashk273.fpvfreecam.multiplayer.DroneNetworkSync;
import com.mashk273.fpvfreecam.physics.DroneFlightPhysics;
import com.mashk273.fpvfreecam.sound.DroneSoundInstance;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.xolt.freecam.Freecam;
import net.xolt.freecam.util.FreeCamera;

public class FpvFreecamClient implements ClientModInitializer {
    public static final Identifier DRONE_MOTOR_ID = Identifier.fromNamespaceAndPath("fpvfreecam", "drone_motor");
    public static final Identifier DRONE_ARM_ID = Identifier.fromNamespaceAndPath("fpvfreecam", "drone_arm");
    public static final Identifier DRONE_DISARM_ID = Identifier.fromNamespaceAndPath("fpvfreecam", "drone_disarm");
    public static final SoundEvent DRONE_MOTOR_EVENT = SoundEvent.createVariableRangeEvent(DRONE_MOTOR_ID);
    public static final SoundEvent DRONE_ARM_EVENT = SoundEvent.createVariableRangeEvent(DRONE_ARM_ID);
    public static final SoundEvent DRONE_DISARM_EVENT = SoundEvent.createVariableRangeEvent(DRONE_DISARM_ID);

    public static final KeyMapping.Category FPV_CATEGORY = KeyMapping.Category.register(
        Identifier.fromNamespaceAndPath("fpvfreecam", "main")
    );
    public static KeyMapping flashlightKey;
    public static KeyMapping cameraViewKey;
    public static KeyMapping laserKey;
    public static int droneCameraMode = 0;
    public static boolean isSignalLockedOut = false;
    private static double lockedX, lockedY, lockedZ;
    private static float lockedYaw, lockedPitch;
    private DroneSoundInstance activeSound = null;
    private boolean wasFreecamEnabled = false;
    private boolean hasFlewAway = false;
    private boolean wasFlashlightKeyDown = false;
    private boolean wasCamKeyDown = false;
    private boolean wasLaserKeyDown = false;

    public static KeyMapping getOrCreateFlashlightKey() {
        if (flashlightKey == null) {
            flashlightKey = new KeyMapping("key.fpvfreecam.flashlight", (FpvConfig.INSTANCE.flashlightKeyCode < 0 ? InputConstants.UNKNOWN.getValue() : FpvConfig.INSTANCE.flashlightKeyCode) < 0 ? InputConstants.UNKNOWN.getValue() : (FpvConfig.INSTANCE.flashlightKeyCode < 0 ? InputConstants.UNKNOWN.getValue() : FpvConfig.INSTANCE.flashlightKeyCode), FPV_CATEGORY);
        }
        return flashlightKey;
    }

    public static KeyMapping getOrCreateCameraViewKey() {
        if (cameraViewKey == null) {
            cameraViewKey = new KeyMapping("key.fpvfreecam.camera_view", (FpvConfig.INSTANCE.cameraViewKeyCode < 0 ? InputConstants.UNKNOWN.getValue() : FpvConfig.INSTANCE.cameraViewKeyCode) < 0 ? InputConstants.UNKNOWN.getValue() : (FpvConfig.INSTANCE.cameraViewKeyCode < 0 ? InputConstants.UNKNOWN.getValue() : FpvConfig.INSTANCE.cameraViewKeyCode), FPV_CATEGORY);
        }
        return cameraViewKey;
    }

    public static KeyMapping getOrCreateLaserKey() {
        if (laserKey == null) {
            laserKey = new KeyMapping("key.fpvfreecam.laser", FpvConfig.INSTANCE.laserKeyCode < 0 ? InputConstants.UNKNOWN.getValue() : FpvConfig.INSTANCE.laserKeyCode, FPV_CATEGORY);
        }
        return laserKey;
    }

    public static void syncAndSaveKeys() {
        int fk = getOrCreateFlashlightKey().saveString().equals("key.keyboard.unknown") ? -1 : InputConstants.getKey(getOrCreateFlashlightKey().saveString()).getValue();
        int ck = getOrCreateCameraViewKey().saveString().equals("key.keyboard.unknown") ? -1 : InputConstants.getKey(getOrCreateCameraViewKey().saveString()).getValue();
        int lkCheck = getOrCreateLaserKey().saveString().equals("key.keyboard.unknown") ? -1 : InputConstants.getKey(getOrCreateLaserKey().saveString()).getValue();
        if (fk != FpvConfig.INSTANCE.flashlightKeyCode || ck != FpvConfig.INSTANCE.cameraViewKeyCode || lkCheck != FpvConfig.INSTANCE.laserKeyCode) {
            FpvConfig.INSTANCE.flashlightKeyCode = fk;
            FpvConfig.INSTANCE.cameraViewKeyCode = ck;
            int lk = getOrCreateLaserKey().saveString().equals("key.keyboard.unknown") ? -1 : InputConstants.getKey(getOrCreateLaserKey().saveString()).getValue();
            FpvConfig.INSTANCE.laserKeyCode = lk;
            FpvConfig.save();
        }
    }

    public static boolean isFreecamActive() {
        return FpvConfig.INSTANCE.enabled && Freecam.isEnabled();
    }

    public static float getSignalDegradation() {
        if (!isFreecamActive()) return 0.0f;
        if (isSignalLockedOut) return 1.0f;
        if (FpvConfig.INSTANCE.infiniteSignalRange) return 0.15f;

        Minecraft mc = Minecraft.getInstance();
        FreeCamera cam = Freecam.getFreeCamera();
        if (mc.player == null || cam == null) return 0.0f;

        double dx = mc.player.getX() - cam.getX();
        double dz = mc.player.getZ() - cam.getZ();
        double horizDist = Math.sqrt(dx * dx + dz * dz);
        double absVertDist = Math.abs(cam.getY() - mc.player.getY());

        double worstRatio = Math.max(
            horizDist / Math.max(1.0, FpvConfig.INSTANCE.maxSignalDistance),
            absVertDist / Math.max(1.0, FpvConfig.INSTANCE.maxHeightDistance)
        );
        return Mth.clamp((float) worstRatio, 0.0f, 1.0f);
    }

    @Override
    public void onInitializeClient() {
        FpvConfig.load();
        Registry.register(BuiltInRegistries.SOUND_EVENT, DRONE_MOTOR_ID, DRONE_MOTOR_EVENT);
        Registry.register(BuiltInRegistries.SOUND_EVENT, DRONE_ARM_ID, DRONE_ARM_EVENT);
        Registry.register(BuiltInRegistries.SOUND_EVENT, DRONE_DISARM_ID, DRONE_DISARM_EVENT);

        getOrCreateFlashlightKey();
        getOrCreateCameraViewKey();
        getOrCreateLaserKey();
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("fpvfreecam", "fpv_hud"), FpvHudOverlay::render);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            com.mashk273.fpvfreecam.render.DroneFlashlightManager.tick(client, isFreecamActive());
            KeyMapping fk = getOrCreateFlashlightKey();
        getOrCreateCameraViewKey();
        getOrCreateLaserKey();
            boolean clicked = false;
            while (fk.consumeClick()) clicked = true;
            boolean down = fk.isDown();
            if (down && !wasFlashlightKeyDown) clicked = true;
            wasFlashlightKeyDown = down;
            syncAndSaveKeys();
            if (clicked && isFreecamActive()) {
                DroneNetworkSync.flashlightEnabled = !DroneNetworkSync.flashlightEnabled;
                client.getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 1.35f, 0.5f));
            }
            KeyMapping ck = getOrCreateCameraViewKey();
        getOrCreateLaserKey();
            boolean camClicked = false;
            while (ck.consumeClick()) camClicked = true;
            boolean camDown = ck.isDown();
            if (camDown && !wasCamKeyDown) camClicked = true;
            wasCamKeyDown = camDown;
            KeyMapping lk = getOrCreateLaserKey();
            boolean laserClicked = false;
            while (lk.consumeClick()) laserClicked = true;
            boolean laserDown = lk.isDown();
            if (laserDown && !wasLaserKeyDown) laserClicked = true;
            wasLaserKeyDown = laserDown;
            if (laserClicked && isFreecamActive()) {
                DroneNetworkSync.laserEnabled = !DroneNetworkSync.laserEnabled;
                client.getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 1.5f, 0.45f));
            }
            if (camClicked && isFreecamActive()) {
                droneCameraMode = (droneCameraMode + 1) % 3;
                client.options.setCameraType(droneCameraMode == 0 ? CameraType.FIRST_PERSON : (droneCameraMode == 1 ? CameraType.THIRD_PERSON_BACK : CameraType.THIRD_PERSON_FRONT));
                client.getSoundManager().play(SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 1.15f, 0.45f));
            }
            boolean isNowEnabled = isFreecamActive();
            if (isNowEnabled && !wasFreecamEnabled) {
                hasFlewAway = false;
                isSignalLockedOut = false;
                if (FpvConfig.INSTANCE.enableSounds) {
                    client.getSoundManager().play(SimpleSoundInstance.forUI(DRONE_ARM_EVENT, 1.0f, FpvConfig.INSTANCE.soundVolume));
                }
            }
            if (!isNowEnabled && wasFreecamEnabled) {
                hasFlewAway = false;
                isSignalLockedOut = false;
                DroneNetworkSync.flashlightEnabled = false;
                DroneNetworkSync.laserEnabled = false;
                if (droneCameraMode != 0) { droneCameraMode = 0; client.options.setCameraType(CameraType.FIRST_PERSON); }
                if (FpvConfig.INSTANCE.enableSounds) {
                    client.getSoundManager().play(SimpleSoundInstance.forUI(DRONE_DISARM_EVENT, 1.0f, FpvConfig.INSTANCE.soundVolume));
                }
            }
            wasFreecamEnabled = isNowEnabled;

            if (isNowEnabled && client.player != null && !client.isPaused()) {
                FreeCamera cam = Freecam.getFreeCamera();
                if (cam != null) {
                    if (FpvConfig.INSTANCE.infiniteSignalRange) {
                        isSignalLockedOut = false;
                    } else {
                        double dx = client.player.getX() - cam.getX();
                        double dz = client.player.getZ() - cam.getZ();
                        double horizDist = Math.sqrt(dx * dx + dz * dz);
                        double absVertDist = Math.abs(cam.getY() - client.player.getY());
                        if (!isSignalLockedOut && (horizDist >= FpvConfig.INSTANCE.maxSignalDistance || absVertDist >= FpvConfig.INSTANCE.maxHeightDistance)) {
                            isSignalLockedOut = true;
                            lockedX = cam.getX();
                            lockedY = cam.getY();
                            lockedZ = cam.getZ();
                            lockedYaw = cam.getYRot();
                            lockedPitch = cam.getXRot();
                        }
                    }
                    if (isSignalLockedOut) {
                        cam.setDeltaMovement(Vec3.ZERO);
                        cam.setPos(lockedX, lockedY, lockedZ);
                        cam.setYRot(lockedYaw);
                        cam.setXRot(lockedPitch);
                        activeSound = null;
                        return;
                    }
                    DroneFlightPhysics.tick(false);
                    if (FpvConfig.INSTANCE.autoReturnOnLand) {
                        double distToBody = client.player.distanceTo(cam);
                        if (distToBody > 4.0) {
                            hasFlewAway = true;
                        } else if (hasFlewAway && distToBody < 1.5) {
                            hasFlewAway = false;
                            Freecam.toggle();
                            return;
                        }
                    }
                }
            }
            DroneNetworkSync.cleanupStale();
            if (isNowEnabled && !isSignalLockedOut && FpvConfig.INSTANCE.enableSounds) {
                if (activeSound == null || activeSound.isStopped()) {
                    activeSound = new DroneSoundInstance(DRONE_MOTOR_EVENT);
                    client.getSoundManager().play(activeSound);
                }
            } else {
                activeSound = null;
            }
        });
    }
}
