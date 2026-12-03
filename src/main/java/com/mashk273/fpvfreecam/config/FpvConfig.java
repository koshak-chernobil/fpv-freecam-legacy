package com.mashk273.fpvfreecam.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public class FpvConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("fpvfreecam.json");
    public static FpvConfig INSTANCE = new FpvConfig();

    public boolean enabled = true;
    public boolean enableSounds = true;
    public float soundVolume = 0.8f;
    public float maxRollAngle = 22.0f;
    public boolean enableStaticNoise = true;
    public boolean enableVignette = true;
    public boolean infiniteSignalRange = false;
    public int maxSignalDistance = 150;
    public int maxHeightDistance = 250;

    public boolean enableMotionBlur = true;
    public float motionBlurStrength = 0.55f;
    public boolean autoReturnOnLand = true;
    public boolean enableRadioAudioFilter = true;

    public static void load() {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
                INSTANCE = GSON.fromJson(reader, FpvConfig.class);
                if (INSTANCE == null) INSTANCE = new FpvConfig();
            } catch (Exception e) {
                e.printStackTrace();
            }
        } else {
            save();
        }
    }

    public static void save() {
        try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
            GSON.toJson(INSTANCE, writer);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
