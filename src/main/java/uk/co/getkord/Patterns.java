package uk.co.getkord;

import java.util.ArrayDeque;
import java.util.UUID;

/** Small bounded histories for noisy or optional action checks. */
final class Patterns {
    private final Streak scaffold = new Streak(), tower = new Streak(), instantCatch = new Streak(),
            totems = new Streak(), velocity = new Streak();
    private final Budget arrows = new Budget(), throwables = new Budget(), handSwaps = new Budget(),
            chest = new Budget(), uses = new Budget();
    private Budget positions = new Budget();
    void resetPositions() { positions = new Budget(); }
    private final ArrayDeque<Vein> veins = new ArrayDeque<>();
    private long bite = -1, totemAt = -1, lastPlace = -100;
    private int lastX, lastY, lastZ, mined;
    private UUID hook;
    record Vein(UUID world, int x, int y, int z, int mined, long tick) {
        boolean close(int x, int y, int z) {
            return Math.abs(this.x - x) < 9 && Math.abs(this.z - z) < 9 && Math.abs(this.y - y) < 9;
        }
    }

    boolean shot(long tick) { return arrows.take(tick, 1, 3, .3); }
    boolean thrown(long tick) { return throwables.event(tick, 15); }
    boolean handSwap(long tick) { return handSwaps.event(tick, 12); }
    boolean transfer(long tick) { return chest.event(tick, 20); }
    boolean use(long tick) { return uses.event(tick, 28); }
    boolean move(long tick, boolean bedrock) { return positions.take(tick, 1, 12, bedrock ? 1.90 : 1.40); }
    boolean ignoredImpulse(boolean stalled, long tick) { return velocity.test(stalled, tick, 220, 3); }

    static boolean tooEarly(int used, float duration, boolean bedrock) {
        if (!Float.isFinite(duration) || used <= 0 || duration < .5f) return false;
        return used + (bedrock ? 6 : 3) < Math.floor(duration * 20) * .7;
    }

    enum Placement { NONE, SCAFFOLD, TOWER }
    Placement place(long tick, int x, int y, int z, boolean underfoot, boolean lookingAway) {
        boolean fast = tick > lastPlace && tick - lastPlace <= 5;
        boolean across = Math.abs(x - lastX) + Math.abs(z - lastZ) == 1 && y == lastY;
        boolean ascending = y == lastY + 1 && x == lastX && z == lastZ;
        boolean bridge = scaffold.test(underfoot && lookingAway && fast && across, tick, 5, 4);
        boolean stack = tower.test(underfoot && fast && ascending, tick, 5, 4);
        lastPlace = tick;
        lastX = x;
        lastY = y;
        lastZ = z;
        if (bridge) return Placement.SCAFFOLD;
        return stack ? Placement.TOWER : Placement.NONE;
    }

    void bite(long tick, UUID bobber) { bite = tick; hook = bobber; }

    boolean catchFish(long tick, UUID bobber) {
        boolean quick = bite >= 0 && tick >= bite && tick - bite <= 1 && bobber.equals(hook);
        bite = -1;
        return instantCatch.test(quick, tick, 1800, 5);
    }

    void totem(long tick) { totemAt = tick; }
    boolean refill(long tick) {
        if (totemAt < 0) return false;
        long elapsed = tick - totemAt;
        totemAt = -1;
        return totems.test(elapsed >= 0 && elapsed <= 2, tick, 1200, 3);
    }

    boolean block(long tick, UUID world, int x, int y, int z, boolean rare) {
        mined++;
        if (!rare) return false;
        while (!veins.isEmpty() && (tick - veins.peekFirst().tick > 3600 ||
                mined - veins.peekFirst().mined > 140 || !veins.peekFirst().world.equals(world)))
            veins.removeFirst();
        for (Vein vein : veins) if (vein.close(x, y, z)) return false;
        veins.addLast(new Vein(world, x, y, z, mined, tick));
        if (veins.size() < 5) return false;
        veins.clear();
        return true;
    }
}
