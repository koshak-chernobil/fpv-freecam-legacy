package com.mashk273.fpvfreecam.mixin;

import com.mashk273.fpvfreecam.FpvFreecamClient;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import org.apache.commons.lang3.ArrayUtils;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Options.class)
public class OptionsMixin {
    @Mutable @Shadow @Final public KeyMapping[] keyMappings;

    @Inject(method = "load", at = @At("HEAD"))
    private void fpvfreecam$addKeyMappings(CallbackInfo ci) {
        KeyMapping fk = FpvFreecamClient.getOrCreateFlashlightKey();
        KeyMapping ck = FpvFreecamClient.getOrCreateCameraViewKey();
        KeyMapping lk = FpvFreecamClient.getOrCreateLaserKey();
        if (!ArrayUtils.contains(this.keyMappings, fk)) {
            this.keyMappings = ArrayUtils.add(this.keyMappings, fk);
        }
        if (!ArrayUtils.contains(this.keyMappings, ck)) this.keyMappings = ArrayUtils.add(this.keyMappings, ck);
        if (!ArrayUtils.contains(this.keyMappings, lk)) this.keyMappings = ArrayUtils.add(this.keyMappings, lk);
    }
}
