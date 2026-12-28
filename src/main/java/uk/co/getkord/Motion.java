package uk.co.getkord;

/** Vertical physics are sampled once per server tick, including when position packets stop. */
final class Motion {
    enum Fault { NONE, ASCENT, HOVER, WATER_WALK, AIR_JUMP }
    private final Budget travel = new Budget();
    private double origin, previous, peak, low;
    private int airborne, floating, surface;
    private boolean started;

    boolean travel(long tick, double horizontal, double allowance) {
        return travel.take(tick, horizontal, allowance * 4, allowance);
    }

    Fault observe(double y, boolean supported, boolean aboveWater, double maxRise, int maxHover) {
        if (!started || supported) {
            started = true;
            peak = previous = origin = y;
            low = Double.POSITIVE_INFINITY;
            airborne = floating = surface = 0;
            return Fault.NONE;
        }
        double delta = y - previous;
        previous = y;
        double drop = peak - y;
        peak = Math.max(y, peak);
        if (drop > .65) low = Math.min(low, y);
        airborne++;
        if (y - origin > maxRise) return Fault.ASCENT;
        if (airborne > 5 && peak - low > .65 && y - low > .6 && delta > .15 && drop > .05)
            return Fault.AIR_JUMP;
        if (aboveWater && Math.abs(delta) < .05) surface++;
        else surface = 0;
        if (surface >= maxHover) return Fault.WATER_WALK;
        // A jump slows near the apex. Sustained suspension or very slow descent
        // accumulates evidence, while ordinary falling quickly removes it.
        floating = delta > -.19 ? floating + 1 : Math.max(0, floating - 3);
        if (floating > maxHover + Math.ceil(Math.max(0, maxRise - 1.7) * 2)) return Fault.HOVER;
        return Fault.NONE;
    }

    double descent() { return Math.max(0, peak - previous); }

    static double riseLimit(double jump, double gravity) {
        if (gravity < .01) return Double.POSITIVE_INFINITY;
        // An upper bound on the sum of positive vertical displacements,
        // with a step-height allowance for leaving the edge of a block.
        return .60 + jump + jump * jump / (2 * gravity);
    }
}
