package com.aisuperres.render;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;

/**
 * Draws the low resolution image over the whole currently bound framebuffer.
 * Only raw GL calls are used inside glPushAttrib/glPopAttrib so Minecraft's GlStateManager
 * cache stays valid and the previous state is restored exactly.
 */
public final class UpscaleRenderer {

    private static final int ATTRIB_MASK = GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
            | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_POLYGON_BIT;

    private UpscaleRenderer() {
    }

    public static void draw(ScaledFramebuffer sf, ShaderProgram prog, int outW, int outH, float sharp) {
        final int aw = sf.getAllocW();
        final int ah = sf.getAllocH();
        final int uw = sf.getUsedW();
        final int uh = sf.getUsedH();

        GL11.glPushAttrib(ATTRIB_MASK);
        try {
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
            GL11.glColorMask(true, true, true, true);
            GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, sf.getTextureId());

            if (prog != null) {
                try {
                    prog.bind();
                    prog.setUniforms(uw, uh, aw, ah, outW, outH, sharp);
                    GL11.glBegin(GL11.GL_QUADS);
                    GL11.glTexCoord2f(0f, 0f);
                    GL11.glVertex2f(-1f, -1f);
                    GL11.glTexCoord2f(1f, 0f);
                    GL11.glVertex2f(1f, -1f);
                    GL11.glTexCoord2f(1f, 1f);
                    GL11.glVertex2f(1f, 1f);
                    GL11.glTexCoord2f(0f, 1f);
                    GL11.glVertex2f(-1f, 1f);
                    GL11.glEnd();
                } finally {
                    GL20.glUseProgram(0);
                }
            } else {
                drawFixedFunction(aw, ah, uw, uh);
            }
        } finally {
            GL11.glPopAttrib();
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
        }
    }

    /** Fallback for GPUs without GLSL: hardware bilinear filtering, no sharpening. */
    private static void drawFixedFunction(int aw, int ah, int uw, int uh) {
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);

        float u0 = 0.5f / aw;
        float v0 = 0.5f / ah;
        float u1 = (uw - 0.5f) / aw;
        float v1 = (uh - 0.5f) / ah;

        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        try {
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(u0, v0);
            GL11.glVertex2f(-1f, -1f);
            GL11.glTexCoord2f(u1, v0);
            GL11.glVertex2f(1f, -1f);
            GL11.glTexCoord2f(u1, v1);
            GL11.glVertex2f(1f, 1f);
            GL11.glTexCoord2f(u0, v1);
            GL11.glVertex2f(-1f, 1f);
            GL11.glEnd();
        } finally {
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopMatrix();
        }
    }
}
