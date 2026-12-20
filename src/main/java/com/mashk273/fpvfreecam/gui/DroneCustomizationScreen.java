package com.mashk273.fpvfreecam.gui;

import com.mashk273.fpvfreecam.config.FpvConfig;
import com.mashk273.fpvfreecam.render.DroneModel3D;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import java.awt.Color;

public class DroneCustomizationScreen extends Screen {
    private static final String[] STYLES = {"RACING", "CINEWHOOP", "MINI", "FREESTYLE"};
    private final Screen parent;
    private int activeTab = 0;
    private boolean fullscreen = false;

    private float[] hues = new float[4], sats = new float[4], vals = new float[4];
    private EditBox[] hexInputs = new EditBox[4];
    private boolean updatingHex = false;
    private int paletteDrag = 0;

    private static DynamicTexture[] svTex = new DynamicTexture[4];
    private static final Identifier[] SV_ID = {
        Identifier.fromNamespaceAndPath("fpvfreecam", "dynamic/sv0"), Identifier.fromNamespaceAndPath("fpvfreecam", "dynamic/sv1"),
        Identifier.fromNamespaceAndPath("fpvfreecam", "dynamic/sv2"), Identifier.fromNamespaceAndPath("fpvfreecam", "dynamic/sv3")
    };
    private static float[] lastH = {-1f, -1f, -1f, -1f};

    private float targetYaw = -22f, targetPitch = 18f, targetZoom = 1.0f;
    private float smoothYaw = -22f, smoothPitch = 18f, smoothZoom = 1.0f;
    private long lastNanos = 0L;

    private boolean previewLight = false, previewLaser = false;
    private Button tabBodyBtn, tabFxBtn, lightToggleBtn, laserToggleBtn, fullBtn, backBtn;
    private final Button[] styleButtons = new Button[4];
    private ViewportWidget viewport;

    private class ViewportWidget extends AbstractWidget {
        public ViewportWidget(int x, int y, int w, int h) { super(x, y, w, h, Component.empty()); }
        @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {}
        @Override protected void onDrag(MouseButtonEvent e, double dx, double dy) {
            targetYaw += (float) dx * 1.6f;
            targetPitch = Mth.clamp(targetPitch + (float) dy * 1.4f, -85f, 85f);
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) {}
        @Override public void playDownSound(net.minecraft.client.sounds.SoundManager sm) {}
    }

    public DroneCustomizationScreen(Screen parent) {
        super(Component.literal("Настройка дрона"));
        this.parent = parent;
        loadHsb(0, FpvConfig.INSTANCE.nickColor); loadHsb(1, FpvConfig.INSTANCE.droneLedColor);
        loadHsb(2, FpvConfig.INSTANCE.flashlightColor); loadHsb(3, FpvConfig.INSTANCE.laserColor);
    }

