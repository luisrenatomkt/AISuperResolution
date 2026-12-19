package com.aisuperres.config;

public enum UpscaleMethod {
    BILINEAR("aisr.method.bilinear"),
    BICUBIC("aisr.method.bicubic");

    public final String langKey;

    UpscaleMethod(String langKey) {
        this.langKey = langKey;
    }

    public UpscaleMethod next() {
        UpscaleMethod[] v = values();
        return v[(ordinal() + 1) % v.length];
    }

    public static UpscaleMethod fromName(String name) {
        if (name != null) {
            for (UpscaleMethod m : values()) {
                if (m.name().equalsIgnoreCase(name.trim())) {
                    return m;
                }
            }
        }
        return BILINEAR;
    }
}
