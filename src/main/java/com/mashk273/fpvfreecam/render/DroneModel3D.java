package com.mashk273.fpvfreecam.render;

import com.google.gson.*;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class DroneModel3D {
    private static final Map<String, Model.Simple> MODEL_CACHE = new HashMap<>();
    private static final Identifier[] TEX_IDS = {
        Identifier.fromNamespaceAndPath("fpvfreecam", "dynamic/pal0"),
        Identifier.fromNamespaceAndPath("fpvfreecam", "dynamic/pal1"),
        Identifier.fromNamespaceAndPath("fpvfreecam", "dynamic/pal2")
    };
    private static final DynamicTexture[] TEX_ARR = new DynamicTexture[3];
    private static final int[] LAST_RGB = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
    private static final Set<Direction> ALL_DIRS = EnumSet.allOf(Direction.class);

    public static Identifier getPaletteTexture(int bodyRgb) { return getSlotTexture(0, bodyRgb); }
    public static Identifier getSlotTexture(int slot, int rgb) {
        int cleanRgb = rgb & 0x00FFFFFF;
        if (TEX_ARR[slot] == null) {
            TEX_ARR[slot] = new DynamicTexture(() -> "fpvfreecam_pal_" + slot, new NativeImage(64, 64, false));
            Minecraft.getInstance().getTextureManager().register(TEX_IDS[slot], TEX_ARR[slot]);
            LAST_RGB[slot] = Integer.MIN_VALUE;
        }
        if (LAST_RGB[slot] != cleanRgb) {
            LAST_RGB[slot] = cleanRgb;
            NativeImage img = TEX_ARR[slot].getPixels();
            if (img != null) {
                int alpha = (slot == 1) ? 0x38000000 : (slot == 2 ? 0xCC000000 : 0xFF000000);
                fillRect(img, 0, 0, 32, 32, (rgbToAbgr(cleanRgb) & 0x00FFFFFF) | alpha);
                fillRect(img, 32, 0, 32, 32, rgbToAbgr(0x1D2124));
                fillRect(img, 0, 32, 32, 32, rgbToAbgr(0x1B5E8A));
                fillRect(img, 32, 32, 32, 32, rgbToAbgr(0x9E9396));
                img.setPixelABGR(63, 63, 0xFFFFFFFF);
                TEX_ARR[slot].upload();
            }
        }
        return TEX_IDS[slot];
    }

    private static int rgbToAbgr(int rgb) { return 0xFF000000 | ((rgb & 0xFF) << 16) | (rgb & 0xFF00) | ((rgb >> 16) & 0xFF); }
    private static void fillRect(NativeImage img, int sx, int sy, int w, int h, int abgr) {
        for (int y = sy; y != sy + h; y++) for (int x = sx; x != sx + w; x++) img.setPixelABGR(x, y, abgr);
    }

    public static Model.Simple getOrBuildModel(String style) {
        String key = (style == null ? "racing" : style.toLowerCase());
        return MODEL_CACHE.computeIfAbsent(key, DroneModel3D::loadModelPartFromJson);
    }

    private static Model.Simple loadModelPartFromJson(String style) {
        String path = "/assets/fpvfreecam/drone_models/" + style + ".json";
        List<ModelPart.Cube> rootCubes = new ArrayList<>();
        Map<String, ModelPart> children = new HashMap<>();
        try (InputStream is = DroneModel3D.class.getResourceAsStream(path)) {
            if (is == null && !"racing".equals(style)) return loadModelPartFromJson("racing");
            if (is != null) {
                JsonObject root = JsonParser.parseReader(new InputStreamReader(is, StandardCharsets.UTF_8)).getAsJsonObject();
                int idx = 0;
                for (JsonElement el : root.getAsJsonArray("elements")) {
                    JsonObject obj = el.getAsJsonObject();
                    JsonArray from = obj.getAsJsonArray("from"), to = obj.getAsJsonArray("to");
                    float fx = from.get(0).getAsFloat() - 8f, fy = 8.0f - to.get(1).getAsFloat(), fz = from.get(2).getAsFloat() - 8f;
                    float dx = Math.max(0.05f, to.get(0).getAsFloat() - from.get(0).getAsFloat());
                    float dy = Math.max(0.05f, to.get(1).getAsFloat() - from.get(1).getAsFloat());
                    float dz = Math.max(0.05f, to.get(2).getAsFloat() - from.get(2).getAsFloat());
                    int cIdx = obj.has("uv") ? Math.max(0, Math.min(3, ((int) Math.floor(obj.getAsJsonArray("uv").get(0).getAsFloat())) >> 2)) : 0;
                    int u = (cIdx == 1 || cIdx == 3) ? 33 : 1, v = (cIdx == 2 || cIdx == 3) ? 33 : 1;
                    float ox = 0, oy = 0, oz = 0, angleDeg = 0; String axis = "y";
                    if (obj.has("rotation")) {
                        JsonObject rot = obj.getAsJsonObject("rotation");
                        angleDeg = rot.get("angle").getAsFloat(); axis = rot.get("axis").getAsString();
                        JsonArray orig = rot.getAsJsonArray("origin");
                        ox = orig.get(0).getAsFloat() - 8f; oy = 8.0f - orig.get(1).getAsFloat(); oz = orig.get(2).getAsFloat() - 8f;
                    }
                    if (angleDeg == 0f) rootCubes.add(new ModelPart.Cube(u, v, fx, fy, fz, dx, dy, dz, 0, 0, 0, false, 64f, 64f, ALL_DIRS));
                    else {
                        ModelPart.Cube c = new ModelPart.Cube(u, v, fx - ox, fy - oy, fz - oz, dx, dy, dz, 0, 0, 0, false, 64f, 64f, ALL_DIRS);
                        ModelPart child = new ModelPart(Collections.singletonList(c), Collections.emptyMap());
                        float rad = (float) Math.toRadians(angleDeg);
                        child.loadPose(PartPose.offsetAndRotation(ox, oy, oz, "x".equals(axis) ? -rad : 0f, "y".equals(axis) ? -rad : 0f, "z".equals(axis) ? rad : 0f));
                        children.put("p_" + (idx++), child);
                    }
                }
            }
        } catch (Exception e) { e.printStackTrace(); }
        Map<String, ModelPart> wm = new HashMap<>();
        wm.put("body", new ModelPart(rootCubes, children));
        return new Model.Simple(new ModelPart(Collections.emptyList(), wm), RenderTypes::entityCutout);
    }

    private static float[] getLensOffset(String style) {
        if (style == null) return new float[]{0.0f, -2.8f};
        return switch (style.toUpperCase()) {
            case "CINEWHOOP" -> new float[]{1.35f, -4.6f};
            case "MINI" -> new float[]{0.45f, -1.8f};
            case "FREESTYLE" -> new float[]{0.65f, -4.2f};
            default -> new float[]{0.0f, -2.8f};
        };
    }

    public static void renderGui3D(GuiGraphicsExtractor g, String style, int x1, int y1, int x2, int y2,
                                   float scale, float zoom, float yawDeg, float pitchDeg, int bodyRgb,
                                   boolean previewLight, int lightRgb, boolean previewLaser, int laserRgb) {
        float safeScale = Math.min(320.0f, Math.max(20.0f, scale));
        float pitchRad = (float) Math.toRadians(pitchDeg);
        float[] lens = getLensOffset(style);
        boolean facingFront = Math.cos(Math.toRadians(yawDeg)) > 0.05;

        if (!facingFront) {
            renderGuiFx(g, lens, pitchRad, yawDeg, safeScale, x1, y1, x2, y2, previewLight, lightRgb, previewLaser, laserRgb);
        }

        ModelPart rawBody = getOrBuildModel(style).root().getChild("body");
        Map<String, ModelPart> pivotChild = new HashMap<>();
        pivotChild.put("drone_inner", rawBody);
        ModelPart virtualAxisX = new ModelPart(Collections.emptyList(), pivotChild);
        virtualAxisX.loadPose(PartPose.offsetAndRotation(0f, 0f, 0f, pitchRad, 0f, 0f));
        Map<String, ModelPart> rootMap = new HashMap<>();
        rootMap.put("body", virtualAxisX);
        g.skin(new Model.Simple(new ModelPart(Collections.emptyList(), rootMap), RenderTypes::entityCutout), getSlotTexture(0, bodyRgb), safeScale, 0f, yawDeg, 0f, x1, y1, x2, y2);

        if (facingFront) {
            renderGuiFx(g, lens, pitchRad, yawDeg, safeScale, x1, y1, x2, y2, previewLight, lightRgb, previewLaser, laserRgb);
        }
    }

    private static void renderGuiFx(GuiGraphicsExtractor g, float[] lens, float pitchRad, float yawDeg, float safeScale,
                                    int x1, int y1, int x2, int y2, boolean previewLight, int lightRgb, boolean previewLaser, int laserRgb) {
        if (previewLight) {
            List<ModelPart.Cube> lc = new ArrayList<>();
            for (int i = 1; i <= 10; i++) {
                float r = 0.14f + i * 0.12f;
                lc.add(new ModelPart.Cube(1, 1, -r, lens[0] - r, lens[1] - i * 0.72f, r * 2f, r * 2f, 0.76f, 0, 0, 0, false, 64f, 64f, ALL_DIRS));
            }
            ModelPart ax = new ModelPart(lc, Collections.emptyMap());
            ax.loadPose(PartPose.offsetAndRotation(0f, 0f, 0f, pitchRad, 0f, 0f));
            Map<String, ModelPart> wm = new HashMap<>(); wm.put("body", ax);
            g.skin(new Model.Simple(new ModelPart(Collections.emptyList(), wm), RenderTypes::entityTranslucentEmissive), getSlotTexture(1, lightRgb), safeScale, 0f, yawDeg, 0f, x1, y1, x2, y2);
        }
        if (previewLaser) {
            List<ModelPart.Cube> rc = new ArrayList<>();
            rc.add(new ModelPart.Cube(1, 1, -0.08f, lens[0] - 0.08f, lens[1] - 9.2f, 0.16f, 0.16f, 9.2f, 0, 0, 0, false, 64f, 64f, ALL_DIRS));
            rc.add(new ModelPart.Cube(1, 1, -0.22f, lens[0] - 0.22f, lens[1] - 0.25f, 0.44f, 0.44f, 0.30f, 0, 0, 0, false, 64f, 64f, ALL_DIRS));
            ModelPart ax = new ModelPart(rc, Collections.emptyMap());
            ax.loadPose(PartPose.offsetAndRotation(0f, 0f, 0f, pitchRad, 0f, 0f));
            Map<String, ModelPart> wm = new HashMap<>(); wm.put("body", ax);
            g.skin(new Model.Simple(new ModelPart(Collections.emptyList(), wm), RenderTypes::entityTranslucentEmissive), getSlotTexture(2, laserRgb), safeScale, 0f, yawDeg, 0f, x1, y1, x2, y2);
        }
    }

    public static void submitWorld3D(PoseStack ps, SubmitNodeCollector col, String style, float yaw, float pitch, float roll,
                                     int ledRgb, boolean lightOn, int lightRgb, boolean laserOn, int laserRgb) {
        Model.Simple model = getOrBuildModel(style);
        Identifier tex = getSlotTexture(0, ledRgb);
        ps.pushPose();
        ps.mulPose(new Matrix4f().rotate(Axis.YP.rotationDegrees(-yaw)));
        ps.mulPose(new Matrix4f().rotate(Axis.XP.rotationDegrees(pitch)));
        ps.mulPose(new Matrix4f().rotate(Axis.ZP.rotationDegrees(roll)));
        ps.scale(0.85f, -0.85f, -0.85f);
        col.submitModel(model, net.minecraft.util.Unit.INSTANCE, ps, RenderTypes.entityCutout(tex), 0x00F000F0, OverlayTexture.NO_OVERLAY, -1);
        if (lightOn || laserOn) {
            ps.pushPose();
            ps.translate(0.0f, -0.02f, 0.0f);
            col.submitCustomGeometry(ps, RenderTypes.entityTranslucentEmissive(tex), (pose, vc) -> {
                if (lightOn) renderBeamCone(pose, vc, lightRgb);
                if (laserOn) renderLaserBeam(pose, vc, laserRgb);
            });
            ps.popPose();
        }
        ps.popPose();
    }

    public static void submitBeamOnly(PoseStack ps, SubmitNodeCollector col, float yaw, float pitch, float roll, int ledRgb,
                                      boolean lightOn, int lightRgb, boolean laserOn, int laserRgb) {
        if (!laserOn) return;
        Identifier tex = getSlotTexture(0, ledRgb);
        ps.pushPose();
        ps.mulPose(new Matrix4f().rotate(Axis.YP.rotationDegrees(-yaw)));
        ps.mulPose(new Matrix4f().rotate(Axis.XP.rotationDegrees(pitch)));
        ps.mulPose(new Matrix4f().rotate(Axis.ZP.rotationDegrees(roll)));
        ps.scale(0.85f, -0.85f, -0.85f);
        ps.translate(0.0f, -0.02f, 0.0f);
        col.submitCustomGeometry(ps, RenderTypes.entityTranslucentEmissive(tex), (pose, vc) -> renderLaserBeam(pose, vc, laserRgb));
        ps.popPose();
    }

    private static void renderBeamCone(PoseStack.Pose pose, VertexConsumer vc, int rgb) {
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        float dist = Math.max(2.5f, DroneFlashlightManager.getLastBeamDistance());
        float farR1 = 0.25f + dist * 0.10f, farR2 = 0.50f + dist * 0.20f;
        for (int i = 0; i != 24; i++) {
            double a1 = (Math.PI * 2.0 * i) / 24.0, a2 = (Math.PI * 2.0 * (i + 1)) / 24.0;
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1), c2 = (float) Math.cos(a2), s2 = (float) Math.sin(a2);
            quad2S(pose, vc, c1 * 0.04f, s1 * 0.04f, -0.25f, c2 * 0.04f, s2 * 0.04f, -0.25f, c2 * farR1, s2 * farR1, -dist, c1 * farR1, s1 * farR1, -dist, r, g, b, 46, 0);
            quad2S(pose, vc, c1 * 0.08f, s1 * 0.08f, -0.25f, c2 * 0.08f, s2 * 0.08f, -0.25f, c2 * farR2, s2 * farR2, -dist, c1 * farR2, s1 * farR2, -dist, r, g, b, 20, 0);
        }
    }

    private static void renderLaserBeam(PoseStack.Pose pose, VertexConsumer vc, int rgb) {
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        float dist = Math.max(2.5f, DroneFlashlightManager.getLastBeamDistance()), rad = 0.005f;
        for (int i = 0; i != 8; i++) {
            double a1 = (Math.PI * 2.0 * i) / 8.0, a2 = (Math.PI * 2.0 * (i + 1)) / 8.0;
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1), c2 = (float) Math.cos(a2), s2 = (float) Math.sin(a2);
            quad2S(pose, vc, c1 * rad, s1 * rad, -0.25f, c2 * rad, s2 * rad, -0.25f, c2 * rad, s2 * rad, -dist, c1 * rad, s1 * rad, -dist, r, g, b, 225, 185);
        }
    }

    private static void quad2S(PoseStack.Pose pose, VertexConsumer vc, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3, float x4, float y4, float z4, int r, int g, int b, int aN, int aF) {
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, aN).setUv(0.99f, 0.99f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00F000F0).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, aN).setUv(0.99f, 0.99f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00F000F0).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, aF).setUv(0.99f, 0.99f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00F000F0).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x4, y4, z4).setColor(r, g, b, aF).setUv(0.99f, 0.99f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00F000F0).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x4, y4, z4).setColor(r, g, b, aF).setUv(0.99f, 0.99f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00F000F0).setNormal(pose, 0, -1, 0);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, aF).setUv(0.99f, 0.99f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00F000F0).setNormal(pose, 0, -1, 0);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, aN).setUv(0.99f, 0.99f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00F000F0).setNormal(pose, 0, -1, 0);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, aN).setUv(0.99f, 0.99f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00F000F0).setNormal(pose, 0, -1, 0);
    }
}
