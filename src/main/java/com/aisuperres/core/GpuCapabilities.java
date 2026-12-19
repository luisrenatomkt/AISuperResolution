package com.aisuperres.core;

import com.aisuperres.AISuperResolutionMod;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;

/** Startup detection of the OpenGL features the mod relies on (must run on the render thread). */
public final class GpuCapabilities {

    public static boolean detected;
    public static String glVersion = "?";
    public static String glslVersion = "n/a";
    public static String renderer = "?";
    public static String vendor = "?";
    public static int maxTextureSize = 2048;
    public static boolean fboSupported;
    public static boolean shadersSupported;
    public static boolean npotSupported;
    public static boolean lodBiasSupported;

    private GpuCapabilities() {
    }

    public static void detect() {
        if (detected) {
            return;
        }
        detected = true;
        try {
            ContextCapabilities c = GLContext.getCapabilities();
            glVersion = String.valueOf(GL11.glGetString(GL11.GL_VERSION));
            renderer = String.valueOf(GL11.glGetString(GL11.GL_RENDERER));
            vendor = String.valueOf(GL11.glGetString(GL11.GL_VENDOR));
            maxTextureSize = GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE);
            fboSupported = c.OpenGL30 || c.GL_ARB_framebuffer_object || c.GL_EXT_framebuffer_object;
            shadersSupported = c.OpenGL20;
            npotSupported = c.OpenGL20 || c.GL_ARB_texture_non_power_of_two;
            lodBiasSupported = c.OpenGL14;
            if (shadersSupported) {
                glslVersion = String.valueOf(GL11.glGetString(GL20.GL_SHADING_LANGUAGE_VERSION));
            }
            AISuperResolutionMod.LOGGER.info("GPU: {} / {} / OpenGL {} / GLSL {}", vendor, renderer, glVersion, glslVersion);
            AISuperResolutionMod.LOGGER.info("FBO={} Shaders(GL2.0)={} NPOT={} LODBias={} MaxTex={}",
                    fboSupported, shadersSupported, npotSupported, lodBiasSupported, maxTextureSize);
            if (!shadersSupported) {
                AISuperResolutionMod.LOGGER.warn("GLSL not available: using the fixed-function bilinear fallback (no sharpening / bicubic).");
            }
        } catch (Throwable t) {
            fboSupported = false;
            shadersSupported = false;
            AISuperResolutionMod.LOGGER.error("Could not query OpenGL capabilities", t);
        }
    }
}
