package com.mashk273.fpvfreecam.hud;

import com.mashk273.fpvfreecam.FpvFreecamClient;
import com.mashk273.fpvfreecam.config.FpvConfig;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.xolt.freecam.Freecam;
import net.xolt.freecam.util.FreeCamera;

import java.util.Random;

public class FpvHudOverlay {
    private static final Identifier NOISE_TEX = Identifier.fromNamespaceAndPath("fpvfreecam", "textures/gui/static_noise.png");
    private static final Identifier VANILLA_VIGNETTE = Identifier.withDefaultNamespace("textures/misc/vignette.png");
    private static final Random RANDOM = new Random();

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (!FpvConfig.INSTANCE.enabled || !Freecam.isEnabled()) return;

        Minecraft mc = Minecraft.getInstance();
        FreeCamera cam = Freecam.getFreeCamera();
        if (mc.player == null || cam == null) return;

        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        int mode = FpvFreecamClient.droneCameraMode;
        String camModeStr = (mode == 0) ? "CAM: 1ST (FPV)" : (mode == 1 ? "CAM: 3RD PERSON" : "CAM: 2ND PERSON");
        graphics.text(mc.font, camModeStr, 10, h - 34, mode == 0 ? 0xCCFFFFFF : 0xFF55FFAA, true);
        if (com.mashk273.fpvfreecam.multiplayer.DroneNetworkSync.flashlightEnabled) {
            graphics.text(mc.font, "LIGHT: ON", 10, h - 22, 0xFF000000 | (FpvConfig.INSTANCE.flashlightColor & 0xFFFFFF), true);
        }
        if (com.mashk273.fpvfreecam.multiplayer.DroneNetworkSync.laserEnabled) {
            graphics.text(mc.font, "LASER: ON", 76, h - 22, 0xFF000000 | (FpvConfig.INSTANCE.laserColor & 0xFFFFFF), true);
        }
        long now = System.currentTimeMillis();

        double dx = mc.player.getX() - cam.getX();
        double dz = mc.player.getZ() - cam.getZ();
        double horizDist = Math.sqrt(dx * dx + dz * dz);
        double vertDiff = cam.getY() - mc.player.getY();
        double absVertDist = Math.abs(vertDiff);

        boolean infinite = FpvConfig.INSTANCE.infiniteSignalRange;
        double maxHoriz = FpvConfig.INSTANCE.maxSignalDistance;
        double maxVert = FpvConfig.INSTANCE.maxHeightDistance;

        double horizRatio = infinite ? 0.0 : (horizDist / maxHoriz);
        double vertRatio = infinite ? 0.0 : (absVertDist / maxVert);
        double worstRatio = Math.max(horizRatio, vertRatio);

        boolean signalLost = !infinite && (FpvFreecamClient.isSignalLockedOut || horizDist >= maxHoriz || absVertDist >= maxVert);
        float rawSpeed = (float) (cam.getDeltaMovement().length() * 20.0);

        int cx = w / 2;
        int cy = h / 2;

        // 1. Виньетка и помехи
        if (!signalLost) {
            if (FpvConfig.INSTANCE.enableVignette) {
                graphics.blit(RenderPipelines.VIGNETTE, VANILLA_VIGNETTE, 0, 0, 0.0f, 0.0f, w, h, w, h, 0xFFFFFFFF);
            }
            if (!infinite && FpvConfig.INSTANCE.enableStaticNoise && worstRatio > 0.35) {
                float ratio = (float) ((worstRatio - 0.35) / 0.65);
                float alpha = Mth.clamp(ratio * 0.70f, 0.0f, 0.70f);
                int colorWithAlpha = ARGB.color((int) (alpha * 255), 255, 255, 255);
                int uOffset = RANDOM.nextInt(256);
                int vOffset = RANDOM.nextInt(256);
                graphics.blit(RenderPipelines.GUI_TEXTURED, NOISE_TEX, 0, 0, (float) uOffset, (float) vOffset, w, h, 256, 256, colorWithAlpha);
            }
        } else {
            graphics.fill(0, 0, w, h, 0xFF050505);
            int uOffset = RANDOM.nextInt(256);
            int vOffset = RANDOM.nextInt(256);
            graphics.blit(RenderPipelines.GUI_TEXTURED, NOISE_TEX, 0, 0, (float) uOffset, (float) vOffset, w, h, 256, 256, 0xD8FFFFFF);
        }

