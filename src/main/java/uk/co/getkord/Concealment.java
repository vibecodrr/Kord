package uk.co.getkord;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

/** Opt-in survival visibility filter. Only reverses hides owned by this plugin. */
final class Concealment {
    private record Pair(UUID viewer, UUID subject) {}
    private final Map<Pair, Long> occluded = new HashMap<>();
    private final Kord plugin;
    private int cursor;

    Concealment(Kord plugin) {
        this.plugin = plugin;
    }

    void tick(List<Player> online, Settings policy, long tick) {
        if (!policy.enforce() || !policy.conceal() || online.size() < 2) {
            if (!occluded.isEmpty()) restoreAll();
            return;
        }
        int n = online.size();
        // Do not leave subjects invisible for long intervals on crowded servers.
        long cycle = (long) n * (n - 1);
        if (cycle > policy.pairs() * 10L) {
            restoreAll();
            return;
        }
        for (int i = 0; i < Math.min(policy.pairs(), cycle); i++) {
            cursor %= (int) cycle;
            int a = cursor / (n - 1);
            int b = cursor++ % (n - 1);
            review(online.get(a), online.get(b >= a ? b + 1 : b), policy.radius(), tick);
        }
    }

    private void review(Player viewer, Player subject, int radius, long tick) {
        Pair pair = new Pair(viewer.getUniqueId(), subject.getUniqueId());
        Long since = occluded.get(pair);
        if (viewer.getWorld() == subject.getWorld() && !Kord.exempt(viewer)
                && subject.getGameMode() != GameMode.SPECTATOR && !subject.isGlowing()
                && (since != null || viewer.canSee(subject))) {
            double distance = viewer.getLocation().distanceSquared(subject.getLocation());
            if (distance > 64 && distance <= radius * radius
                    && !Geometry.visible(viewer.getEyeLocation(), subject.getBoundingBox(), null, true)) {
                if (since == null) occluded.put(pair, tick);
                else if (since >= 0 && tick - since >= 6) {
                    viewer.hidePlayer(plugin, subject);
                    occluded.put(pair, -1L);
                }
                return;
            }
        }
        if (since != null) {
            if (since < 0) viewer.showPlayer(plugin, subject);
            occluded.remove(pair);
        }
    }

    void forget(UUID id) {
        occluded.entrySet().removeIf(entry -> {
            Pair pair = entry.getKey();
            if (!pair.viewer.equals(id) && !pair.subject.equals(id)) return false;
            if (entry.getValue() < 0) restore(pair);
            return true;
        });
    }

    void restoreAll() {
        occluded.forEach((pair, since) -> { if (since < 0) restore(pair); });
        occluded.clear();
    }

    private void restore(Pair pair) {
        Player viewer = Bukkit.getPlayer(pair.viewer);
        Player subject = Bukkit.getPlayer(pair.subject);
        if (viewer != null && subject != null) viewer.showPlayer(plugin, subject);
    }
}
