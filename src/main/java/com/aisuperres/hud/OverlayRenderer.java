package com.aisuperres.hud;

import com.aisuperres.config.SRConfig;
import com.aisuperres.core.SuperResolutionManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.resources.I18n;

/** Optional on-screen information. Text is rebuilt only a few times per second. */
public final class OverlayRenderer {

    private static final String[] LINES = new String[8];
    private static int lineCount;
    private static long lastBuild;

    private OverlayRenderer() {
    }

    public static void render(Minecraft mc) {
        boolean perf = SRConfig.showPerformanceInfo;
        boolean res = SRConfig.showInternalResolution;
        if ((!perf && !res) || mc.gameSettings.showDebugInfo || mc.fontRendererObj == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastBuild > 250L) {
            lastBuild = now;
            build(perf, res);
        }
        FontRenderer fr = mc.fontRendererObj;
        int y = 4;
        for (int i = 0; i < lineCount; i++) {
            fr.drawStringWithShadow(LINES[i], 4, y, 0xFFFFFF);
            y += 10;
        }
    }

    private static void add(String s) {
        if (lineCount < LINES.length) {
            LINES[lineCount++] = s;
        }
    }

    private static void build(boolean perf, boolean res) {
        lineCount = 0;
        SuperResolutionManager.Status st = SuperResolutionManager.getStatus();
        int p = SuperResolutionManager.getPercent();
        int iw = SuperResolutionManager.getInternalWidth();
        int ih = SuperResolutionManager.getInternalHeight();
        int ow = SuperResolutionManager.getOutputWidth();
        int oh = SuperResolutionManager.getOutputHeight();

        if (perf) {
            add(I18n.format("aisr.overlay.fps", Math.round(SuperResolutionManager.getDisplayFps())));
            if (st == SuperResolutionManager.Status.ACTIVE || st == SuperResolutionManager.Status.BYPASS) {
                add(I18n.format("aisr.overlay.internal", iw, ih));
                add(I18n.format("aisr.overlay.output", ow, oh));
                add(I18n.format("aisr.overlay.scale", p));
                add(I18n.format("aisr.overlay.method", methodText()));
                add(SRConfig.dynamicEnabled
                        ? I18n.format("aisr.overlay.dynamic.on", SRConfig.targetFps)
                        : I18n.format("aisr.overlay.dynamic.off"));
            }
            add(statusText(st));
        } else if (res) {
            if (st == SuperResolutionManager.Status.ACTIVE) {
                add(I18n.format("aisr.overlay.internal.short", iw, ih, p));
            } else {
                add(statusText(st));
            }
        }
    }

    public static String statusText(SuperResolutionManager.Status st) {
        switch (st) {
            case ACTIVE:
                return I18n.format("aisr.status.active");
            case BYPASS:
                return I18n.format("aisr.status.bypass");
            case PAUSED:
                String key = SuperResolutionManager.getPausedReasonKey();
                return I18n.format("aisr.status.paused", key == null ? "?" : I18n.format(key));
            default:
                return I18n.format("aisr.status.off");
        }
    }

    private static String methodText() {
        StringBuilder sb = new StringBuilder();
        if (SuperResolutionManager.isFallbackPath()) {
            sb.append(I18n.format("aisr.method.fallback"));
            return sb.toString();
        }
        sb.append(I18n.format(SRConfig.method.langKey));
        if (SRConfig.sharpness > 0) {
            sb.append(" + ").append(I18n.format("aisr.overlay.sharp", SRConfig.sharpness));
        }
        if (SRConfig.ultraQuality) {
            sb.append(" + UQP");
        }
        return sb.toString();
    }
}
