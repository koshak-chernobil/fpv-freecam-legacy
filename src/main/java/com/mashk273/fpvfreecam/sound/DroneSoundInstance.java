package com.mashk273.fpvfreecam.sound;

import com.mashk273.fpvfreecam.config.FpvConfig;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.xolt.freecam.Freecam;
import net.xolt.freecam.util.FreeCamera;

public class DroneSoundInstance extends AbstractTickableSoundInstance {
    private float prevYaw;

    public DroneSoundInstance(SoundEvent event) {
        super(event, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
        this.looping = true;
        this.delay = 0;
        this.volume = 0.01f;
        this.relative = true;
    }

    @Override
    public void tick() {
        if (!FpvConfig.INSTANCE.enabled || !FpvConfig.INSTANCE.enableSounds || !Freecam.isEnabled()) {
            this.stop();
            return;
        }

        FreeCamera cam = Freecam.getFreeCamera();
        if (cam == null) return;

        double speed = cam.getDeltaMovement().length();
        float turnRate = Math.abs(cam.getYRot() - prevYaw);
        prevYaw = cam.getYRot();

        float targetPitch = (float) Mth.clamp(0.75 + (speed * 0.9) + (turnRate * 0.025), 0.75, 1.9);
        this.pitch = Mth.lerp(0.2f, this.pitch, targetPitch);

        float targetVol = FpvConfig.INSTANCE.soundVolume * (float) Mth.clamp(0.25 + speed * 0.6, 0.25, 1.0);
        this.volume = Mth.lerp(0.2f, this.volume, targetVol);
    }
}