    private void loadHsb(int idx, int rgb) {
        float[] hsb = Color.RGBtoHSB((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, null);
        hues[idx] = hsb[0]; sats[idx] = hsb[1]; vals[idx] = hsb[2];
    }

    private int getRgb(int idx) { return Color.HSBtoRGB(hues[idx], sats[idx], vals[idx]) & 0xFFFFFF; }
    private void saveColors() {
        FpvConfig.INSTANCE.nickColor = getRgb(0); FpvConfig.INSTANCE.droneLedColor = getRgb(1);
        FpvConfig.INSTANCE.flashlightColor = getRgb(2); FpvConfig.INSTANCE.laserColor = getRgb(3);
    }

    private int getLeftW() {
        int pad = 10;
        if (fullscreen) return this.width - pad * 2;
        int rightW = Math.min(205, Math.max(175, this.width / 3));
        return this.width - rightW - pad * 3;
    }

    @Override
    protected void init() {
        int pad = 10, rightW = Math.min(205, Math.max(175, this.width / 3)), rightX = this.width - rightW - pad, leftW = getLeftW();
        int tabW = (rightW - 14) / 2;
        this.tabBodyBtn = Button.builder(Component.literal("Корпус / Ник"), b -> { this.activeTab = 0; updateLayoutVis(); }).bounds(rightX + 5, pad + 5, tabW, 18).build();
        this.tabFxBtn = Button.builder(Component.literal("Свет / Лазер"), b -> { this.activeTab = 1; updateLayoutVis(); }).bounds(rightX + 9 + tabW, pad + 5, tabW, 18).build();
        this.addRenderableWidget(this.tabBodyBtn); this.addRenderableWidget(this.tabFxBtn);

        for (int i = 0; i < 4; i++) {
            final int idx = i;
            EditBox eb = new EditBox(this.font, rightX + 6, pad + 82 + (i % 2) * 80, rightW - 32, 14, Component.literal("HEX"));
            eb.setMaxLength(7); eb.setValue(String.format("#%06X", getRgb(idx)));
            eb.setResponder(s -> { if (!updatingHex && s.replace("#", "").length() == 6) try { loadHsb(idx, Integer.parseInt(s.replace("#", ""), 16)); saveColors(); } catch (Exception ignored) {} });
            hexInputs[i] = eb; this.addRenderableWidget(eb);
        }
        for (int i = 0; i < STYLES.length; i++) {
            final String st = STYLES[i];
            styleButtons[i] = Button.builder(Component.literal(st), b -> { FpvConfig.INSTANCE.droneVisualStyle = st; refreshStyleButtons(); }).bounds(rightX + 6, pad + 190 + i * 20, rightW - 12, 18).build();
            this.addRenderableWidget(styleButtons[i]);
        }

        int bw = (leftW - 18) / 2;
        this.lightToggleBtn = Button.builder(Component.literal(previewLight ? "Свет: ВКЛ" : "Свет: ВЫКЛ"), b -> { previewLight = !previewLight; b.setMessage(Component.literal(previewLight ? "Свет: ВКЛ" : "Свет: ВЫКЛ")); }).bounds(pad + 6, this.height - pad - 42, bw, 18).build();
        this.laserToggleBtn = Button.builder(Component.literal(previewLaser ? "Лазер: ВКЛ" : "Лазер: ВЫКЛ"), b -> { previewLaser = !previewLaser; b.setMessage(Component.literal(previewLaser ? "Лазер: ВКЛ" : "Лазер: ВЫКЛ")); }).bounds(pad + 12 + bw, this.height - pad - 42, bw, 18).build();
        this.fullBtn = Button.builder(Component.literal(fullscreen ? "🗗" : "⛶"), b -> { fullscreen = !fullscreen; b.setMessage(Component.literal(fullscreen ? "🗗" : "⛶")); rebuildLayout(); }).bounds(pad + leftW - 24, pad + 4, 20, 18).build();
        this.backBtn = Button.builder(Component.literal("Назад"), b -> onClose()).bounds(rightX + 6, this.height - pad - 24, rightW - 12, 18).build();
        this.viewport = new ViewportWidget(pad + 4, pad + 26, leftW - 8, this.height - pad * 2 - 72);

        this.addRenderableWidget(this.lightToggleBtn); this.addRenderableWidget(this.laserToggleBtn);
        this.addRenderableWidget(this.fullBtn); this.addRenderableWidget(this.backBtn);
        this.addRenderableWidget(this.viewport);
        refreshStyleButtons(); updateLayoutVis();
    }

    private void rebuildLayout() {
        int pad = 10, leftW = getLeftW(), bw = (leftW - 18) / 2;
        this.lightToggleBtn.setPosition(pad + 6, this.height - pad - 42); this.lightToggleBtn.setWidth(bw);
        this.laserToggleBtn.setPosition(pad + 12 + bw, this.height - pad - 42); this.laserToggleBtn.setWidth(bw);
        this.fullBtn.setPosition(pad + leftW - 24, pad + 4);
        this.viewport.setWidth(leftW - 8);
        updateLayoutVis();
    }

    private void updateLayoutVis() {
        boolean showRight = !fullscreen;
        tabBodyBtn.visible = tabFxBtn.visible = backBtn.visible = showRight;
        for (Button b : styleButtons) b.visible = showRight;
        hexInputs[0].visible = hexInputs[1].visible = showRight && (activeTab == 0);
        hexInputs[2].visible = hexInputs[3].visible = showRight && (activeTab == 1);
        tabBodyBtn.active = (activeTab != 0); tabFxBtn.active = (activeTab != 1);
    }

    private void refreshStyleButtons() { for (int i = 0; i < STYLES.length; i++) styleButtons[i].active = !STYLES[i].equalsIgnoreCase(FpvConfig.INSTANCE.droneVisualStyle); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int pad = 10, rightW = Math.min(205, Math.max(175, this.width / 3)), rightX = this.width - rightW - pad, leftW = getLeftW(), boxH = this.height - pad * 2;
        drawPanel(g, pad, pad, leftW, boxH);
        if (!fullscreen) drawPanel(g, rightX, pad, rightW, boxH);
        super.extractRenderState(g, mouseX, mouseY, partialTick);

        long now = System.nanoTime();
        float dt = (lastNanos == 0L) ? 0.016f : Math.min(0.05f, (now - lastNanos) / 1_000_000_000f);
        lastNanos = now;
        float k = 1.0f - (float) Math.exp(-26.0 * dt);
        smoothYaw += (targetYaw - smoothYaw) * k;
        smoothPitch += (targetPitch - smoothPitch) * k;
        smoothZoom += (targetZoom - smoothZoom) * k;

        int cx = pad + leftW / 2;
        g.centeredText(this.font, fullscreen ? "Предпросмотр дрона (Полный экран)" : "Предпросмотр дрона", cx, pad + 8, 0xFFFFFFFF);
        g.centeredText(this.font, String.format("Зажмите ЛКМ и тяните — вращение 360° | Колёсико — зум (%.1fx)", smoothZoom), cx, pad + 19, 0xFF9AA4B8);

        float baseScale = Math.min(leftW * 0.22f, (boxH - 80) * 0.24f);
        float modelScale = baseScale * smoothZoom;
        int compY = Math.round(modelScale * 1.601f) - 203;
        g.enableScissor(pad + 2, pad + 26, pad + leftW - 2, this.height - pad - 46);
        DroneModel3D.renderGui3D(g, FpvConfig.INSTANCE.droneVisualStyle, pad + 18, pad + 30 + compY, pad + leftW + 10, pad + boxH - 46 + compY, modelScale, smoothZoom, smoothYaw, smoothPitch, getRgb(1), previewLight, getRgb(2), previewLaser, getRgb(3));
        g.disableScissor();

        String nick = Minecraft.getInstance().getUser().getName();
        g.nextStratum();
        int nw = this.font.width(nick) + 12;
        g.fill(pad + 6, pad + 6, pad + 6 + nw, pad + 20, 0xAA0A0D14);
        g.fill(pad + 6, pad + 6, pad + 6 + nw, pad + 7, 0x66FFFFFF);
        g.text(this.font, nick, pad + 12, pad + 9, 0xFF000000 | getRgb(0), false);
        g.centeredText(this.font, FpvConfig.INSTANCE.droneVisualStyle, cx, this.height - pad - 16, 0xFFFFFFFF);

        if (!fullscreen) {
            int slotA = (activeTab == 0) ? 0 : 2, slotB = (activeTab == 0) ? 1 : 3;
            g.text(this.font, (activeTab == 0) ? "Цвет ника: " + nick : "Цвет света прожектора", rightX + 6, pad + 28, 0xFF000000 | getRgb(slotA), false);
            drawKritaPalette(g, slotA, rightX + 6, pad + 40, rightW - 32, 38);
            g.fill(rightX + rightW - 22, pad + 82, rightX + rightW - 6, pad + 96, 0xFF000000 | getRgb(slotA));
            g.text(this.font, (activeTab == 0) ? "Цвет дрона" : "Цвет лазера", rightX + 6, pad + 108, 0xFF000000 | getRgb(slotB), false);
            drawKritaPalette(g, slotB, rightX + 6, pad + 120, rightW - 32, 38);
            g.fill(rightX + rightW - 22, pad + 162, rightX + rightW - 6, pad + 176, 0xFF000000 | getRgb(slotB));
            g.text(this.font, "Модель дрона:", rightX + 6, pad + 178, 0xFFCCCCCC, false);
        }
    }

    private void drawKritaPalette(GuiGraphicsExtractor g, int slot, int svX, int svY, int svW, int svH) {
        int hueX = svX + svW + 4;
        if (svTex[slot] == null) { svTex[slot] = new DynamicTexture(() -> "fpv_sv_" + slot, new NativeImage(64, 32, false)); Minecraft.getInstance().getTextureManager().register(SV_ID[slot], svTex[slot]); lastH[slot] = -1f; }
        if (Math.abs(lastH[slot] - hues[slot]) > 0.001f) {
            lastH[slot] = hues[slot]; NativeImage img = svTex[slot].getPixels();
            if (img != null) { for (int y = 0; y < 32; y++) { float cv = 1f - (y / 31f); for (int x = 0; x < 64; x++) { int rgb = Color.HSBtoRGB(hues[slot], x / 63f, cv); img.setPixelABGR(x, y, 0xFF000000 | ((rgb & 0xFF) << 16) | (rgb & 0xFF00) | ((rgb >> 16) & 0xFF)); } } svTex[slot].upload(); }
        }
        g.blit(RenderPipelines.GUI_TEXTURED, SV_ID[slot], svX, svY, 0f, 0f, svW, svH, 64, 32, 64, 32);
        for (int dy = 0; dy < svH; dy++) g.fill(hueX, svY + dy, hueX + 12, svY + dy + 1, 0xFF000000 | (Color.HSBtoRGB(dy / (float) svH, 1f, 1f) & 0xFFFFFF));
        int cx = svX + Math.round(sats[slot] * (svW - 1)), cy = svY + Math.round((1f - vals[slot]) * (svH - 1));
        g.fill(cx - 2, cy - 2, cx + 3, cy + 3, 0xFFFFFFFF); g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFF000000);
        int hy = svY + Math.round(hues[slot] * (svH - 1)); g.fill(hueX - 1, hy - 1, hueX + 13, hy + 2, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean d) {
        if (super.mouseClicked(e, d)) return true;
        if (e.button() == 0 && !fullscreen) {
            int pad = 10, rightW = Math.min(205, Math.max(175, this.width / 3)), rightX = this.width - rightW - pad, svX = rightX + 6, svW = rightW - 32, hueX = svX + svW + 4;
            int slotA = (activeTab == 0) ? 0 : 2, slotB = (activeTab == 0) ? 1 : 3;
            if (e.x() >= svX && e.x() <= svX + svW && e.y() >= pad + 40 && e.y() <= pad + 78) { paletteDrag = slotA + 1; applyPick(e.x(), e.y()); return true; }
            if (e.x() >= hueX && e.x() <= hueX + 12 && e.y() >= pad + 40 && e.y() <= pad + 78) { paletteDrag = slotA + 5; applyPick(e.x(), e.y()); return true; }
            if (e.x() >= svX && e.x() <= svX + svW && e.y() >= pad + 120 && e.y() <= pad + 158) { paletteDrag = slotB + 1; applyPick(e.x(), e.y()); return true; }
            if (e.x() >= hueX && e.x() <= hueX + 12 && e.y() >= pad + 120 && e.y() <= pad + 158) { paletteDrag = slotB + 5; applyPick(e.x(), e.y()); return true; }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (paletteDrag >= 1 && paletteDrag <= 8) { applyPick(e.x(), e.y()); return true; }
        return super.mouseDragged(e, dx, dy);
    }

    @Override public boolean mouseReleased(MouseButtonEvent e) { paletteDrag = 0; return super.mouseReleased(e); }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        int pad = 10, leftW = getLeftW();
        if (mx >= pad && mx <= pad + leftW && my >= pad && my <= this.height - pad) {
            float step = (v > 0) ? 0.1f : (v < 0 ? -0.1f : 0.0f);
            targetZoom = Math.round(Mth.clamp(targetZoom + step, 0.5f, 2.0f) * 10.0f) / 10.0f;
            return true;
        }
        return super.mouseScrolled(mx, my, h, v);
    }

    private void applyPick(double mx, double my) {
        int pad = 10, rightW = Math.min(205, Math.max(175, this.width / 3)), rightX = this.width - rightW - pad, svX = rightX + 6, svW = rightW - 32;
        int slot = (paletteDrag <= 4) ? (paletteDrag - 1) : (paletteDrag - 5), baseY = (slot % 2 == 0) ? (pad + 40) : (pad + 120);
        if (paletteDrag <= 4) { sats[slot] = Mth.clamp((float) ((mx - svX) / svW), 0f, 1f); vals[slot] = 1f - Mth.clamp((float) ((my - baseY) / 38.0), 0f, 1f); }
        else { hues[slot] = Mth.clamp((float) ((my - baseY) / 38.0), 0f, 1f); }
        saveColors(); updatingHex = true; hexInputs[slot].setValue(String.format("#%06X", getRgb(slot))); updatingHex = false;
    }

    private void drawPanel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xCC111319); g.fill(x, y, x + w, y + 1, 0xFF343B4A); g.fill(x, y + h - 1, x + w, y + h, 0xFF343B4A); g.fill(x, y, x + 1, y + h, 0xFF343B4A); g.fill(x + w - 1, y, x + w, y + h, 0xFF343B4A);
    }

    @Override public void onClose() { saveColors(); FpvConfig.save(); Minecraft.getInstance().setScreenAndShow(this.parent); }
}
