package com.aisuperres.gui;

import com.aisuperres.config.SRConfig;
import com.aisuperres.config.ScaleLevels;
import com.aisuperres.core.GpuCapabilities;
import com.aisuperres.core.SuperResolutionManager;
import com.aisuperres.hud.OverlayRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

/** Settings screen reachable from Mods -> Minecraft AI Super Resolution -> Config. */
public class SRConfigScreen extends GuiScreen {

    private static final int ID_ENABLE = 1;
    private static final int ID_SCALE = 2;
    private static final int ID_METHOD = 3;
    private static final int ID_UQP = 5;
    private static final int ID_DYN = 6;
    private static final int ID_MIN = 8;
    private static final int ID_MAX = 9;
    private static final int ID_SHOWRES = 10;
    private static final int ID_SHOWPERF = 11;
    private static final int ID_RESET = 12;
    private static final int ID_DONE = 13;
    private static final int ID_SHARP = 4;
    private static final int ID_TARGET = 7;

    private final GuiScreen parent;
    private GuiButton bEnable, bScale, bMethod, bUqp, bDyn, bMin, bMax, bShowRes, bShowPerf;
    private SliderButton sSharp, sTarget;

    public SRConfigScreen(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        this.buttonList.clear();
        int left = this.width / 2 - 155;
        int right = this.width / 2 + 5;
        int y = 36;
        final int step = 24;

        bEnable = add(new GuiButton(ID_ENABLE, left, y, 150, 20, ""));
        bScale = add(new GuiButton(ID_SCALE, right, y, 150, 20, ""));
        y += step;
        bMethod = add(new GuiButton(ID_METHOD, left, y, 150, 20, ""));
        sSharp = new SliderButton(ID_SHARP, right, y, 150, 20, 0, 100, 5, SRConfig.sharpness,
                new SliderButton.Formatter() {
                    @Override
                    public String format(int v) {
                        return I18n.format("aisr.gui.sharpness") + ": " + (v == 0 ? I18n.format("options.off") : v + "%");
                    }
                },
                new SliderButton.Listener() {
                    @Override
                    public void onChanged(int v) {
                        SRConfig.sharpness = v;
                        SRConfig.changed();
                    }
                });
        add(sSharp);
        y += step;
        bUqp = add(new GuiButton(ID_UQP, left, y, 150, 20, ""));
        bDyn = add(new GuiButton(ID_DYN, right, y, 150, 20, ""));
        y += step;
        sTarget = new SliderButton(ID_TARGET, left, y, 150, 20, 20, 360, 5, SRConfig.targetFps,
                new SliderButton.Formatter() {
                    @Override
                    public String format(int v) {
                        return I18n.format("aisr.gui.target") + ": " + v;
                    }
                },
                new SliderButton.Listener() {
                    @Override
                    public void onChanged(int v) {
                        SRConfig.targetFps = v;
                        SRConfig.changed();
                    }
                });
        add(sTarget);
        bMin = add(new GuiButton(ID_MIN, right, y, 150, 20, ""));
        y += step;
        bMax = add(new GuiButton(ID_MAX, left, y, 150, 20, ""));
        bShowRes = add(new GuiButton(ID_SHOWRES, right, y, 150, 20, ""));
        y += step;
        bShowPerf = add(new GuiButton(ID_SHOWPERF, left, y, 150, 20, ""));
        add(new GuiButton(ID_RESET, right, y, 150, 20, I18n.format("aisr.gui.reset")));
        y += step;
        int infoTop = y + 2;
        int doneY = Math.max(infoTop + 36, this.height - 28);
        add(new GuiButton(ID_DONE, this.width / 2 - 100, doneY, 200, 20, I18n.format("aisr.gui.done")));
        refresh();
    }

    private <T extends GuiButton> T add(T b) {
        this.buttonList.add(b);
        return b;
    }

    private static String onOff(String key, boolean v) {
        return I18n.format(key) + ": " + I18n.format(v ? "options.on" : "options.off");
    }

