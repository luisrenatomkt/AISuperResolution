package com.aisuperres.config;

import com.aisuperres.AISuperResolutionMod;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

import java.io.File;

/** Persistent settings (config/aisuperres.cfg). All values are read directly every frame. */
public final class SRConfig {

    private static final String CAT = "general";

    public static final boolean DEF_ENABLED = true;
    public static final int DEF_SCALE = 75;
    public static final UpscaleMethod DEF_METHOD = UpscaleMethod.BILINEAR;
    public static final int DEF_SHARPNESS = 25;
    public static final boolean DEF_ULTRA_QUALITY = true;
    public static final boolean DEF_DYNAMIC = false;
    public static final int DEF_TARGET_FPS = 60;
    public static final int DEF_MIN_SCALE = 50;
    public static final int DEF_MAX_SCALE = 100;
    public static final int DEF_INTERVAL_MS = 1000;
    public static final boolean DEF_SHOW_INTERNAL = false;
    public static final boolean DEF_SHOW_PERF = false;

    public static boolean enabled = DEF_ENABLED;
    public static int scalePercent = DEF_SCALE;
    public static UpscaleMethod method = DEF_METHOD;
    public static int sharpness = DEF_SHARPNESS;
    public static boolean ultraQuality = DEF_ULTRA_QUALITY;
    public static boolean dynamicEnabled = DEF_DYNAMIC;
    public static int targetFps = DEF_TARGET_FPS;
    public static int minScalePercent = DEF_MIN_SCALE;
    public static int maxScalePercent = DEF_MAX_SCALE;
    public static int adjustIntervalMs = DEF_INTERVAL_MS;
    public static boolean showInternalResolution = DEF_SHOW_INTERNAL;
    public static boolean showPerformanceInfo = DEF_SHOW_PERF;

    /** Incremented whenever a setting changes; the renderer uses it to re-validate its state. */
    public static int revision;

    private static Configuration cfg;
    private static Property pEnabled, pScale, pMethod, pSharp, pUltra, pDynamic, pTarget,
            pMin, pMax, pInterval, pShowInternal, pShowPerf;

    private SRConfig() {
    }

    public static void load(File file) {
        try {
            cfg = new Configuration(file);
            pEnabled = cfg.get(CAT, "enabled", DEF_ENABLED,
                    "Enable or disable the super resolution system.");
            pScale = cfg.get(CAT, "internalScalePercent", DEF_SCALE,
                    "Internal resolution scale in percent. Valid values: 40, 50, 60, 67, 75, 85, 100 (100 = vanilla rendering).");
            pMethod = cfg.get(CAT, "upscalingMethod", DEF_METHOD.name(),
                    "BILINEAR (default, fastest) or BICUBIC (sharper, slightly heavier).");
            pSharp = cfg.get(CAT, "sharpeningPercent", DEF_SHARPNESS,
                    "Sharpening intensity from 0 (off) to 100.");
            pUltra = cfg.get(CAT, "ultraQualityPreservation", DEF_ULTRA_QUALITY,
                    "Adaptive anti-halo sharpening, local range clamping and texture LOD compensation.");
            pDynamic = cfg.get(CAT, "dynamicResolution", DEF_DYNAMIC,
                    "Automatically adjust the internal resolution to reach the target FPS.");
            pTarget = cfg.get(CAT, "targetFps", DEF_TARGET_FPS,
                    "Target FPS used by dynamic resolution (20-360).");
            pMin = cfg.get(CAT, "minimumScalePercent", DEF_MIN_SCALE,
                    "Lowest internal scale dynamic resolution may use.");
            pMax = cfg.get(CAT, "maximumScalePercent", DEF_MAX_SCALE,
                    "Highest internal scale dynamic resolution may use.");
            pInterval = cfg.get(CAT, "adjustIntervalMs", DEF_INTERVAL_MS,
                    "Measurement interval (ms) used by dynamic resolution before each adjustment (250-10000).");
            pShowInternal = cfg.get(CAT, "showInternalResolution", DEF_SHOW_INTERNAL,
                    "Show the current internal resolution on screen.");
            pShowPerf = cfg.get(CAT, "showPerformanceInfo", DEF_SHOW_PERF,
                    "Show the performance overlay (FPS, resolutions, scale, method, dynamic status).");

            enabled = pEnabled.getBoolean(DEF_ENABLED);
            scalePercent = pScale.getInt(DEF_SCALE);
            method = UpscaleMethod.fromName(pMethod.getString());
            sharpness = pSharp.getInt(DEF_SHARPNESS);
            ultraQuality = pUltra.getBoolean(DEF_ULTRA_QUALITY);
            dynamicEnabled = pDynamic.getBoolean(DEF_DYNAMIC);
            targetFps = pTarget.getInt(DEF_TARGET_FPS);
            minScalePercent = pMin.getInt(DEF_MIN_SCALE);
            maxScalePercent = pMax.getInt(DEF_MAX_SCALE);
            adjustIntervalMs = pInterval.getInt(DEF_INTERVAL_MS);
            showInternalResolution = pShowInternal.getBoolean(DEF_SHOW_INTERNAL);
            showPerformanceInfo = pShowPerf.getBoolean(DEF_SHOW_PERF);
        } catch (Throwable t) {
            AISuperResolutionMod.LOGGER.error("Failed to read the configuration, using defaults", t);
            resetValues();
        }
        normalize();
        save();
    }

    public static void save() {
        if (cfg == null) {
            return;
        }
        try {
            normalize();
            pEnabled.set(enabled);
            pScale.set(scalePercent);
            pMethod.set(method.name());
            pSharp.set(sharpness);
            pUltra.set(ultraQuality);
            pDynamic.set(dynamicEnabled);
            pTarget.set(targetFps);
            pMin.set(minScalePercent);
            pMax.set(maxScalePercent);
            pInterval.set(adjustIntervalMs);
            pShowInternal.set(showInternalResolution);
            pShowPerf.set(showPerformanceInfo);
            cfg.save();
        } catch (Throwable t) {
            AISuperResolutionMod.LOGGER.error("Failed to save the configuration", t);
        }
    }

    public static void changed() {
        revision++;
    }

    public static void resetToDefaults() {
        resetValues();
        changed();
        save();
    }

    private static void resetValues() {
        enabled = DEF_ENABLED;
        scalePercent = DEF_SCALE;
        method = DEF_METHOD;
        sharpness = DEF_SHARPNESS;
        ultraQuality = DEF_ULTRA_QUALITY;
        dynamicEnabled = DEF_DYNAMIC;
        targetFps = DEF_TARGET_FPS;
        minScalePercent = DEF_MIN_SCALE;
        maxScalePercent = DEF_MAX_SCALE;
        adjustIntervalMs = DEF_INTERVAL_MS;
        showInternalResolution = DEF_SHOW_INTERNAL;
        showPerformanceInfo = DEF_SHOW_PERF;
    }

    private static void normalize() {
        scalePercent = ScaleLevels.snap(scalePercent);
        minScalePercent = ScaleLevels.snap(minScalePercent);
        maxScalePercent = ScaleLevels.snap(maxScalePercent);
        if (minScalePercent > maxScalePercent) {
            int t = minScalePercent;
            minScalePercent = maxScalePercent;
            maxScalePercent = t;
        }
        if (method == null) {
            method = DEF_METHOD;
        }
        sharpness = Math.max(0, Math.min(100, sharpness));
        targetFps = Math.max(20, Math.min(360, targetFps));
        adjustIntervalMs = Math.max(250, Math.min(10000, adjustIntervalMs));
    }
}
