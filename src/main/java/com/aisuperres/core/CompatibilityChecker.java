package com.aisuperres.core;

import com.aisuperres.AISuperResolutionMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.OpenGlHelper;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Detects configurations that conflict with replacing the world framebuffer
 * (OptiFine shaders, replaced renderers, anaglyph...). Returns a language key with the reason
 * or null when everything is fine.
 */
public final class CompatibilityChecker {

    private static final Object[] NO_ARGS = new Object[0];

    public static boolean optifinePresent;
    private static Method ofIsShaders;
    private static Field ofShaderPackLoaded;

    private CompatibilityChecker() {
    }

    /** Looks for OptiFine / shader mods through reflection (no hard dependency). */
    public static void detectMods() {
        try {
            Class<?> config = tryClass("Config");
            if (config != null) {
                try {
                    ofIsShaders = config.getMethod("isShaders");
                    optifinePresent = true;
                } catch (NoSuchMethodException ignored) {
                }
            }
            String[] shaderClasses = {"net.optifine.shaders.Shaders", "shadersmod.client.Shaders"};
            for (String name : shaderClasses) {
                Class<?> c = tryClass(name);
                if (c != null) {
                    optifinePresent = true;
                    try {
                        Field f = c.getField("shaderPackLoaded");
                        f.setAccessible(true);
                        ofShaderPackLoaded = f;
                        break;
                    } catch (NoSuchFieldException ignored) {
                    }
                }
            }
            if (tryClass("optifine.OptiFineClassTransformer") != null
                    || tryClass("optifine.OptiFineForgeTweaker") != null) {
                optifinePresent = true;
            }
        } catch (Throwable t) {
            AISuperResolutionMod.LOGGER.warn("Mod detection failed", t);
        }
        AISuperResolutionMod.LOGGER.info("OptiFine detected: {} (shader detection: {})",
                optifinePresent, ofIsShaders != null || ofShaderPackLoaded != null);
    }

    private static Class<?> tryClass(String name) {
        try {
            return Class.forName(name, false, CompatibilityChecker.class.getClassLoader());
        } catch (Throwable t) {
            return null;
        }
    }

    public static boolean optifineShadersActive() {
        try {
            if (ofIsShaders != null) {
                return Boolean.TRUE.equals(ofIsShaders.invoke(null, NO_ARGS));
            }
            if (ofShaderPackLoaded != null) {
                return ofShaderPackLoaded.getBoolean(null);
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** @return null if compatible, otherwise the language key describing the problem. */
    public static String evaluate(Minecraft mc) {
        if (!GpuCapabilities.fboSupported) {
            return "aisr.reason.nofbo";
        }
        if (!GpuCapabilities.npotSupported) {
            return "aisr.reason.npot";
        }
        if (!OpenGlHelper.isFramebufferEnabled()) {
            return "aisr.reason.fbodisabled";
        }
        if (mc.gameSettings.anaglyph) {
            return "aisr.reason.anaglyph";
        }
        if (mc.entityRenderer == null || mc.entityRenderer.getClass() != EntityRenderer.class) {
            return "aisr.reason.renderer";
        }
        if (optifinePresent && optifineShadersActive()) {
            return "aisr.reason.ofshaders";
        }
        return null;
    }
}
