package com.mashk273.fpvfreecam.mixin;

import com.mashk273.fpvfreecam.config.FpvConfig;
import com.mashk273.fpvfreecam.hud.FpvHudOverlay;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.xolt.freecam.Freecam;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public class GuiMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void replaceVanillaHudWithFpv(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (FpvConfig.INSTANCE.enabled && Freecam.isEnabled()) {
            // Рисуем только наш FPV-интерфейс и отменяем хотбар, прицел, чат и прочий ванильный HUD
            FpvHudOverlay.render(graphics, deltaTracker);
            ci.cancel();
        }
    }
}
