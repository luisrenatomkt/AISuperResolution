package com.aisuperres.core;

import com.aisuperres.AISuperResolutionMod;
import com.aisuperres.config.SRConfig;
import com.aisuperres.config.ScaleLevels;
import com.aisuperres.config.UpscaleMethod;
import com.aisuperres.render.ScaledFramebuffer;
import com.aisuperres.render.ShaderProgram;
import com.aisuperres.render.UpscaleRenderer;
import com.aisuperres.render.UpscaleShaders;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

/**
 * Orchestrates the whole pipeline (render thread only):
 *
 *  RenderTick START  -> decide this frame's scale, (re)allocate target, pick shader
 *  FogColors event   -> (inside EntityRenderer.renderWorldPass, right before the clear)
 *                       bind the low-res target + viewport  => world renders at low resolution
 *  RenderWorldLast   -> (lowest priority) rebind the main framebuffer, restore viewport and
 *                       draw the upscaled image; hand, HUD and GUI then render natively
 */
public final class SuperResolutionManager {

    public enum Status { OFF, ACTIVE, BYPASS, PAUSED }

    private static final int GUARD_FRAMES = 180;
    private static final int COMPAT_CHECK_INTERVAL = 30;

    private static final ScaledFramebuffer TARGET = new ScaledFramebuffer();
    private static final DynamicResolutionController DRS = new DynamicResolutionController();

    private static boolean initialized;
    private static int seenRevision = -1;
    private static boolean frameActive;
    private static boolean capturing;
    private static boolean drsActive;
    private static boolean compatChecked;
    private static String compatReason;
    private static String latchedReason;
    private static String pausedReasonKey;
    private static Status status = Status.OFF;
    private static boolean warnedIncomplete;

    private static ShaderProgram frameProgram;
    private static boolean usingFallbackPath;
    private static float frameSharp;
    private static float lodBias;
    private static int internalW;
    private static int internalH;
    private static int outputW;
    private static int outputH;
    private static int percent = 100;

    private static long frameCounter;
    private static long fpsWindowStart;
    private static int fpsFrames;
    private static float displayFps;

    private static int guardFrames;
    private static int glErrorFrames;

    private SuperResolutionManager() {
    }

    // ------------------------------------------------------------------ public queries

    public static Status getStatus() { return status; }
    public static String getPausedReasonKey() { return pausedReasonKey; }
    public static int getPercent() { return percent; }
    public static int getInternalWidth() { return internalW; }
    public static int getInternalHeight() { return internalH; }
    public static int getOutputWidth() { return outputW; }
    public static int getOutputHeight() { return outputH; }
    public static float getDisplayFps() { return displayFps; }
    /** True when the GLSL path is not in use (sharpening / bicubic unavailable). */
    public static boolean isFallbackPath() { return usingFallbackPath; }

    // ------------------------------------------------------------------ frame start

    public static void onFrameStart(Minecraft mc) {
        final long now = System.nanoTime();
        frameCounter++;
        trackFps(now);
        try {
            if (capturing) {
                finishCapture(mc, true); // leftover from a previous frame: resolve it now
            }
            frameActive = false;
            prepareFrame(mc, now);
        } catch (Throwable t) {
            fail(mc, t, "aisr.reason.error");
        }
    }

    private static void trackFps(long now) {
        if (fpsWindowStart == 0) {
            fpsWindowStart = now;
            return;
        }
        fpsFrames++;
        long el = now - fpsWindowStart;
        if (el >= 500000000L) {
            displayFps = fpsFrames * 1.0e9f / el;
            fpsFrames = 0;
            fpsWindowStart = now;
        }
    }

