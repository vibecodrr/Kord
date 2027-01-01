package uk.co.getkord;

import java.util.Arrays;
import java.util.UUID;

/**
 * Evaluate independent windows of PvP attacks. Never infer a bot from CPS alone.
 * A lock needs accuracy across changing bearings, corroborated by timing or
 * rapid, accurate changes of victim. A second window is required for enforcement.
 */
final class PvpDetector {
    static final int WINDOW = 12;
    enum Verdict { NONE, AIM_REVIEW, BOT_REVIEW, HOLD, HELD }
    record Strike(long tick, long millis, UUID target, double bearing, double yawError,
                  double pitchError, double distance, int ping) {}
    record Evidence(int aligned, int moving, int regular, int switches, int streak) {
        String describe() {
            if (streak == 0 && switches >= 5 && regular == 0)
                return switches + " rapid wide target switches with precise aim";
            return aligned + "/12 locks, " + moving + " bearing changes, " + regular
                    + "/11 matching intervals, " + switches + " rapid switches, streak " + streak;
        }
    }

    private final int[] intervals = new int[21];
    private Strike previous;
    private int size, aligned, moving, switches, streak;
    private long heldUntil;
    private long badStart = -100, badLast = -100;
    private int impossible, signals;
    private int snapCount;
    private long lastSnap = -100;
    int signals() { return signals; }

    // A separate path for repeated impossible hits. These are otherwise
    // rejected before they could contribute to the tracking detector.
    Verdict impossible(long tick, int holdTicks, boolean bedrock) {
        if (tick < heldUntil) return Verdict.HELD;
        if (tick <= badLast) return Verdict.NONE;
        if (tick - badLast > 15 || tick - badStart > 50) {
            impossible = 0;
            badStart = tick;
        }
        badLast = tick;
        if (++impossible < (bedrock ? 8 : 6)) return Verdict.NONE;
        impossible = 0;
        badStart = tick;
        signals++;
        if (holdTicks == 0) return Verdict.BOT_REVIEW;
        heldUntil = tick + holdTicks;
        return Verdict.HOLD;
    }
    private Evidence evidence;

    Evidence evidence() { return evidence; }
    long remaining(long tick) { return Math.max(0L, heldUntil - tick); }
    int progress() { return size; }

    void clear() {
        clearWindow();
        impossible = 0;
        badStart = badLast = -100;
        snapCount = 0;
        streak = 0;
        heldUntil = 0;
        evidence = null;
    }

    private void clearWindow() {
        previous = null;
        size = aligned = moving = switches = 0;
        Arrays.fill(intervals, 0);
    }

    // Correct for a target crossing the -180/+180 yaw boundary.
    static double angle(double a, double b) {
        return Math.abs(Math.IEEEremainder(a - b, 360.0));
    }

    Verdict strike(Strike hit, boolean bedrock, int holdTicks) {
        if (hit.tick < heldUntil) return Verdict.HELD;
        if (hit.ping > 180 || hit.distance < 1.1 || !Double.isFinite(hit.bearing)
                || !Double.isFinite(hit.yawError) || !Double.isFinite(hit.pitchError)) {
            clear();
            return Verdict.NONE;
        }
        Strike last = previous;
        if (last != null) {
            long dt = hit.tick - last.tick;
            long elapsed = hit.millis - last.millis;
            if (dt == 0) return Verdict.NONE; // packets processed in a batch are not extra evidence
            if (dt < 0 || dt > 20 || elapsed < 15 || Math.abs(elapsed - 50 * dt) > 115) {
                clear();
                last = null;
            }
        }
        boolean locked = hit.yawError <= (bedrock ? .65 : 1.15) && hit.pitchError <= 3.5;
        if (locked) aligned++;
        if (last != null && size > 0) {
            int ticks = (int) (hit.tick - last.tick);
            intervals[ticks]++;
            double change = angle(hit.bearing, last.bearing);
            if (locked && change >= 3.0) moving++;
            if (locked && !hit.target.equals(last.target) && change >= 42 && ticks <= 5) {
                switches++;
                // Short multi-target fights rarely last two complete windows.
                if (change >= 85 && ticks <= 3 && last.yawError <= 1.15 && last.pitchError <= 3.5) {
                    if (hit.tick - lastSnap > 3) snapCount = 0;
                    lastSnap = hit.tick;
                    if (++snapCount >= (bedrock ? 7 : 5)) {
                        signals++;
                        snapCount = 0;
                        evidence = new Evidence(aligned, moving, 0, switches, 0);
                        clearWindow();
                        heldUntil = hit.tick + holdTicks;
                        return holdTicks > 0 ? Verdict.HOLD : Verdict.BOT_REVIEW;
                    }
                }
            }
        }

        previous = hit;
        if (++size < WINDOW) return Verdict.NONE;
        int regular = 0;
        for (int n : intervals) regular = Math.max(regular, n);
        boolean tracking = aligned >= (bedrock ? 11 : 10) && moving >= 8;
        int close = 0;
        for (int i = 1; i < intervals.length - 1; ++i)
            close = Math.max(close, intervals[i-1] + intervals[i] + intervals[i+1]);
        boolean corroborated = tracking && ((regular >= 7 && close >= 10) || switches >= 7);
        streak = corroborated ? streak + 1 : 0;
        evidence = new Evidence(aligned, moving, regular, switches, streak);
        clearWindow();
        previous = hit; // boundary timestamp only, no overlap in scoring
        if (!tracking) return Verdict.NONE;
        if (!corroborated) return Verdict.AIM_REVIEW;
        signals++;
        if (streak < (bedrock ? 3 : 2) || holdTicks == 0) return Verdict.BOT_REVIEW;
        heldUntil = hit.tick + holdTicks;
        streak = 0;
        previous = null;
        return Verdict.HOLD;
    }
}
