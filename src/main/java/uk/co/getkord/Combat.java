package uk.co.getkord;

import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

/** All inputs come from Paper on the main thread. No target searches or packet injection. */
final class Combat {
    private final Kord plugin;
    Combat(Kord plugin) { this.plugin = plugin; }

    void impossible(Player p, Player victim) {
        if (!plugin.rules().pvp().bots() || p.getPing() > 160 || victim.getPing() > 200) return;
        var s = plugin.session(p);
        int hold = plugin.rules().enforce() ? plugin.rules().pvp().hold() : 0;
        var result = s.pvp.impossible(plugin.tick(), hold, s.bedrock());
        if (result == PvpDetector.Verdict.HOLD || result == PvpDetector.Verdict.BOT_REVIEW)
            plugin.note(p, "PvPBot", "repeated impossible player attacks • possible automation",
                    hold > 0 ? "PvP paused for " + hold + " ticks" : "review");
    }

    static PvpDetector.Strike sample(Location eye, UUID victim, BoundingBox box, double eyeHeight,
                                     long tick, long millis, int ping) {
        Vector delta = box.getCenter().subtract(eye.toVector());
        double horizontal = Math.hypot(delta.getX(), delta.getZ());
        double bearing = Math.toDegrees(Math.atan2(-delta.getX(), delta.getZ()));
        double pitch = -Math.toDegrees(Math.atan2(delta.getY(), horizontal));
        double head = -Math.toDegrees(Math.atan2(eyeHeight - eye.getY(), horizontal));
        return new PvpDetector.Strike(tick, millis, victim, bearing, PvpDetector.angle(bearing, eye.getYaw()),
                Math.min(Math.abs(eye.getPitch() - pitch), Math.abs(eye.getPitch() - head)),
                Geometry.distance(eye.toVector(), box), ping);
    }

    boolean denied(Player p, Player victim, long receivedAt) {
        Session s = plugin.session(p);
        Settings.CombatRules rules = plugin.rules().pvp();
        long tick = plugin.tick();
        if (rules.bots() && s.pvp.remaining(tick) > 0 && plugin.rules().enforce()) return true;
        Location eye = p.getEyeLocation();
        BoundingBox box = victim.getBoundingBox();
        int ping = p.getPing();
        if (rules.direction() && plugin.checkFacing(p) && ping <= 160) {
            boolean wide = Geometry.distance(eye.toVector(), box) >= 1.5 &&
                    box.clone().expand(.55 + .002 * Math.max(0, ping)).rayTrace(
                            eye.toVector(), eye.getDirection(), 10) == null;
            if (s.offAxis.test(wide, tick, 12, 3)
                    && plugin.block(p, "FightDirection", "three attacks outside the expanded player hitbox"))
                return true;
        } else s.offAxis.reset();
        if (!rules.bots()) return false;
        var strike = sample(eye, victim.getUniqueId(), box, victim.getEyeLocation().getY(),
                tick, receivedAt, ping);
        var result = s.pvp.strike(strike, s.bedrock(), plugin.rules().enforce() ? rules.hold() : 0);
        switch (result) {
            case HELD -> { return plugin.rules().enforce(); }
            case HOLD -> {
                return plugin.block(p, "PvPBot", s.pvp.evidence().describe() + " • PvP paused for "
                        + rules.hold() + " ticks");
            }
            case BOT_REVIEW -> plugin.note(p, "PvPBot", s.pvp.evidence().describe(), "review");
            case AIM_REVIEW -> plugin.note(p, "AimLock", s.pvp.evidence().describe(), "review");
            default -> { }
        }
        return false;
    }
}
