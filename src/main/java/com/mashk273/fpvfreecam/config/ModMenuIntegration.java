package com.mashk273.fpvfreecam.config;

import com.mashk273.fpvfreecam.gui.DroneCustomizationScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.isxander.yacl3.api.ButtonOption;
import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.FloatSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerSliderControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> {
            FpvConfig cfg = FpvConfig.INSTANCE;

            ConfigCategory general = ConfigCategory.createBuilder()
                .name(Component.translatable("config.fpvfreecam.category.general"))
                .option(Option.<Boolean>createBuilder()
                    .name(Component.translatable("config.fpvfreecam.enabled"))
                    .binding(true, () -> cfg.enabled, v -> cfg.enabled = v)
                    .controller(TickBoxControllerBuilder::create)
                    .build())
                .option(Option.<Boolean>createBuilder()
                    .name(Component.translatable("config.fpvfreecam.auto_return"))
                    .binding(true, () -> cfg.autoReturnOnLand, v -> cfg.autoReturnOnLand = v)
                    .controller(TickBoxControllerBuilder::create)
                    .build())
                .option(Option.<Boolean>createBuilder()
                    .name(Component.translatable("config.fpvfreecam.infinite_range"))
                    .binding(false, () -> cfg.infiniteSignalRange, v -> cfg.infiniteSignalRange = v)
                    .controller(TickBoxControllerBuilder::create)
                    .build())
                .option(Option.<Integer>createBuilder()
                    .name(Component.translatable("config.fpvfreecam.max_dist"))
                    .binding(150, () -> cfg.maxSignalDistance, v -> cfg.maxSignalDistance = v)
                    .controller(opt -> IntegerSliderControllerBuilder.create(opt).range(50, 400).step(5))
                    .build())
                .option(Option.<Integer>createBuilder()
                    .name(Component.translatable("config.fpvfreecam.max_height"))
                    .binding(250, () -> cfg.maxHeightDistance, v -> cfg.maxHeightDistance = v)
                    .controller(opt -> IntegerSliderControllerBuilder.create(opt).range(50, 500).step(5))
                    .build())
                .build();

            ConfigCategory visual = ConfigCategory.createBuilder()
                .name(Component.translatable("config.fpvfreecam.category.visual"))
                .option(Option.<Boolean>createBuilder()
                    .name(Component.translatable("config.fpvfreecam.vignette"))
                    .binding(true, () -> cfg.enableVignette, v -> cfg.enableVignette = v)
                    .controller(TickBoxControllerBuilder::create)
                    .build())
                .option(Option.<Boolean>createBuilder()
                    .name(Component.translatable("config.fpvfreecam.noise"))
                    .binding(true, () -> cfg.enableStaticNoise, v -> cfg.enableStaticNoise = v)
                    .controller(TickBoxControllerBuilder::create)
                    .build())
                .option(Option.<Boolean>createBuilder()
                    .name(Component.translatable("config.fpvfreecam.motion_blur"))
                    .binding(true, () -> cfg.enableMotionBlur, v -> cfg.enableMotionBlur = v)
                    .controller(TickBoxControllerBuilder::create)
                    .build())
                .option(Option.<Integer>createBuilder()
                    .name(Component.translatable("config.fpvfreecam.motion_blur_strength"))
                    .binding(55, () -> Math.round(cfg.motionBlurStrength * 100), v -> cfg.motionBlurStrength = v / 100f)
                    .controller(opt -> IntegerSliderControllerBuilder.create(opt).range(0, 100).step(1))
                    .build())
                .option(Option.<Integer>createBuilder()
                    .name(Component.translatable("config.fpvfreecam.max_roll"))
                    .binding(22, () -> Math.round(cfg.maxRollAngle), v -> cfg.maxRollAngle = v)
                    .controller(opt -> IntegerSliderControllerBuilder.create(opt).range(0, 45).step(1))
                    .build())
                .build();

            ConfigCategory audio = ConfigCategory.createBuilder()
                .name(Component.translatable("config.fpvfreecam.category.audio"))
                .option(Option.<Boolean>createBuilder()
                    .name(Component.translatable("config.fpvfreecam.sounds"))
                    .binding(true, () -> cfg.enableSounds, v -> cfg.enableSounds = v)
                    .controller(TickBoxControllerBuilder::create)
                    .build())
                .option(Option.<Integer>createBuilder()
                    .name(Component.translatable("config.fpvfreecam.volume"))
                    .binding(80, () -> Math.round(cfg.soundVolume * 100), v -> cfg.soundVolume = v / 100f)
                    .controller(opt -> IntegerSliderControllerBuilder.create(opt).range(0, 100).step(1))
                    .build())
                .option(Option.<Boolean>createBuilder()
                    .name(Component.translatable("config.fpvfreecam.radio_filter"))
                    .binding(true, () -> cfg.enableRadioAudioFilter, v -> cfg.enableRadioAudioFilter = v)
                    .controller(TickBoxControllerBuilder::create)
                    .build())
                .build();

            ConfigCategory drone = ConfigCategory.createBuilder()
                .name(Component.translatable("config.fpvfreecam.category.drone"))
                .option(Option.<Boolean>createBuilder()
                    .name(Component.translatable("config.fpvfreecam.realistic_physics"))
                    .binding(true, () -> cfg.realisticDronePhysics, v -> cfg.realisticDronePhysics = v)
                    .controller(TickBoxControllerBuilder::create)
                    .build())
                .option(Option.<Integer>createBuilder()
                    .name(Component.translatable("config.fpvfreecam.drone_inertia"))
                    .binding(65, () -> Math.round(cfg.droneInertia * 100), v -> cfg.droneInertia = v / 100f)
                    .controller(opt -> IntegerSliderControllerBuilder.create(opt).range(0, 100).step(1))
                    .build())
                .option(Option.<Integer>createBuilder()
                    .name(Component.translatable("config.fpvfreecam.drone_responsiveness"))
                    .binding(100, () -> Math.round(cfg.droneResponsiveness * 100), v -> cfg.droneResponsiveness = v / 100f)
                    .controller(opt -> IntegerSliderControllerBuilder.create(opt).range(20, 200).step(5))
                    .build())
                .option(Option.<Float>createBuilder()
                    .name(Component.translatable("config.fpvfreecam.descent_blocks"))
                    .binding(0.5f, () -> cfg.descentBlocks, v -> cfg.descentBlocks = Math.round(v * 10f) / 10f)
                    .controller(opt -> FloatSliderControllerBuilder.create(opt).range(0.0f, 5.0f).step(0.1f))
                    .build())
                .option(Option.<Float>createBuilder()
                    .name(Component.translatable("config.fpvfreecam.descent_seconds"))
                    .binding(2.0f, () -> cfg.descentSeconds, v -> cfg.descentSeconds = Math.round(v * 10f) / 10f)
                    .controller(opt -> FloatSliderControllerBuilder.create(opt).range(0.0f, 5.0f).step(0.1f))
                    .build())
                .option(Option.<Boolean>createBuilder()
                    .name(Component.translatable("config.fpvfreecam.show_other_drones"))
                    .binding(true, () -> cfg.showOtherDrones, v -> cfg.showOtherDrones = v)
                    .controller(TickBoxControllerBuilder::create)
                    .build())
                .option(ButtonOption.createBuilder()
                    .name(Component.translatable("config.fpvfreecam.open_customization"))
                    .text(Component.translatable("config.fpvfreecam.open_customization.open"))
                    .action(yaclScreen -> Minecraft.getInstance().setScreenAndShow(new DroneCustomizationScreen(yaclScreen)))
                    .build())
                .build();

            return YetAnotherConfigLib.createBuilder()
                .title(Component.translatable("config.fpvfreecam.title"))
                .category(general)
                .category(visual)
                .category(audio)
                .category(drone)
                .save(FpvConfig::save)
                .build()
                .generateScreen(parent);
        };
    }
}
