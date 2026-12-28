package uk.co.getkord;

import java.util.UUID;

/** Low-frequency observations for travel modes outside the normal walking model.
 * A single boost, transition or lag spike cannot produce a report. */
final class TravelWatch {
    enum Mode { GLIDE, SWIM, BOAT, CONTAINER }

    private Mode previous;
    private UUID vehicle;
    private double lastX, lastY, lastZ;
    private int consecutive;
    private long lastTick = -100, until, clickedAt = -100;
    private boolean open;

    void container(boolean opened) {
        open = opened;
        clickedAt = -100;
        if (previous == Mode.CONTAINER) previous = null;
    }

    void click(long tick) {
        if (open) clickedAt = tick;
    }

    boolean transferring(long tick) {
        return open && tick - clickedAt <= 6;
    }

    void pause(long deadline) {
        until = Math.max(until, deadline);
        previous = null;
    }

    boolean watching(long tick) { return tick >= until; }

    boolean sample(Mode mode, UUID boat, long tick, double x, double y, double z, boolean bedrock) {
        if (mode == null || !watching(tick) || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            previous = null;
            return false;
        }
        boolean suspicious = false;
        if (previous == mode && tick - lastTick == 5 && java.util.Objects.equals(vehicle, boat)) {
            double distance = Math.hypot(x - lastX, z - lastZ);
            double rise = y - lastY;
            double margin = bedrock ? 1.2 : 1;
            suspicious = switch (mode) {
                case GLIDE -> distance > 22.5 * margin;
                case SWIM -> distance > 5.25 * margin;
                case BOAT -> rise >= -.06;
                case CONTAINER -> !bedrock && distance > .90 && Math.abs(rise) < .15;
            };
        }
        previous = mode;
        vehicle = boat;
        lastTick = tick;
        lastX = x;
        lastY = y;
        lastZ = z;
        consecutive = suspicious ? consecutive + 1 : 0;
        if (consecutive < (mode == Mode.BOAT ? 6 : 4)) return false;
        consecutive = 0;
        return true;
    }
}
