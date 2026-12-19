package com.aisuperres.render;

import com.aisuperres.AISuperResolutionMod;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.Charset;

/** Lazily compiled shader variants (bilinear/bicubic x sharpen x preserve). */
public final class UpscaleShaders {

    private static final ShaderProgram[] PROGRAMS = new ShaderProgram[8];
    private static final boolean[] FAILED = new boolean[8];
    private static boolean sourcesTried;
    private static String vertexSrc;
    private static String fragmentSrc;
    private static boolean anyProgram;

    private UpscaleShaders() {
    }

    /** @return the program for the requested features (falling back to bilinear), or null. */
    public static ShaderProgram get(boolean bicubic, boolean sharpen, boolean preserve) {
        if (!loadSources()) {
            return null;
        }
        if (!bicubic && !sharpen) {
            preserve = false;
        }
        ShaderProgram p = obtain(key(bicubic, sharpen, preserve));
        if (p == null && bicubic) {
            p = obtain(key(false, sharpen, sharpen && preserve));
        }
        return p;
    }

    private static int key(boolean bicubic, boolean sharpen, boolean preserve) {
        return (bicubic ? 1 : 0) | (sharpen ? 2 : 0) | (preserve ? 4 : 0);
    }

    private static ShaderProgram obtain(int key) {
        if (PROGRAMS[key] != null) {
            return PROGRAMS[key];
        }
        if (FAILED[key]) {
            return null;
        }
        try {
            StringBuilder header = new StringBuilder("#version 120\n");
            if ((key & 1) != 0) {
                header.append("#define BICUBIC\n");
            }
            if ((key & 2) != 0) {
                header.append("#define SHARPEN\n");
            }
            if ((key & 4) != 0) {
                header.append("#define PRESERVE\n");
            }
            PROGRAMS[key] = ShaderProgram.build(vertexSrc, header + fragmentSrc);
            anyProgram = true;
            AISuperResolutionMod.LOGGER.info("Compiled upscale shader variant {}", key);
            return PROGRAMS[key];
        } catch (Throwable t) {
            FAILED[key] = true;
            AISuperResolutionMod.LOGGER.error("Upscale shader variant " + key + " failed, falling back", t);
            return null;
        }
    }

    private static boolean loadSources() {
        if (!sourcesTried) {
            sourcesTried = true;
            try {
                vertexSrc = read("/assets/aisuperres/shaders/upscale.vsh");
                fragmentSrc = read("/assets/aisuperres/shaders/upscale.fsh");
            } catch (Throwable t) {
                vertexSrc = null;
                fragmentSrc = null;
                AISuperResolutionMod.LOGGER.error("Could not read the shader sources", t);
            }
        }
        return vertexSrc != null && fragmentSrc != null;
    }

    private static String read(String path) throws Exception {
        InputStream in = UpscaleShaders.class.getResourceAsStream(path);
        if (in == null) {
            throw new IllegalStateException("Missing resource " + path);
        }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), Charset.forName("UTF-8"));
        } finally {
            in.close();
        }
    }

    public static void deleteAll() {
        if (!anyProgram) {
            return;
        }
        for (int i = 0; i < PROGRAMS.length; i++) {
            if (PROGRAMS[i] != null) {
                PROGRAMS[i].delete();
                PROGRAMS[i] = null;
            }
        }
        anyProgram = false;
    }
}