        int color = 0xE0FFFFFF;
        int horizColor = (horizRatio > 0.75 || signalLost) ? 0xFFFF3333 : color;
        int vertColor = (vertRatio > 0.75 || signalLost) ? 0xFFFF3333 : color;
        int linkColor = (worstRatio > 0.75 || signalLost) ? 0xFFFF3333 : (infinite ? 0xFF55FF88 : color);

        // 2. Компас
        int compassY = 12;
        int compassHalfW = 75;
        graphics.fill(cx - compassHalfW, compassY + 10, cx + compassHalfW, compassY + 11, 0x80FFFFFF);
        graphics.fill(cx, compassY + 8, cx + 1, compassY + 13, 0xFFFF5555);

        float camYaw = Mth.wrapDegrees(cam.getYRot());
        String[] dirs = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        for (int i = 0; i < dirs.length; i++) {
            float dirYaw = Mth.wrapDegrees(i * 45.0f);
            float diff = Mth.wrapDegrees(dirYaw - camYaw);
            if (Math.abs(diff) <= 65.0f) {
                int xPos = cx + (int) (diff * (compassHalfW / 65.0f));
                graphics.centeredText(mc.font, dirs[i], xPos, compassY, 0xCCFFFFFF);
            }
        }

        float homeYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float homeDiff = Mth.wrapDegrees(homeYaw - camYaw);
        int homeX = cx + (int) Mth.clamp(homeDiff * (compassHalfW / 65.0f), -compassHalfW, compassHalfW);
        graphics.centeredText(mc.font, "[H]", homeX, compassY + 14, 0xFF00FF88);

        // 3. OSD Телеметрия
        String signalBars;
        if (infinite) {
            signalBars = "||||| [INF]";
        } else if (signalLost) {
            signalBars = "LOST";
        } else if (worstRatio < 0.3) {
            signalBars = "|||||";
        } else if (worstRatio < 0.6) {
            signalBars = "||||.";
        } else if (worstRatio < 0.85) {
            signalBars = "||...";
        } else {
            signalBars = "!LOW!";
        }

        String distText = infinite ? String.format("DIST: %.1fm / INF", horizDist) : String.format("DIST: %.1fm / %dm", horizDist, (int)maxHoriz);
        String hgtText = infinite ? String.format("HGT: %+.1fm / INF", vertDiff) : String.format("HGT: %+.1fm / %dm", vertDiff, (int)maxVert);

        graphics.text(mc.font, "FPV LINK: " + signalBars, 14, 14, linkColor, true);
        graphics.text(mc.font, distText, 14, 26, horizColor, true);
        graphics.text(mc.font, hgtText, 14, 38, vertColor, true);

        graphics.text(mc.font, String.format("ALT: %.1fm", cam.getY()), w - 95, 14, color, true);
        graphics.text(mc.font, String.format("SPD: %.1f m/s", signalLost ? 0.0 : rawSpeed), w - 95, 26, color, true);

        // Уголки рамки объектива
        graphics.fill(10, 10, 26, 12, color);
        graphics.fill(10, 10, 12, 26, color);
        graphics.fill(w - 26, h - 12, w - 10, h - 10, color);
        graphics.fill(w - 12, h - 26, w - 10, h - 10, color);

        // 4. Центр экрана
        if (signalLost) {
            graphics.fill(cx - 115, cy - 22, cx + 115, cy + 22, 0xEE140000);
            graphics.fill(cx - 115, cy - 22, cx + 115, cy - 20, 0xFFFF2222);
            graphics.fill(cx - 115, cy + 20, cx + 115, cy + 22, 0xFFFF2222);
            if ((now / 350L) % 2 == 0) {
                graphics.centeredText(mc.font, "SIGNAL LOST - CONTROLS LOCKED", cx, cy - 11, 0xFFFF3333);
            }
            graphics.centeredText(mc.font, "RESTART FREECAM TO RECONNECT", cx, cy + 4, 0xFFDDDDDD);
        } else {
            graphics.fill(cx - 8, cy, cx - 3, cy + 1, color);
            graphics.fill(cx + 4, cy, cx + 9, cy + 1, color);
            graphics.fill(cx, cy - 6, cx + 1, cy - 2, color);
            graphics.fill(cx, cy + 3, cx + 1, cy + 7, color);
        }
    }
}