    private void refresh() {
        bEnable.displayString = onOff("aisr.gui.enable", SRConfig.enabled);
        bScale.displayString = I18n.format("aisr.gui.scale") + ": " + SRConfig.scalePercent + "%";
        bMethod.displayString = I18n.format("aisr.gui.method") + ": " + I18n.format(SRConfig.method.langKey);
        bUqp.displayString = onOff("aisr.gui.uqp", SRConfig.ultraQuality);
        bDyn.displayString = onOff("aisr.gui.dynamic", SRConfig.dynamicEnabled);
        bMin.displayString = I18n.format("aisr.gui.min") + ": " + SRConfig.minScalePercent + "%";
        bMax.displayString = I18n.format("aisr.gui.max") + ": " + SRConfig.maxScalePercent + "%";
        bShowRes.displayString = onOff("aisr.gui.showres", SRConfig.showInternalResolution);
        bShowPerf.displayString = onOff("aisr.gui.showperf", SRConfig.showPerformanceInfo);
        boolean dyn = SRConfig.dynamicEnabled;
        sTarget.enabled = dyn;
        bMin.enabled = dyn;
        bMax.enabled = dyn;
    }

    @Override
    protected void actionPerformed(GuiButton b) {
        switch (b.id) {
            case ID_ENABLE:
                SRConfig.enabled = !SRConfig.enabled;
                break;
            case ID_SCALE:
                SRConfig.scalePercent = ScaleLevels.next(SRConfig.scalePercent);
                break;
            case ID_METHOD:
                SRConfig.method = SRConfig.method.next();
                break;
            case ID_UQP:
                SRConfig.ultraQuality = !SRConfig.ultraQuality;
                break;
            case ID_DYN:
                SRConfig.dynamicEnabled = !SRConfig.dynamicEnabled;
                break;
            case ID_MIN: {
                int i = ScaleLevels.indexOf(SRConfig.minScalePercent) + 1;
                if (i > ScaleLevels.indexOf(SRConfig.maxScalePercent)) {
                    i = 0;
                }
                SRConfig.minScalePercent = ScaleLevels.PERCENTS[i];
                break;
            }
            case ID_MAX: {
                int i = ScaleLevels.indexOf(SRConfig.maxScalePercent) + 1;
                if (i >= ScaleLevels.PERCENTS.length) {
                    i = ScaleLevels.indexOf(SRConfig.minScalePercent);
                }
                SRConfig.maxScalePercent = ScaleLevels.PERCENTS[i];
                break;
            }
            case ID_SHOWRES:
                SRConfig.showInternalResolution = !SRConfig.showInternalResolution;
                break;
            case ID_SHOWPERF:
                SRConfig.showPerformanceInfo = !SRConfig.showPerformanceInfo;
                break;
            case ID_RESET:
                SRConfig.resetToDefaults();
                initGui();
                return;
            case ID_DONE:
                this.mc.displayGuiScreen(parent);
                return;
            default:
                return;
        }
        SRConfig.changed();
        refresh();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.drawDefaultBackground();
        this.drawCenteredString(this.fontRendererObj, I18n.format("aisr.gui.title"), this.width / 2, 14, 0xFFFFFF);
        super.drawScreen(mouseX, mouseY, partialTicks);

        int y = 36 + 6 * 24 + 4;
        this.drawCenteredString(this.fontRendererObj,
                I18n.format("aisr.gui.status", OverlayRenderer.statusText(SuperResolutionManager.getStatus())),
                this.width / 2, y, 0xCCCCCC);
        y += 11;
        this.drawCenteredString(this.fontRendererObj,
                I18n.format("aisr.gui.gpu", GpuCapabilities.renderer, GpuCapabilities.glVersion,
                        I18n.format(GpuCapabilities.shadersSupported ? "aisr.gui.glsl.ok" : "aisr.gui.glsl.no")),
                this.width / 2, y, 0x999999);
        y += 11;
        if (SuperResolutionManager.getStatus() == SuperResolutionManager.Status.ACTIVE) {
            this.drawCenteredString(this.fontRendererObj,
                    I18n.format("aisr.overlay.internal", SuperResolutionManager.getInternalWidth(),
                            SuperResolutionManager.getInternalHeight()) + " -> "
                            + SuperResolutionManager.getOutputWidth() + "x" + SuperResolutionManager.getOutputHeight(),
                    this.width / 2, y, 0x999999);
        }
    }

    @Override
    public void onGuiClosed() {
        SRConfig.save();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
