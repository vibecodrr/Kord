package uk.co.getkord;

/**
 * Fractional token bucket. Callers supply either server ticks or monotonic
 * milliseconds. Only elapsed time can replenish credit, never packet count.
 */
final class Budget {
    private long last;
    private double credit;
    private boolean initialized;

    boolean take(long now, double cost, double capacity, double perUnit) {
        if (!initialized) {
            last = now;
            credit = capacity;
            initialized = true;
        }
        credit = Math.min(capacity, credit + Math.max(0, now - last) * perUnit);
        last = Math.max(now, last);
        if (cost > credit + 1e-8) return false;
        credit -= cost;
        return true;
    }

    boolean event(long tick, int rate) {
        return take(tick, 1, Math.max(3, rate * .4), rate / 20.0);
    }
}