    private static void prepareFrame(Minecraft mc, long now) {
        if (!initialized) {
            initialized = true;
            GpuCapabilities.detect();
        }
        if (SRConfig.revision != seenRevision) {
            seenRevision = SRConfig.revision;
            latchedReason = null;
            compatChecked = false;
            glErrorFrames = 0;
            guardFrames = GUARD_FRAMES;
        }

        if (!SRConfig.enabled) {
            release(mc, true);
            drsActive = false;
            status = Status.OFF;
            return;
        }
        if (latchedReason != null) {
            release(mc, true);
            status = Status.PAUSED;
            pausedReasonKey = latchedReason;
            return;
        }
        if (mc.theWorld == null) {
            release(mc, false);
            DRS.pause();
            status = Status.OFF;
            return;
        }

        outputW = mc.displayWidth;
        outputH = mc.displayHeight;
        if (outputW < 16 || outputH < 16) {
            return; // minimized window
        }

        if (!compatChecked || frameCounter % COMPAT_CHECK_INTERVAL == 0) {
            compatChecked = true;
            String reason = CompatibilityChecker.evaluate(mc);
            if (reason != null && !reason.equals(compatReason)) {
                AISuperResolutionMod.LOGGER.warn("Super Resolution paused: {}", reason);
            }
            compatReason = reason;
        }
        if (compatReason != null) {
            release(mc, true);
            status = Status.PAUSED;
            pausedReasonKey = compatReason;
            return;
        }

        // ---- choose the scale for this frame
        int minIdx = ScaleLevels.indexOf(SRConfig.minScalePercent);
        int maxIdx = ScaleLevels.indexOf(SRConfig.maxScalePercent);
        if (minIdx > maxIdx) {
            int t = minIdx;
            minIdx = maxIdx;
            maxIdx = t;
        }
        int idx;
        if (SRConfig.dynamicEnabled) {
            if (!drsActive) {
                drsActive = true;
                int start = ScaleLevels.indexOf(SRConfig.scalePercent);
                DRS.reset(Math.max(minIdx, Math.min(maxIdx, start)));
            }
            idx = DRS.update(now, Display.isActive(), minIdx, maxIdx, SRConfig.targetFps,
                    SRConfig.adjustIntervalMs * 1000000L);
        } else {
            drsActive = false;
            idx = ScaleLevels.indexOf(SRConfig.scalePercent);
        }
        percent = ScaleLevels.PERCENTS[idx];

        if (percent >= 100) {
            // vanilla rendering, zero overhead. With dynamic resolution the target stays allocated
            // so stepping back down does not cause a reallocation hitch.
            if (!SRConfig.dynamicEnabled) {
                release(mc, true);
            }
            internalW = outputW;
            internalH = outputH;
            status = Status.BYPASS;
            return;
        }

        internalW = Math.max(8, (int) (outputW * percent / 100.0f + 0.5f));
        internalH = Math.max(8, (int) (outputH * percent / 100.0f + 0.5f));
        int allocW = internalW;
        int allocH = internalH;
        if (SRConfig.dynamicEnabled) {
            int mp = ScaleLevels.PERCENTS[maxIdx];
            allocW = Math.max(internalW, (int) (outputW * mp / 100.0f + 0.5f));
            allocH = Math.max(internalH, (int) (outputH * mp / 100.0f + 0.5f));
        }
        if (allocW > GpuCapabilities.maxTextureSize || allocH > GpuCapabilities.maxTextureSize) {
            latch(mc, "aisr.reason.size");
            return;
        }
        boolean wasAllocated = TARGET.isAllocated();
        if (!TARGET.ensure(mc, allocW, allocH)) {
            latch(mc, "aisr.reason.fbo");
            return;
        }
        if (!wasAllocated || TARGET.getAllocW() != allocW) {
            guardFrames = GUARD_FRAMES;
        }

        boolean bicubic = SRConfig.method == UpscaleMethod.BICUBIC;
        boolean sharpen = SRConfig.sharpness > 0;
        boolean preserve = SRConfig.ultraQuality && (bicubic || sharpen);
        frameProgram = GpuCapabilities.shadersSupported ? UpscaleShaders.get(bicubic, sharpen, preserve) : null;
        usingFallbackPath = frameProgram == null;
        frameSharp = SRConfig.sharpness / 100.0f;

        lodBias = 0.0f;
        if (SRConfig.ultraQuality && GpuCapabilities.lodBiasSupported) {
            // partial compensation (50%) of the theoretical bias log2(scale): sharper textures
            // without introducing strong shimmer in a purely spatial reconstruction
            double log2 = Math.log(percent / 100.0) / Math.log(2.0);
            lodBias = (float) Math.max(-1.0, 0.5 * log2);
        }

        frameActive = true;
        status = Status.ACTIVE;
    }

