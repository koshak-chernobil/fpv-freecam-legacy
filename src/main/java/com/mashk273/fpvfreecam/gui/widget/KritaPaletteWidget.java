package com.mashk273.fpvfreecam.gui.widget;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import java.awt.Color;
import java.util.function.IntConsumer;

public class KritaPaletteWidget extends AbstractWidget {
    private static int nextId = 0;

    private final Identifier texId;
    private DynamicTexture svTex;
    private float lastH = -1f;

    private float hue;
    private float sat;
    private float val;

    private int dragMode = 0; // 0 = нет, 1 = квадрат SV, 2 = полоска Hue
    private final IntConsumer onColorChanged;

    public KritaPaletteWidget(int x, int y, int width, int height, int initialRgb, IntConsumer onColorChanged) {
        super(x, y, width, height, Component.empty());
        this.texId = Identifier.fromNamespaceAndPath("fpvfreecam", "dynamic/krita_sv_" + (nextId++));
        this.onColorChanged = onColorChanged;
        setRgb(initialRgb, false);
    }

    public int getRgb() {
        return Color.HSBtoRGB(hue, sat, val) & 0xFFFFFF;
    }

    public void setRgb(int rgb, boolean notify) {
        float[] hsb = Color.RGBtoHSB((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, null);
        this.hue = hsb[0];
        this.sat = hsb[1];
        this.val = hsb[2];
        this.lastH = -1f;
        if (notify && onColorChanged != null) {
            onColorChanged.accept(getRgb());
        }
    }

    private int getSvWidth() {
        return Math.max(10, this.width - 16);
    }

    private int getHueX() {
        return this.getX() + getSvWidth() + 4;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int svX = this.getX();
        int svY = this.getY();
        int svW = getSvWidth();
        int svH = this.height;
        int hueX = getHueX();

        if (svTex == null) {
            svTex = new DynamicTexture(() -> "fpv_krita_sv", new NativeImage(64, 32, false));
            Minecraft.getInstance().getTextureManager().register(texId, svTex);
            lastH = -1f;
        }

        if (Math.abs(lastH - hue) > 0.0005f || lastH < 0f) {
            lastH = hue;
            NativeImage img = svTex.getPixels();
            if (img != null) {
                for (int y = 0; y < 32; y++) {
                    float cv = 1f - (y / 31f);
                    for (int x = 0; x < 64; x++) {
                        int rgb = Color.HSBtoRGB(hue, x / 63f, cv);
                        img.setPixelABGR(x, y, 0xFF000000 | ((rgb & 0xFF) << 16) | (rgb & 0xFF00) | ((rgb >> 16) & 0xFF));
                    }
                }
                svTex.upload();
            }
        }

        g.blit(RenderPipelines.GUI_TEXTURED, texId, svX, svY, 0f, 0f, svW, svH, 64, 32, 64, 32);

        for (int dy = 0; dy < svH; dy++) {
            int col = 0xFF000000 | (Color.HSBtoRGB(dy / (float) svH, 1f, 1f) & 0xFFFFFF);
            g.fill(hueX, svY + dy, hueX + 12, svY + dy + 1, col);
        }

        int cx = svX + Math.round(sat * (svW - 1));
        int cy = svY + Math.round((1f - val) * (svH - 1));
        g.fill(cx - 2, cy - 2, cx + 3, cy + 3, 0xFFFFFFFF);
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFF000000);

        int hy = svY + Math.round(hue * (svH - 1));
        g.fill(hueX - 1, hy - 1, hueX + 13, hy + 2, 0xFFFFFFFF);
    }

    @Override
    public void onClick(MouseButtonEvent e, boolean d) {
        double mx = e.x();
        int hueX = getHueX();
        if (mx >= hueX && mx <= hueX + 12) {
            dragMode = 2;
        } else {
            dragMode = 1;
        }
        pickAt(e.x(), e.y());
    }

    @Override
    protected void onDrag(MouseButtonEvent e, double dx, double dy) {
        if (dragMode == 0) {
            onClick(e, false);
        } else {
            pickAt(e.x(), e.y());
        }
    }

    @Override
    public void onRelease(MouseButtonEvent e) {
        dragMode = 0;
    }

    private void pickAt(double mx, double my) {
        int svX = this.getX();
        int svY = this.getY();
        int svW = getSvWidth();
        int svH = this.height;

        if (dragMode == 2) {
            hue = Mth.clamp((float) ((my - svY) / (double) svH), 0f, 1f);
        } else {
            sat = Mth.clamp((float) ((mx - svX) / (double) svW), 0f, 1f);
            val = 1f - Mth.clamp((float) ((my - svY) / (double) svH), 0f, 1f);
        }

        if (onColorChanged != null) {
            onColorChanged.accept(getRgb());
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput out) {}

    @Override
    public void playDownSound(SoundManager sm) {}
}
