package dev.liferpg.pilot;

/** Union of interactive, unlocked intervals clipped to the current game day. */
final class ScreenIntervals {
    private long cursor, total;
    private boolean interactive, unlocked;
    ScreenIntervals(long midnight) { cursor = midnight; }

    long advance(long t) {
        if (t > cursor) {
            if (interactive && unlocked) total += t - cursor;
            cursor = t;
        }
        return total;
    }
    void display(long t, boolean on) {
        advance(t);
        interactive = on;
    }
    void lock(long t, boolean locked) {
        advance(t);
        unlocked = !locked;
    }
    void reset(long t) {
        display(t, false);
        unlocked = false;
    }
}
