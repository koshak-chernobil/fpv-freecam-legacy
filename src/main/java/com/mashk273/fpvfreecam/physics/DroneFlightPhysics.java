package com.mashk273.fpvfreecam.physics;

import com.mashk273.fpvfreecam.config.FpvConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

public class DroneFlightPhysics {
    private static Vec3 momentum = Vec3.ZERO;
    private static Vec3 prevMomentum = Vec3.ZERO;
    private static Vec3 lastCamPos = null;
    private static Entity lastCamEntity = null;
    private static float currentRoll = 0f;
    private static float pitchKick = 0f;
    private static float currentThrottle = 0.25f;
    private static float lastYaw = 0f;
    private static boolean initialized = false;

    public static void reset(Entity cam) {
        momentum = Vec3.ZERO;
        prevMomentum = Vec3.ZERO;
        lastCamPos = cam.position();
        lastCamEntity = cam;
        currentRoll = 0f;
        pitchKick = 0f;
        currentThrottle = 0.25f;
        lastYaw = cam.getYRot();
        initialized = true;
    }

    public static void tick(boolean signalLost) {
        FpvConfig cfg = FpvConfig.INSTANCE;
        if (!cfg.realisticDronePhysics) { initialized = false; lastCamEntity = null; return; }

        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        Entity cam = mc.getCameraEntity();
        if (player == null || cam == null || cam == player) {
            initialized = false;
            lastCamEntity = null;
            return;
        }
        // Если камера только что создана или сменилась — обнуляем инерцию, чтобы не было отбрасывания
        if (!initialized || lastCamPos == null || lastCamEntity != cam) {
            reset(cam);
            return;
        }

        Vec3 currentPos = cam.position();
        Vec3 freecamStep = currentPos.subtract(lastCamPos);
        // Защита от стартового телепорта камеры от (0,0,0) к игроку
        if (freecamStep.lengthSqr() > 9.0) {
            reset(cam);
            return;
        }

        Options opt = mc.options;
        float forwardInput = 0f, strafeInput = 0f, verticalInput = 0f;
        if (!signalLost && opt != null) {
            if (opt.keyUp.isDown()) forwardInput += 1f;
            if (opt.keyDown.isDown()) forwardInput -= 1f;
            if (opt.keyLeft.isDown()) strafeInput += 1f;
            if (opt.keyRight.isDown()) strafeInput -= 1f;
            if (opt.keyJump.isDown()) verticalInput += 1f;
            if (opt.keyShift.isDown()) verticalInput -= 1f;
        }

        float yaw = cam.getYRot();
        float pitch = cam.getXRot();
        float yawDelta = Mth.wrapDegrees(yaw - lastYaw);
        lastYaw = yaw;

        float resp = cfg.droneResponsiveness;
        float inertia = Mth.clamp(cfg.droneInertia, 0.0f, 1.0f);

        Vec3 lookDir = Vec3.directionFromRotation(pitch, yaw);
        double thrustScale = 0.042 * Math.max(0.2, resp);

        Vec3 extraForce = Vec3.ZERO;
        if (!signalLost) {
            extraForce = extraForce.add(lookDir.scale(forwardInput * thrustScale * 0.60));
            extraForce = extraForce.add(0, verticalInput * thrustScale * 1.25, 0);
        } else {
            extraForce = new Vec3(0, -0.055, 0);
        }

        double speed = momentum.length();
        if (!signalLost && Math.abs(yawDelta) > 0.5f && speed > 0.15) {
            float turnRad = yawDelta * Mth.DEG_TO_RAD * 0.45f;
            double cos = Math.cos(turnRad);
            double sin = Math.sin(turnRad);
            momentum = new Vec3(
                momentum.x * cos - momentum.z * sin,
                momentum.y,
                momentum.x * sin + momentum.z * cos
            );
        }

        prevMomentum = momentum;
        double retention = 0.74 + 0.20 * inertia;
        momentum = momentum.scale(retention).add(freecamStep.scale(0.28 * inertia)).add(extraForce);

        if (!signalLost && verticalInput == 0f && cfg.descentBlocks > 0.01f) {
            float sec = Math.max(0.1f, cfg.descentSeconds);
            double blocksPerSecond = cfg.descentBlocks / sec;
            double sinkPerTick = blocksPerSecond / 20.0;
            momentum = momentum.add(0, -sinkPerTick * (1.0 - retention), 0);
        }

        if (momentum.length() > 1.5) {
            momentum = momentum.normalize().scale(1.5);
        }

        double decel = prevMomentum.length() - momentum.length();
        if (decel > 0.08 && prevMomentum.length() > 0.45) {
            pitchKick = Mth.clamp(pitchKick + (float) (decel * 18.0), -12.0f, 12.0f);
            momentum = momentum.add(0, decel * 0.22, 0);
        }
        pitchKick = Mth.lerp(0.22f, pitchKick, 0f);

        cam.move(MoverType.SELF, momentum);
        lastCamPos = cam.position();

        float bankBonus = (float) (Math.min(1.5, speed * 1.4) * yawDelta * 1.35f);
        float targetRoll = (-strafeInput * 15.0f) + Mth.clamp(yawDelta * 1.2f + bankBonus, -34.0f, 34.0f);
        currentRoll = Mth.lerp(0.18f, currentRoll, targetRoll);

        float inputLoad = Math.min(1.0f, (Math.abs(forwardInput) + Math.abs(strafeInput) + Math.max(0, verticalInput)) * 0.7f);
        float speedLoad = (float) Math.min(1.0, freecamStep.add(momentum).length() / 1.5);
        float targetThrottle = signalLost ? 0.0f : Mth.clamp(0.22f + inputLoad * 0.55f + speedLoad * 0.35f, 0.15f, 1.0f);
        currentThrottle = Mth.lerp(0.22f, currentThrottle, targetThrottle);
    }

    public static float getRoll() { return currentRoll; }
    public static float getPitchKick() { return pitchKick; }
    public static float getThrottle() { return currentThrottle; }
}
