package com.mashk273.fpvfreecam;

import com.mashk273.fpvfreecam.config.FpvConfig;
import com.mashk273.fpvfreecam.hud.FpvHudOverlay;
import com.mashk273.fpvfreecam.sound.DroneSoundInstance;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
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
public static boolean isSignalLockedOut = false;
private static double lockedX, lockedY, lockedZ;
private static float lockedYaw, lockedPitch;
private DroneSoundInstance activeSound = null;
private boolean wasFreecamEnabled = false;
private boolean hasFlewAway = false;
@Override
public void onInitializeClient() {
FpvConfig.load();
Registry.register(BuiltInRegistries.SOUND_EVENT, DRONE_MOTOR_ID, DRONE_MOTOR_EVENT);
Registry.register(BuiltInRegistries.SOUND_EVENT, DRONE_ARM_ID, DRONE_ARM_EVENT);
Registry.register(BuiltInRegistries.SOUND_EVENT, DRONE_DISARM_ID, DRONE_DISARM_EVENT);
HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("fpvfreecam", "fpv_hud"), FpvHudOverlay::render);
ClientTickEvents.END_CLIENT_TICK.register(client -> {
boolean isNowEnabled = FpvConfig.INSTANCE.enabled && Freecam.isEnabled();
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
if (FpvConfig.INSTANCE.enableSounds) {
client.getSoundManager().play(SimpleSoundInstance.forUI(DRONE_DISARM_EVENT, 1.0f, FpvConfig.INSTANCE.soundVolume));
}
}
wasFreecamEnabled = isNowEnabled;
if (isNowEnabled && client.player != null) {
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
