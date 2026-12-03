package com.mashk273.fpvfreecam.config;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.network.chat.Component;

public class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> {
            ConfigBuilder builder = ConfigBuilder.create()
                .setParentScreen(parent)
                .setTitle(Component.translatable("config.fpvfreecam.title"));

            ConfigCategory general = builder.getOrCreateCategory(Component.translatable("config.fpvfreecam.category.general"));
            ConfigEntryBuilder eb = builder.entryBuilder();

            general.addEntry(eb.startBooleanToggle(Component.translatable("config.fpvfreecam.enabled"), FpvConfig.INSTANCE.enabled)
                .setDefaultValue(true)
                .setSaveConsumer(v -> FpvConfig.INSTANCE.enabled = v)
                .build());

            general.addEntry(eb.startBooleanToggle(Component.translatable("config.fpvfreecam.auto_return"), FpvConfig.INSTANCE.autoReturnOnLand)
                .setDefaultValue(true)
                .setSaveConsumer(v -> FpvConfig.INSTANCE.autoReturnOnLand = v)
                .build());

            general.addEntry(eb.startBooleanToggle(Component.translatable("config.fpvfreecam.vignette"), FpvConfig.INSTANCE.enableVignette)
                .setDefaultValue(true)
                .setSaveConsumer(v -> FpvConfig.INSTANCE.enableVignette = v)
                .build());

            general.addEntry(eb.startBooleanToggle(Component.translatable("config.fpvfreecam.motion_blur"), FpvConfig.INSTANCE.enableMotionBlur)
                .setDefaultValue(true)
                .setSaveConsumer(v -> FpvConfig.INSTANCE.enableMotionBlur = v)
                .build());

            general.addEntry(eb.startIntSlider(Component.translatable("config.fpvfreecam.motion_blur_strength"), (int)(FpvConfig.INSTANCE.motionBlurStrength * 100), 0, 100)
                .setDefaultValue(55)
                .setSaveConsumer(v -> FpvConfig.INSTANCE.motionBlurStrength = v / 100f)
                .build());

            general.addEntry(eb.startBooleanToggle(Component.translatable("config.fpvfreecam.sounds"), FpvConfig.INSTANCE.enableSounds)
                .setDefaultValue(true)
                .setSaveConsumer(v -> FpvConfig.INSTANCE.enableSounds = v)
                .build());

            general.addEntry(eb.startIntSlider(Component.translatable("config.fpvfreecam.volume"), (int)(FpvConfig.INSTANCE.soundVolume * 100), 0, 100)
                .setDefaultValue(80)
                .setSaveConsumer(v -> FpvConfig.INSTANCE.soundVolume = v / 100f)
                .build());

            general.addEntry(eb.startBooleanToggle(Component.translatable("config.fpvfreecam.radio_filter"), FpvConfig.INSTANCE.enableRadioAudioFilter)
                .setDefaultValue(true)
                .setSaveConsumer(v -> FpvConfig.INSTANCE.enableRadioAudioFilter = v)
                .build());

            general.addEntry(eb.startBooleanToggle(Component.translatable("config.fpvfreecam.infinite_range"), FpvConfig.INSTANCE.infiniteSignalRange)
                .setDefaultValue(false)
                .setSaveConsumer(v -> FpvConfig.INSTANCE.infiniteSignalRange = v)
                .build());

            general.addEntry(eb.startBooleanToggle(Component.translatable("config.fpvfreecam.noise"), FpvConfig.INSTANCE.enableStaticNoise)
                .setDefaultValue(true)
                .setSaveConsumer(v -> FpvConfig.INSTANCE.enableStaticNoise = v)
                .build());

            general.addEntry(eb.startIntSlider(Component.translatable("config.fpvfreecam.max_dist"), FpvConfig.INSTANCE.maxSignalDistance, 50, 400)
                .setDefaultValue(150)
                .setSaveConsumer(v -> FpvConfig.INSTANCE.maxSignalDistance = v)
                .build());

            general.addEntry(eb.startIntSlider(Component.translatable("config.fpvfreecam.max_height"), FpvConfig.INSTANCE.maxHeightDistance, 50, 500)
                .setDefaultValue(250)
                .setSaveConsumer(v -> FpvConfig.INSTANCE.maxHeightDistance = v)
                .build());

            general.addEntry(eb.startIntSlider(Component.translatable("config.fpvfreecam.max_roll"), (int)FpvConfig.INSTANCE.maxRollAngle, 0, 45)
                .setDefaultValue(22)
                .setSaveConsumer(v -> FpvConfig.INSTANCE.maxRollAngle = v)
                .build());

            builder.setSavingRunnable(FpvConfig::save);
            return builder.build();
        };
    }
}
