package com.mashk273.fpvfreecam.mixin;

import com.mashk273.fpvfreecam.config.FpvConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.util.Mth;
import net.xolt.freecam.Freecam;
import net.xolt.freecam.util.FreeCamera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundEngine.class)
public class SoundEngineMixin {
    @Inject(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"), cancellable = true)
    private void applyRadioInterferenceFilter(SoundInstance sound, CallbackInfoReturnable<Float> cir) {
        if (!FpvConfig.INSTANCE.enabled || !FpvConfig.INSTANCE.enableRadioAudioFilter || !Freecam.isEnabled() || FpvConfig.INSTANCE.infiniteSignalRange) return;
        if (sound.getIdentifier().getNamespace().equals("fpvfreecam")) return;

        Minecraft mc = Minecraft.getInstance();
        FreeCamera cam = Freecam.getFreeCamera();
        if (mc.player == null || cam == null) return;

        double dx = mc.player.getX() - cam.getX();
        double dz = mc.player.getZ() - cam.getZ();
        double horizDist = Math.sqrt(dx * dx + dz * dz);
        double absVertDist = Math.abs(cam.getY() - mc.player.getY());

        double worstRatio = Math.max(horizDist / FpvConfig.INSTANCE.maxSignalDistance, absVertDist / FpvConfig.INSTANCE.maxHeightDistance);
        if (worstRatio > 0.35) {
            float signalQuality = (float) Mth.clamp(1.0 - ((worstRatio - 0.35) / 0.65), 0.05, 1.0);
            float staticJitter = 0.75f + (float) (Math.random() * 0.25f);
            cir.setReturnValue(cir.getReturnValue() * signalQuality * staticJitter);
        }
    }
}
