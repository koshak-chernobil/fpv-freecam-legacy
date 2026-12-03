package com.mashk273.fpvfreecam.mixin;

import com.mashk273.fpvfreecam.config.FpvConfig;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.xolt.freecam.Freecam;
import net.xolt.freecam.util.FreeCamera;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private RenderTarget mainRenderTarget;
    @Shadow @Final private CrossFrameResourcePool resourcePool;

    @Unique private static final Identifier BLUR_1 = Identifier.fromNamespaceAndPath("fpvfreecam", "blur_1");
    @Unique private static final Identifier BLUR_2 = Identifier.fromNamespaceAndPath("fpvfreecam", "blur_2");
    @Unique private static final Identifier BLUR_3 = Identifier.fromNamespaceAndPath("fpvfreecam", "blur_3");
    @Unique private static final Identifier BLUR_4 = Identifier.fromNamespaceAndPath("fpvfreecam", "blur_4");

    @Unique private float currentRoll = 0.0f;
    @Unique private float lastYaw = 0.0f;
    @Unique private float smoothYawDiff = 0.0f;

    @Unique private float prevBlurYaw = 0.0f;
    @Unique private float prevBlurPitch = 0.0f;
    @Unique private float smoothMotionBlur = 0.0f;

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void applyFpvMotionBlurAfterWorld(CallbackInfo ci) {
        if (!FpvConfig.INSTANCE.enabled || !Freecam.isEnabled() || !FpvConfig.INSTANCE.enableMotionBlur || FpvConfig.INSTANCE.motionBlurStrength <= 0.01f) {
            smoothMotionBlur = 0.0f;
            return;
        }

        FreeCamera cam = Freecam.getFreeCamera();
        if (cam == null) return;

        float yawRate = Math.abs(Mth.wrapDegrees(cam.getYRot() - prevBlurYaw));
        float pitchRate = Math.abs(cam.getXRot() - prevBlurPitch);
        prevBlurYaw = cam.getYRot();
        prevBlurPitch = cam.getXRot();

        // Учитываем и повороты мыши, и обычное/быстрое движение дрона (+30% к силе)
        float moveSpeed = (float) (cam.getDeltaMovement().length() * 20.0);
        float turnMotion = (yawRate + pitchRate) * 0.72f;
        float moveMotion = (moveSpeed > 2.0f) ? (moveSpeed - 2.0f) * 0.14f : 0.0f;

        float targetBlur = (turnMotion + moveMotion) * FpvConfig.INSTANCE.motionBlurStrength * 1.3f;
        smoothMotionBlur = Mth.lerp(0.38f, smoothMotionBlur, targetBlur);

        Identifier selectedBlur = null;
        if (smoothMotionBlur > 2.3f) {
            selectedBlur = BLUR_4;
        } else if (smoothMotionBlur > 1.4f) {
            selectedBlur = BLUR_3;
        } else if (smoothMotionBlur > 0.7f) {
            selectedBlur = BLUR_2;
        } else if (smoothMotionBlur > 0.22f) {
            selectedBlur = BLUR_1;
        }

        if (selectedBlur != null) {
            try {
                PostChain chain = this.minecraft.getShaderManager().getPostChain(selectedBlur, LevelTargetBundle.MAIN_TARGETS);
                if (chain != null) {
                    chain.process(this.mainRenderTarget, this.resourcePool);
                }
            } catch (Exception ignored) {}
        }
    }

    @Inject(method = "bobView", at = @At("RETURN"))
    private void applyFpvCameraRoll(CameraRenderState cameraState, PoseStack poseStack, CallbackInfo ci) {
        if (!FpvConfig.INSTANCE.enabled || !Freecam.isEnabled()) {
            currentRoll = Mth.lerp(0.1f, currentRoll, 0.0f);
            smoothYawDiff = 0.0f;
            return;
        }

        FreeCamera cam = Freecam.getFreeCamera();
        if (cam == null) return;

        Vec3 vel = cam.getDeltaMovement();
        float yawRad = (float) Math.toRadians(cam.getYRot());
        double strafeSpeed = vel.x * Math.cos(yawRad) + vel.z * Math.sin(yawRad);

        float rawYawDiff = Mth.wrapDegrees(cam.getYRot() - lastYaw);
        lastYaw = cam.getYRot();
        smoothYawDiff = Mth.lerp(0.12f, smoothYawDiff, rawYawDiff);

        double diveFactor = 1.0;
        if (vel.y < -0.05) {
            diveFactor += Math.min(Math.abs(vel.y) * 1.1, 0.9);
        }

        double rawRoll = (-strafeSpeed * 24.0 * diveFactor) + (smoothYawDiff * 0.95 * diveFactor);
        float targetRoll = (float) Mth.clamp(rawRoll, -FpvConfig.INSTANCE.maxRollAngle, FpvConfig.INSTANCE.maxRollAngle);

        currentRoll = Mth.lerp(0.075f, currentRoll, targetRoll);
        poseStack.mulPose(new Matrix4f().rotate(Axis.ZP.rotationDegrees(currentRoll)));
    }
}
