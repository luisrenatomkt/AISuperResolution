package com.aisuperres.core;

/**
 * Adaptive internal resolution. Works on indices of {@link com.aisuperres.config.ScaleLevels}.
 * Anti-flicker measures: discrete steps, measurement windows, discarded transition windows,
 * hysteresis (reduce below 93% of target) and exponential back-off after a failed upward probe.
 * No allocations are made per frame.
 */
public final class DynamicResolutionController {

    private int idx;
    private long windowStartNs;
    private int windowFrames;
    private int goodIntervals;
    private int upBackoff = 1;
    private int sinceUp = 99;
    private boolean lastWasUp;
    private float lastFps;

    public void reset(int startIdx) {
        idx = startIdx;
        windowStartNs = 0;
        windowFrames = 0;
        goodIntervals = 0;
        upBackoff = 1;
        sinceUp = 99;
        lastWasUp = false;
        lastFps = 0f;
    }

    /** Discards the current measurement window (loading, menus, unfocused window). */
    public void pause() {
        windowStartNs = 0;
        windowFrames = 0;
    }

    public int getIndex() {
        return idx;
    }

    public float getLastFps() {
        return lastFps;
    }

    /**
     * @param active false while the game is unfocused / not rendering a world (measurement is paused)
     */
    public int update(long now, boolean active, int minIdx, int maxIdx, int targetFps, long intervalNs) {
        if (idx < minIdx) {
            idx = minIdx;
        }
        if (idx > maxIdx) {
            idx = maxIdx;
        }
        if (!active) {
            windowStartNs = 0;
            windowFrames = 0;
            return idx;
        }
        if (windowStartNs == 0) {
            windowStartNs = now;
            windowFrames = 0;
            return idx;
        }
        windowFrames++;
        long elapsed = now - windowStartNs;
        if (elapsed < intervalNs) {
            return idx;
        }

        float fps = windowFrames * 1.0e9f / elapsed;
        lastFps = fps;
        windowStartNs = now;
        windowFrames = 0;
        sinceUp++;

        if (lastWasUp && sinceUp == 4) {
            // the last upward step stuck: relax the back-off
            upBackoff = Math.max(1, upBackoff / 2);
            lastWasUp = false;
        }

        if (fps < targetFps * 0.93f) {
            goodIntervals = 0;
            if (lastWasUp && sinceUp <= 2) {
                upBackoff = Math.min(upBackoff * 2, 8);
            }
            int step = fps < targetFps * 0.70f ? 2 : 1;
            int n = Math.max(minIdx, idx - step);
            if (n != idx) {
                idx = n;
                lastWasUp = false;
                windowStartNs = 0; // discard the transition window
            }
        } else {
            goodIntervals++;
            boolean headroom = fps >= targetFps * 1.15f;
            int need = headroom ? 2 : 3 * upBackoff;
            if (idx < maxIdx && goodIntervals >= need) {
                idx++;
                goodIntervals = 0;
                lastWasUp = true;
                sinceUp = 0;
                windowStartNs = 0;
            }
        }
        return idx;
    }
}
