package com.mashk273.fpvfreecam.mixin;

import com.mashk273.fpvfreecam.FpvFreecamClient;
import com.mashk273.fpvfreecam.config.FpvConfig;
import com.mashk273.fpvfreecam.multiplayer.DroneNetworkSync;
import com.mashk273.fpvfreecam.physics.DroneFlightPhysics;
import com.mashk273.fpvfreecam.render.DroneModel3D;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public class LevelRendererMixin {
    @Inject(method = "submitEntities", at = @At("TAIL"))
    private void fpvfreecam$renderSelfDroneAndBeam(PoseStack ps, LevelRenderState rs, SubmitNodeCollector col, CallbackInfo ci) {
        if (!FpvConfig.INSTANCE.enabled) return;
        Minecraft mc = Minecraft.getInstance();
        Entity cam = mc.getCameraEntity();
        if (mc.player == null || cam == null || cam == mc.player) return;

        boolean ext = FpvFreecamClient.droneCameraMode != 0;
        boolean lOn = DroneNetworkSync.flashlightEnabled;
        boolean rOn = DroneNetworkSync.laserEnabled;
        if (!ext && !lOn && !rOn) return;

        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 dp = cam.getPosition(pt);
        float dYaw = cam.getViewYRot(pt), dPitch = cam.getViewXRot(pt);
        Vec3 cp = rs.cameraRenderState.pos;
        ps.pushPose();
        ps.translate(dp.x - cp.x, dp.y - cp.y, dp.z - cp.z);
        if (ext) {
            DroneModel3D.submitWorld3D(ps, col, FpvConfig.INSTANCE.droneVisualStyle, dYaw, dPitch, DroneFlightPhysics.getRoll(), FpvConfig.INSTANCE.droneLedColor, lOn, FpvConfig.INSTANCE.flashlightColor, rOn, FpvConfig.INSTANCE.laserColor);
            ps.pushPose();
            ps.translate(0.0, 0.78, 0.0);
            ps.mulPose(new Matrix4f().rotate(rs.cameraRenderState.orientation));
            ps.scale(0.015f, -0.015f, 0.015f);
            FormattedCharSequence seq = Component.literal(mc.player.getGameProfile().name()).getVisualOrderText();
            float hw = mc.font.width(seq) / 2.0f;
            col.submitTextBackground(ps, -hw - 2f, -2f, hw + 2f, 10f, 0x66000000, Font.DisplayMode.NORMAL, 0);
            col.submitText(ps, -hw, 0f, seq, false, Font.DisplayMode.NORMAL, 0x00F000F0, 0xFF000000 | (FpvConfig.INSTANCE.nickColor & 0xFFFFFF), 0, 0);
            ps.popPose();
        } else {
            DroneModel3D.submitBeamOnly(ps, col, dYaw, dPitch, DroneFlightPhysics.getRoll(), FpvConfig.INSTANCE.droneLedColor, lOn, FpvConfig.INSTANCE.flashlightColor, rOn, FpvConfig.INSTANCE.laserColor);
        }
        ps.popPose();
    }
}
