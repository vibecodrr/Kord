package uk.co.getkord;

/** Consecutive observations at distinct ticks. Gaps and counter-evidence reset the count. */
final class Streak {
    private long last;
    private int count;

    boolean test(boolean suspicious, long tick, int maxGap, int threshold) {
        if (!suspicious) {
            reset();
            return false;
        }
        if (count > 0 && tick - last > maxGap) count = 0;
        if (count == 0 || tick > last) {
            last = tick;
            if (count < threshold) count++;
        }
        return count >= threshold;
    }

    void reset() { count = 0; }
}
