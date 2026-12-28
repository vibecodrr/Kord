package uk.co.getkord;

import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

/** Short, capped lag compensation for recently moving player targets. */
final class TargetHistory {
    private final BoundingBox[] boxes = new BoundingBox[6];
    private long newest = -100;

    void clear() {
        java.util.Arrays.fill(boxes, null);
        newest = -100;
    }

    void record(long tick, BoundingBox box) {
        if (tick != newest + 1) clear();
        boxes[(int)(tick % boxes.length)] = box.clone();
        newest = tick;
    }

    double closest(Vector eyes, BoundingBox current, double distance, int ping, long tick) {
        int lookBack = Math.min(5, 2 + Math.max(0, ping) / 50);
        double best = distance;
        for (long at = Math.min(newest, tick); at >= tick - lookBack && at >= 0; --at) {
            BoundingBox old = boxes[(int)(at % boxes.length)];
            if (old == null || current.getCenter().distanceSquared(old.getCenter()) > 2.25) break;
            best = Math.min(best, Geometry.distance(eyes, old));
        }
        return Math.max(best, distance - .4);
    }
}
