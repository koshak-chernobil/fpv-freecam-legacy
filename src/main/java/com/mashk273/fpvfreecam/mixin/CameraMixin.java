package com.mashk273.fpvfreecam.mixin;

import com.mashk273.fpvfreecam.FpvFreecamClient;
import com.mashk273.fpvfreecam.config.FpvConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private Entity entity;
    @Shadow private float yRot;
    @Shadow private float xRot;
    @Shadow protected abstract void setRotation(float yRot, float xRot);
    @Shadow protected abstract void move(float zoom, float dy, float dx);
    @Shadow protected abstract float getMaxZoom(float maxZoom);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void fpvfreecam$thirdPersonDrone(float partialTick, CallbackInfo ci) {
        if (!FpvConfig.INSTANCE.enabled) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && this.entity != null && this.entity != mc.player) {
            if (FpvFreecamClient.droneCameraMode == 1) {
                this.move(0.0f, 0.25f, 0.0f);
                this.move(-this.getMaxZoom(2.6f), 0.0f, 0.0f);
            } else if (FpvFreecamClient.droneCameraMode == 2) {
                this.setRotation(this.yRot + 180.0f, -this.xRot);
                this.move(0.0f, 0.20f, 0.0f);
                this.move(-this.getMaxZoom(2.5f), 0.0f, 0.0f);
            }
        }
    }
}
