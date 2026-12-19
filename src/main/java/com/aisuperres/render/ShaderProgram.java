package com.aisuperres.render;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/** Thin wrapper around a linked GLSL program with cached uniform uploads. */
public final class ShaderProgram {

    private final int id;
    private final int uSrcSize;
    private final int uInvTexSize;
    private final int uStep;
    private final int uSharp;

    private float lSrcW = -1, lSrcH = -1, lInvW = -1, lInvH = -1, lStepX = -1, lStepY = -1, lSharp = -1;

    private ShaderProgram(int id) {
        this.id = id;
        this.uSrcSize = GL20.glGetUniformLocation(id, "uSrcSize");
        this.uInvTexSize = GL20.glGetUniformLocation(id, "uInvTexSize");
        this.uStep = GL20.glGetUniformLocation(id, "uStep");
        this.uSharp = GL20.glGetUniformLocation(id, "uSharp");
        int uTex = GL20.glGetUniformLocation(id, "uTex");
        GL20.glUseProgram(id);
        GL20.glUniform1i(uTex, 0);
        GL20.glUseProgram(0);
    }

    public static ShaderProgram build(String vertexSrc, String fragmentSrc) {
        int vs = 0;
        int fs = 0;
        int prog = 0;
        try {
            vs = compile(GL20.GL_VERTEX_SHADER, vertexSrc);
            fs = compile(GL20.GL_FRAGMENT_SHADER, fragmentSrc);
            prog = GL20.glCreateProgram();
            GL20.glAttachShader(prog, vs);
            GL20.glAttachShader(prog, fs);
            GL20.glLinkProgram(prog);
            if (GL20.glGetProgrami(prog, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
                throw new IllegalStateException("Shader link error: " + GL20.glGetProgramInfoLog(prog, 4096));
            }
            GL20.glDeleteShader(vs);
            GL20.glDeleteShader(fs);
            return new ShaderProgram(prog);
        } catch (RuntimeException e) {
            if (vs != 0) {
                GL20.glDeleteShader(vs);
            }
            if (fs != 0) {
                GL20.glDeleteShader(fs);
            }
            if (prog != 0) {
                GL20.glDeleteProgram(prog);
            }
            throw e;
        }
    }

    private static int compile(int type, String src) {
        int s = GL20.glCreateShader(type);
        GL20.glShaderSource(s, src);
        GL20.glCompileShader(s);
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(s, 4096);
            GL20.glDeleteShader(s);
            throw new IllegalStateException("Shader compile error: " + log);
        }
        return s;
    }

    public void bind() {
        GL20.glUseProgram(id);
    }

    public void setUniforms(int srcW, int srcH, int allocW, int allocH, int outW, int outH, float sharp) {
        float invW = 1.0f / allocW;
        float invH = 1.0f / allocH;
        float stepX = (float) srcW / (float) outW;
        float stepY = (float) srcH / (float) outH;
        if (uSrcSize >= 0 && (srcW != lSrcW || srcH != lSrcH)) {
            GL20.glUniform2f(uSrcSize, srcW, srcH);
            lSrcW = srcW;
            lSrcH = srcH;
        }
        if (uInvTexSize >= 0 && (invW != lInvW || invH != lInvH)) {
            GL20.glUniform2f(uInvTexSize, invW, invH);
            lInvW = invW;
            lInvH = invH;
        }
        if (uStep >= 0 && (stepX != lStepX || stepY != lStepY)) {
            GL20.glUniform2f(uStep, stepX, stepY);
            lStepX = stepX;
            lStepY = stepY;
        }
        if (uSharp >= 0 && sharp != lSharp) {
            GL20.glUniform1f(uSharp, sharp);
            lSharp = sharp;
        }
    }

    public void delete() {
        GL20.glDeleteProgram(id);
    }
}
