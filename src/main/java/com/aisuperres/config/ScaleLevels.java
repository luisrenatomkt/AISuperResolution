package com.aisuperres.config;

/** Internal resolution steps supported by the mod (percent of the output size per axis). */
public final class ScaleLevels {

    public static final int[] PERCENTS = {40, 50, 60, 67, 75, 85, 100};

    private ScaleLevels() {
    }

    /** Index of the step closest to the given percentage. */
    public static int indexOf(int percent) {
        int best = 0;
        int bestDiff = Integer.MAX_VALUE;
        for (int i = 0; i < PERCENTS.length; i++) {
            int d = Math.abs(PERCENTS[i] - percent);
            if (d < bestDiff) {
                bestDiff = d;
                best = i;
            }
        }
        return best;
    }

    public static int snap(int percent) {
        return PERCENTS[indexOf(percent)];
    }

    /** Next step, wrapping around to the first one. */
    public static int next(int percent) {
        int i = indexOf(percent) + 1;
        return PERCENTS[i >= PERCENTS.length ? 0 : i];
    }
}
