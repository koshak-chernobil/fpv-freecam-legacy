package com.mashk273.fpvfreecam.mixin;

import com.mashk273.fpvfreecam.render.DroneFlashlightManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.lighting.BlockLightEngine;
import net.minecraft.world.level.lighting.LightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LightEngine.class)
public class BlockLightEngineMixin {
    @Inject(
        method = "getLightValue(Lnet/minecraft/core/BlockPos;)I",
        at = @At("RETURN"),
        cancellable = true,
        remap = false
    )
    private void fpvfreecam$applyDroneFlashlight(BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if ((Object) this instanceof BlockLightEngine) {
            int dyn = DroneFlashlightManager.getDynamicLight(pos);
            if (dyn > cir.getReturnValueI()) {
                cir.setReturnValue(dyn);
            }
        }
    }
}
