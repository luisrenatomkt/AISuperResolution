package com.aisuperres.render;

import com.aisuperres.AISuperResolutionMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.lang.reflect.Method;

/**
 * Owns the low resolution render target. The framebuffer is only (re)created when the
 * required allocation size changes; with dynamic resolution the allocation is made at the
 * maximum scale and the world is rendered into a sub-rectangle (viewport + scissor).
 */
public final class ScaledFramebuffer {

    private static Method M_IS_STENCIL;
    private static Method M_ENABLE_STENCIL;

    static {
        try {
            M_IS_STENCIL = Framebuffer.class.getMethod("isStencilEnabled");
            M_ENABLE_STENCIL = Framebuffer.class.getMethod("enableStencil");
        } catch (Throwable t) {
            M_IS_STENCIL = null;
            M_ENABLE_STENCIL = null;
        }
    }

    private Framebuffer fbo;
    private int allocW;
    private int allocH;
    private int usedW;
    private int usedH;
    private boolean scissorActive;

    public boolean isAllocated() {
        return fbo != null;
    }

    public int getAllocW() {
        return allocW;
    }

    public int getAllocH() {
        return allocH;
    }

    public int getUsedW() {
        return usedW;
    }

    public int getUsedH() {
        return usedH;
    }

    public int getFboId() {
        return fbo == null ? -1 : fbo.framebufferObject;
    }

    public int getTextureId() {
        return fbo == null ? 0 : fbo.framebufferTexture;
    }

    /** @return false if the framebuffer could not be created (resources are released). */
    public boolean ensure(Minecraft mc, int w, int h) {
        if (fbo != null && allocW == w && allocH == h) {
            return true;
        }
        try {
            if (fbo == null) {
                fbo = new Framebuffer(16, 16, true);
            }
            fbo.createBindFramebuffer(w, h);
            allocW = w;
            allocH = h;
            applyStencil(mc);
            fbo.setFramebufferFilter(GL11.GL_LINEAR);
            fbo.bindFramebufferTexture();
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            fbo.unbindFramebufferTexture();
            AISuperResolutionMod.LOGGER.info("Internal framebuffer allocated: {}x{}", w, h);
            return true;
        } catch (Throwable t) {
            AISuperResolutionMod.LOGGER.error("Failed to create the internal framebuffer " + w + "x" + h, t);
            delete(mc);
            return false;
        } finally {
            mc.getFramebuffer().bindFramebuffer(true);
        }
    }

    private void applyStencil(Minecraft mc) {
        try {
            if (M_IS_STENCIL != null && M_ENABLE_STENCIL != null) {
                boolean mainStencil = Boolean.TRUE.equals(M_IS_STENCIL.invoke(mc.getFramebuffer()));
                boolean ours = Boolean.TRUE.equals(M_IS_STENCIL.invoke(fbo));
                if (mainStencil && !ours) {
                    M_ENABLE_STENCIL.invoke(fbo);
                }
            }
        } catch (Throwable t) {
            AISuperResolutionMod.LOGGER.warn("Could not mirror stencil support", t);
        }
    }

    /** Binds the target and sets viewport (and scissor, if only a sub-rectangle is used). */
    public void begin(int w, int h) {
        usedW = w;
        usedH = h;
        fbo.bindFramebuffer(false);
        GL11.glViewport(0, 0, w, h);
        if (w < allocW || h < allocH) {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(0, 0, w, h);
            scissorActive = true;
        }
    }

    public void end() {
        if (scissorActive) {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            scissorActive = false;
        }
    }

    /** Frees every GL object and re-binds the game's main framebuffer. */
    public void delete(Minecraft mc) {
        end();
        if (fbo != null) {
            try {
                fbo.deleteFramebuffer();
            } catch (Throwable t) {
                AISuperResolutionMod.LOGGER.warn("Error while deleting the internal framebuffer", t);
            }
            fbo = null;
            allocW = 0;
            allocH = 0;
            AISuperResolutionMod.LOGGER.info("Internal framebuffer released");
        }
        try {
            mc.getFramebuffer().bindFramebuffer(true);
        } catch (Throwable ignored) {
        }
    }
}
