package com.mashk273.fpvfreecam.gui;

import com.mashk273.fpvfreecam.config.FpvConfig;
import com.mashk273.fpvfreecam.gui.widget.KritaPaletteWidget;
import com.mashk273.fpvfreecam.render.DroneModel3D;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public class DroneCustomizationScreen extends Screen {
    private static final String[] STYLES = {"RACING", "CINEWHOOP", "MINI", "FREESTYLE"};
    private final Screen parent;
    private int activeTab = 0;
    private boolean fullscreen = false;

    private final KritaPaletteWidget[] palettes = new KritaPaletteWidget[4];
    private final EditBox[] hexInputs = new EditBox[4];
    private boolean updatingHex = false;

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
        super(Component.translatable("config.fpvfreecam.customization.title"));
        this.parent = parent;
    }

    private int getInitialCfgColor(int idx) {
        return switch (idx) {
            case 0 -> FpvConfig.INSTANCE.nickColor;
            case 1 -> FpvConfig.INSTANCE.droneLedColor;
            case 2 -> FpvConfig.INSTANCE.flashlightColor;
            default -> FpvConfig.INSTANCE.laserColor;
        };
    }

    private int getRgb(int idx) {
        return palettes[idx] != null ? palettes[idx].getRgb() : getInitialCfgColor(idx);
    }

    private void saveColors() {
        FpvConfig.INSTANCE.nickColor = getRgb(0);
        FpvConfig.INSTANCE.droneLedColor = getRgb(1);
        FpvConfig.INSTANCE.flashlightColor = getRgb(2);
        FpvConfig.INSTANCE.laserColor = getRgb(3);
    }

    private Component getLightBtnText() {
        return Component.translatable(previewLight ? "gui.fpvfreecam.light.on" : "gui.fpvfreecam.light.off");
    }

    private Component getLaserBtnText() {
        return Component.translatable(previewLaser ? "gui.fpvfreecam.laser.on" : "gui.fpvfreecam.laser.off");
    }

    private int getLeftW() {
        int pad = 10;
        if (fullscreen) return this.width - pad * 2;
        int rightW = Math.min(205, Math.max(175, this.width / 3));
        return this.width - rightW - pad * 3;
    }

    @Override
    protected void init() {
        int pad = 10, rightW = Math.min(205, Math.max(175, this.width / 3));
        int rightX = this.width - rightW - pad, leftW = getLeftW();
        int tabW = (rightW - 14) / 2;

        this.tabBodyBtn = Button.builder(Component.translatable("gui.fpvfreecam.tab.body"), b -> {
            this.activeTab = 0;
            updateLayoutVis();
        }).bounds(rightX + 5, pad + 5, tabW, 18).build();

        this.tabFxBtn = Button.builder(Component.translatable("gui.fpvfreecam.tab.fx"), b -> {
            this.activeTab = 1;
            updateLayoutVis();
        }).bounds(rightX + 9 + tabW, pad + 5, tabW, 18).build();

        this.addRenderableWidget(this.tabBodyBtn);
        this.addRenderableWidget(this.tabFxBtn);

        for (int i = 0; i < 4; i++) {
            final int idx = i;
            int initCol = getInitialCfgColor(idx);
            int py = pad + 40 + (i % 2) * 80;

            KritaPaletteWidget pal = new KritaPaletteWidget(rightX + 6, py, rightW - 16, 38, initCol, rgb -> {
                saveColors();
                if (hexInputs[idx] != null) {
                    updatingHex = true;
                    hexInputs[idx].setValue(String.format("#%06X", rgb));
                    updatingHex = false;
                }
            });
            palettes[i] = pal;
            this.addRenderableWidget(pal);

            EditBox eb = new EditBox(this.font, rightX + 6, pad + 82 + (i % 2) * 80, rightW - 32, 14, Component.literal("HEX"));
            eb.setMaxLength(7);
            eb.setValue(String.format("#%06X", initCol));
            eb.setResponder(s -> {
                if (!updatingHex && s.replace("#", "").length() == 6) {
                    try {
                        int parsed = Integer.parseInt(s.replace("#", ""), 16);
                        palettes[idx].setRgb(parsed, false);
                        saveColors();
                    } catch (Exception ignored) {}
                }
            });
            hexInputs[i] = eb;
            this.addRenderableWidget(eb);
        }

        for (int i = 0; i < STYLES.length; i++) {
            final String st = STYLES[i];
            styleButtons[i] = Button.builder(Component.literal(st), b -> {
                FpvConfig.INSTANCE.droneVisualStyle = st;
                refreshStyleButtons();
            }).bounds(rightX + 6, pad + 190 + i * 20, rightW - 12, 18).build();
            this.addRenderableWidget(styleButtons[i]);
        }

        int bw = (leftW - 18) / 2;
        this.lightToggleBtn = Button.builder(getLightBtnText(), b -> {
            previewLight = !previewLight;
            b.setMessage(getLightBtnText());
        }).bounds(pad + 6, this.height - pad - 42, bw, 18).build();

        this.laserToggleBtn = Button.builder(getLaserBtnText(), b -> {
            previewLaser = !previewLaser;
            b.setMessage(getLaserBtnText());
        }).bounds(pad + 12 + bw, this.height - pad - 42, bw, 18).build();

        this.fullBtn = Button.builder(Component.literal(fullscreen ? "🗗" : "⛶"), b -> {
            fullscreen = !fullscreen;
            b.setMessage(Component.literal(fullscreen ? "🗗" : "⛶"));
            rebuildLayout();
        }).bounds(pad + leftW - 24, pad + 4, 20, 18).build();

        this.backBtn = Button.builder(Component.translatable("gui.back"), b -> onClose())
            .bounds(rightX + 6, this.height - pad - 24, rightW - 12, 18).build();

        this.viewport = new ViewportWidget(pad + 4, pad + 26, leftW - 8, this.height - pad * 2 - 72);

        this.addRenderableWidget(this.lightToggleBtn);
        this.addRenderableWidget(this.laserToggleBtn);
        this.addRenderableWidget(this.fullBtn);
        this.addRenderableWidget(this.backBtn);
        this.addRenderableWidget(this.viewport);
        refreshStyleButtons();
        updateLayoutVis();
    }

    private void rebuildLayout() {
        int pad = 10, leftW = getLeftW(), bw = (leftW - 18) / 2;
        this.lightToggleBtn.setPosition(pad + 6, this.height - pad - 42);
        this.lightToggleBtn.setWidth(bw);
        this.laserToggleBtn.setPosition(pad + 12 + bw, this.height - pad - 42);
        this.laserToggleBtn.setWidth(bw);
        this.fullBtn.setPosition(pad + leftW - 24, pad + 4);
        this.viewport.setWidth(leftW - 8);
        updateLayoutVis();
    }

    private void updateLayoutVis() {
        boolean showRight = !fullscreen;
        tabBodyBtn.visible = tabFxBtn.visible = backBtn.visible = showRight;
        for (Button b : styleButtons) b.visible = showRight;
        palettes[0].visible = palettes[1].visible = hexInputs[0].visible = hexInputs[1].visible = showRight && (activeTab == 0);
        palettes[2].visible = palettes[3].visible = hexInputs[2].visible = hexInputs[3].visible = showRight && (activeTab == 1);
        tabBodyBtn.active = (activeTab != 0);
        tabFxBtn.active = (activeTab != 1);
    }

    private void refreshStyleButtons() {
        for (int i = 0; i < STYLES.length; i++) {
            styleButtons[i].active = !STYLES[i].equalsIgnoreCase(FpvConfig.INSTANCE.droneVisualStyle);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int pad = 10, rightW = Math.min(205, Math.max(175, this.width / 3));
        int rightX = this.width - rightW - pad, leftW = getLeftW(), boxH = this.height - pad * 2;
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
        Component hTitle = Component.translatable(
            fullscreen ? "gui.fpvfreecam.preview_header.fullscreen" : "config.fpvfreecam.preview_header"
        );
        Component hHint = Component.translatable("gui.fpvfreecam.preview_hint", String.format("%.1f", smoothZoom));
        g.centeredText(this.font, hTitle, cx, pad + 8, 0xFFFFFFFF);
        g.centeredText(this.font, hHint, cx, pad + 19, 0xFF9AA4B8);

        float baseScale = Math.min(leftW * 0.22f, (boxH - 80) * 0.24f);
        float modelScale = baseScale * smoothZoom;
        int compY = Math.round(modelScale * 1.601f) - 203;
        g.enableScissor(pad + 2, pad + 26, pad + leftW - 2, this.height - pad - 46);
        DroneModel3D.renderGui3D(
            g, FpvConfig.INSTANCE.droneVisualStyle,
            pad + 18, pad + 30 + compY,
            pad + leftW + 10, pad + boxH - 46 + compY,
            modelScale, smoothZoom, smoothYaw, smoothPitch,
            getRgb(1), previewLight, getRgb(2), previewLaser, getRgb(3)
        );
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
            Component lblA = (activeTab == 0)
                ? Component.translatable("gui.fpvfreecam.nick_color_value", nick)
                : Component.translatable("gui.fpvfreecam.flashlight_color");
            Component lblB = (activeTab == 0)
                ? Component.translatable("config.fpvfreecam.drone_color_label")
                : Component.translatable("gui.fpvfreecam.laser_color");

            g.text(this.font, lblA, rightX + 6, pad + 28, 0xFF000000 | getRgb(slotA), false);
            g.fill(rightX + rightW - 22, pad + 82, rightX + rightW - 6, pad + 96, 0xFF000000 | getRgb(slotA));
            g.text(this.font, lblB, rightX + 6, pad + 108, 0xFF000000 | getRgb(slotB), false);
            g.fill(rightX + rightW - 22, pad + 162, rightX + rightW - 6, pad + 176, 0xFF000000 | getRgb(slotB));
            g.text(this.font, Component.translatable("gui.fpvfreecam.drone_model"), rightX + 6, pad + 178, 0xFFCCCCCC, false);
        }
    }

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

    private void drawPanel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xCC111319);
        g.fill(x, y, x + w, y + 1, 0xFF343B4A);
        g.fill(x, y + h - 1, x + w, y + h, 0xFF343B4A);
        g.fill(x, y, x + 1, y + h, 0xFF343B4A);
        g.fill(x + w - 1, y, x + w, y + h, 0xFF343B4A);
    }

    @Override
    public void onClose() {
        saveColors();
        FpvConfig.save();
        Minecraft.getInstance().setScreenAndShow(this.parent);
    }
}