    // ------------------------------------------------------------------ world pass hooks

    /** Called from EntityViewRenderEvent.FogColors: after the full viewport is set, before the clear. */
    public static void onWorldPassBegin(Minecraft mc) {
        if (!frameActive || capturing) {
            return;
        }
        try {
            TARGET.begin(internalW, internalH);
            if (lodBias != 0.0f) {
                applyLodBias(lodBias);
            }
            capturing = true;
        } catch (Throwable t) {
            fail(mc, t, "aisr.reason.error");
        }
    }

    /** Called from RenderWorldLastEvent (lowest priority) or by the safety guards. */
    public static void onWorldPassEnd(Minecraft mc) {
        finishCapture(mc, false);
    }

    /** Safety net: never let the GUI be drawn into the low resolution target. */
    public static void guardNotCapturing(Minecraft mc) {
        if (capturing) {
            finishCapture(mc, true);
        }
    }

    private static void finishCapture(Minecraft mc, boolean incomplete) {
        if (!capturing) {
            return;
        }
        capturing = false;
        try {
            TARGET.end();
            if (lodBias != 0.0f) {
                applyLodBias(0.0f);
            }
            if (guardFrames > 0) {
                int bound = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
                if (bound != TARGET.getFboId()) {
                    AISuperResolutionMod.LOGGER.warn("Another mod changed the framebuffer binding during the world pass (bound={}, expected={})",
                            bound, TARGET.getFboId());
                    latch(mc, "aisr.reason.conflict");
                    return;
                }
                GL11.glGetError(); // drain pending errors from other code
            }
            mc.getFramebuffer().bindFramebuffer(true); // main FBO + full viewport
            UpscaleRenderer.draw(TARGET, frameProgram, outputW, outputH, frameSharp);
            if (guardFrames > 0) {
                guardFrames--;
                int err = GL11.glGetError();
                if (err != GL11.GL_NO_ERROR) {
                    glErrorFrames++;
                    AISuperResolutionMod.LOGGER.warn("OpenGL error 0x{} after the upscale pass", Integer.toHexString(err));
                    if (glErrorFrames >= 3) {
                        latch(mc, "aisr.reason.glerror");
                    }
                }
            }
            if (incomplete && !warnedIncomplete) {
                warnedIncomplete = true;
                AISuperResolutionMod.LOGGER.warn("RenderWorldLastEvent did not resolve the frame in time; resolved by a safety guard.");
            }
        } catch (Throwable t) {
            fail(mc, t, "aisr.reason.error");
        }
    }

    // ------------------------------------------------------------------ helpers

    private static void applyLodBias(float bias) {
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        GL11.glTexEnvf(GL14.GL_TEXTURE_FILTER_CONTROL, GL14.GL_TEXTURE_LOD_BIAS, bias);
    }

    private static void release(Minecraft mc, boolean withPrograms) {
        if (TARGET.isAllocated()) {
            TARGET.delete(mc);
        }
        frameProgram = null;
        if (withPrograms) {
            UpscaleShaders.deleteAll();
        }
    }

    private static void fail(Minecraft mc, Throwable t, String reasonKey) {
        AISuperResolutionMod.LOGGER.error("Super Resolution disabled due to an error (" + reasonKey + ")", t);
        latch(mc, reasonKey);
    }

    /** Disables the system until the user changes a setting, restoring a safe GL state. */
    private static void latch(Minecraft mc, String reasonKey) {
        latchedReason = reasonKey;
        pausedReasonKey = reasonKey;
        status = Status.PAUSED;
        frameActive = false;
        capturing = false;
        try {
            TARGET.end();
            applyLodBias(0.0f);
            GL20.glUseProgram(0);
            mc.getFramebuffer().bindFramebuffer(true);
        } catch (Throwable ignored) {
        }
        try {
            release(mc, true);
        } catch (Throwable ignored) {
        }
    }
}
