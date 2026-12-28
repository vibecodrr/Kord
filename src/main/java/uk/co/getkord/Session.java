package uk.co.getkord;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;

final class Session {
    final Budget attacks = new Budget(), places = new Budget(), breaks = new Budget(),
            inventory = new Budget(), commands = new Budget(), drops = new Budget(), swings = new Budget();
    private final Map<String,Long> alerts = new HashMap<>();
    private final ArrayDeque<Note> notes = new ArrayDeque<>();
    final Rhythm rhythm = new Rhythm();
    final PvpDetector pvp = new PvpDetector();
    final Streak offAxis = new Streak();
    final Streak noSlow = new Streak();
    final TravelWatch travel = new TravelWatch();
    Patterns patterns = new Patterns();
    Movement.Impulse impulse;
    long damagedAt = -100;
    long graceUntil, surfaceUntil, combatTick = -100;
    boolean correcting, recovering;
    long lastCorrection = -100, landingAt = -100;
    int returns;
    final TargetHistory targets = new TargetHistory();
    Location ground;
    Motion motion = new Motion();
    Mine mine;
    Bedrock.Bridge bridge;
    boolean bedrock() { return bridge != null; }
    String edition() { return bedrock() ? "Bedrock (" + bridge.name() + ")" : "Java"; }
    boolean muted;
    int flags;
    private UUID firstTarget, secondTarget;

    record Note(long tick, String text) {}

    boolean record(long tick, String check, String detail, int cooldown) {
        flags++;
        if (!notes.isEmpty() && notes.getFirst().tick == tick && notes.getFirst().text.startsWith(check + " "))
            return false;
        if (notes.size() == 12) notes.removeLast();
        notes.addFirst(new Note(tick, check + " " + detail));
        if (tick - alerts.getOrDefault(check, -100000L) < cooldown) return false;
        alerts.put(check, tick);
        return true;
    }

    Iterable<Note> notes() { return notes; }

    void resetContext(long until) {
        ground = null;
        recovering = false;
        targets.clear();
        resetMotion(until);
        travel.container(false);
        travel.pause(until);
        pvp.clear();
        offAxis.reset();
        patterns = new Patterns();
        damagedAt = -100;
        mine = null;
        surfaceUntil = 0;
        combatTick = -100;
    }

    void resetMotion(long until) {
        graceUntil = until;
        patterns.resetPositions();
        impulse = null;
        noSlow.reset();
        motion = new Motion();
    }

    boolean tooManyTargets(UUID target, long tick) {
        if (combatTick != tick) {
            combatTick = tick;
            firstTarget = target;
            secondTarget = null;
        } else if (!target.equals(firstTarget)) {
            if (secondTarget == null) secondTarget = target;
            else if (!secondTarget.equals(target)) return true;
        }
        return false;
    }

    /** An advisory signal only. Network batching and accessibility tools can look regular too. */
    static final class Rhythm {
        private long last;
        private int count;
        private double sum, squares;
        boolean sample(long nowMs) {
            long interval = nowMs - last;
            last = nowMs;
            if (interval < 25 || interval > 200) {
                reset();
                return false;
            }
            sum += interval;
            squares += interval * interval;
            if (++count < 32) return false;
            double mean = sum / count;
            boolean regular = mean <= 95 && squares / count - mean * mean <= 4;
            reset();
            return regular;
        }
        private void reset() { count = 0; sum = squares = 0; }
    }

    record Mine(UUID world, int x, int y, int z, Material type, long start, float speed) {
        Mine(Block block, long tick, float speed) {
            this(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ(), block.getType(), tick, speed);
        }
        boolean matches(Block block) {
            return x == block.getX() && y == block.getY() && z == block.getZ() && type == block.getType()
                    && world.equals(block.getWorld().getUID());
        }
        boolean premature(long tick, float finishSpeed) {
            double best = Math.max(speed, finishSpeed);
            return best > 0 && best < 1 && (tick - start + 4) * best < .72;
        }
    }
}
