package uk.co.getkord;

import java.util.Locale;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

final class Movement implements Listener {
    private final Kord plugin;
    Movement(Kord plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void teleport(PlayerTeleportEvent event) {
        plugin.session(event.getPlayer()).resetMotion(plugin.tick() + 12);
    }

    @EventHandler public void respawn(PlayerRespawnEvent event) {
        plugin.session(event.getPlayer()).resetMotion(plugin.tick() + 30);
    }

    @EventHandler public void change(PlayerChangedWorldEvent event) {
        plugin.session(event.getPlayer()).resetMotion(plugin.tick() + 30);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void velocity(PlayerVelocityEvent event) {
        if (event.getVelocity().lengthSquared() < .015) return;
        var s = plugin.session(event.getPlayer());
        s.resetMotion(Math.max(s.graceUntil, plugin.tick() + plugin.rules().velocityGrace()));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void move(PlayerMoveEvent event) {
        if (!plugin.rules().movement() || event instanceof PlayerTeleportEvent) return;
        Player p = event.getPlayer();
        Location from = event.getFrom(), to = event.getTo();
        if (Kord.exempt(p) || from.getWorld() != to.getWorld()) return;
        if (!finite(to) || Math.abs(to.getPitch()) > 90.01) {
            if (plugin.block(p, "BadMove", "invalid position or rotation")) event.setCancelled(true);
            return;
        }
        if (!event.hasChangedPosition()) return;
        Session s = plugin.session(p);
        if (s.graceUntil > plugin.tick() || mobile(p)) return;
        double dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ(), dy = to.getY() - from.getY();
        double horizontal = Math.hypot(dx, dz);
        double speed = Geometry.attribute(p, Attribute.MOVEMENT_SPEED, .1);
        double allowance = plugin.rules().horizontal() * Math.max(1, speed / .13);
        if (s.bedrock()) allowance *= plugin.rules().bedrock().speed();
        Material floor = from.clone().subtract(0, .18, 0).getBlock().getType();
        if (dy > 1.5 && !special(floor) && !special(from.getBlock().getType())) {
            double limit = Math.max(riseLimit(p), Geometry.attribute(p, Attribute.STEP_HEIGHT, .6) + .35);
            if (dy > limit && plugin.block(p, "Step", "vertical displacement exceeds jump height")) {
                event.setCancelled(true);
                return;
            }
        }
        if (fastSurface(floor)) s.surfaceUntil = plugin.tick() + 12;
        if (s.surfaceUntil > plugin.tick()) allowance = Math.max(allowance, 1.4);
        if (!s.motion.travel(plugin.tick(), horizontal, allowance)) {
            if (plugin.block(p, "Speed", String.format(Locale.ROOT, "%.2f blocks in one move", horizontal)))
                event.setCancelled(true);
            return;
        }
        // Check intermediate space too. Only full opaque cubes and the centre
        // of the torso count so grazing corners or climbing a stair is allowed.
        if (Math.abs(dy) < 1 && horizontal > .05 && horizontal <= 6
                && p.getHeight() > 1.3 && crossesSolid(from, dx, dy, dz, horizontal)
                && plugin.block(p, "Phase", "crossed a solid block")) event.setCancelled(true);
    }

    private static boolean crossesSolid(Location from, double dx, double dy, double dz, double length) {
        int count = (int) Math.ceil(length / .3);
        Location point = from.clone().add(0, 1.02, 0);
        if (full(point)) return false; // let a player escape a piston or placed block
        for (int i = 1; i <= count; i++) {
            point.add(dx / count, dy / count, dz / count);
            if (!point.getWorld().isChunkLoaded(point.getBlockX() >> 4, point.getBlockZ() >> 4)) return false;
            if (full(point)) return true;
        }
        return false;
    }

    private static boolean full(Location point) {
        Block b = point.getBlock();
        return b.getType().isOccluding() && !b.isPassable() && b.getBoundingBox().getVolume() >= .999;
    }

    private static boolean finite(Location to) {
        return Double.isFinite(to.getX()) && Double.isFinite(to.getY()) && Double.isFinite(to.getZ())
                && Float.isFinite(to.getPitch()) && Float.isFinite(to.getYaw());
    }

    private static boolean mobile(Player p) {
        return p.isDead() || p.isInsideVehicle() || p.isGliding() || p.isRiptiding()
                || p.getAllowFlight() || p.isFlying() || !p.hasGravity() || p.isSleeping()
                || p.isInWater() || p.isInLava() || p.isClimbing()
                || p.hasPotionEffect(PotionEffectType.LEVITATION)
                || p.hasPotionEffect(PotionEffectType.SLOW_FALLING);
    }

    private static boolean fastSurface(Material m) {
        return m == Material.ICE || m == Material.PACKED_ICE || m == Material.BLUE_ICE
                || m == Material.FROSTED_ICE || m == Material.SOUL_SAND || m == Material.SOUL_SOIL;
    }

    private static boolean special(Material m) {
        return m == Material.SLIME_BLOCK || m == Material.HONEY_BLOCK || m == Material.COBWEB
                || m == Material.POWDER_SNOW || m == Material.SCAFFOLDING || m == Material.BUBBLE_COLUMN
                || m == Material.SWEET_BERRY_BUSH || m.name().endsWith("_BED");
    }

    private static double riseLimit(Player p) {
        double jump = Geometry.attribute(p, Attribute.JUMP_STRENGTH, .42);
        var boost = p.getPotionEffect(PotionEffectType.JUMP_BOOST);
        if (boost != null) jump += .1 * (1 + boost.getAmplifier());
        return Motion.riseLimit(jump, Geometry.attribute(p, Attribute.GRAVITY, .08));
    }

    private static BoundingBox supportBox(BoundingBox body) {
        return new BoundingBox(body.getMinX(), body.getMinY() - .065, body.getMinZ(),
                body.getMaxX(), body.getMinY() + .001, body.getMaxZ());
    }

    void sample(Player p) {
        Session s = plugin.session(p);
        long tick = plugin.tick();
        if (s.graceUntil > tick) return;
        if (Kord.exempt(p) || mobile(p)) {
            s.resetMotion(tick + 5);
            return;
        }
        Location here = p.getLocation();
        if (here.getY() < p.getWorld().getMinHeight()) {
            s.resetMotion(tick + 5);
            return;
        }
        Material floor = here.clone().subtract(0, .12, 0).getBlock().getType();
        if (special(floor) || special(here.getBlock().getType())) {
            s.resetMotion(tick + 12);
            return;
        }
        // Server-side collision at the feet, independent of the onGround bit.
        BoundingBox body = p.getBoundingBox();
        boolean grounded = p.wouldCollideUsing(supportBox(body));
        double gravity = Geometry.attribute(p, Attribute.GRAVITY, .08);
        if (gravity < .05) {
            s.resetMotion(tick + 5);
            return;
        }
        int hover = plugin.rules().hoverTicks() + (s.bedrock() ? plugin.rules().bedrock().hover() : 0);
        var fault = s.motion.observe(here.getY(), grounded, floor == Material.WATER,
                grounded ? 0 : riseLimit(p), hover);
        if (grounded) {
            s.ground = here;
            return;
        }
        if (plugin.rules().protectFalls() && s.motion.descent() > 3.5 && p.getFallDistance() < .1f) {
            // Only restore the observed distance. Vanilla handles landing, gear and damage.
            if (s.bedrock() && !plugin.rules().bedrock().restoreFalls())
                plugin.note(p, "NoFall", "translated fall distance reset in air", "review");
            else if (plugin.block(p, "NoFall", "fall distance reset in air"))
                p.setFallDistance((float) s.motion.descent());
        }
        if (fault == Motion.Fault.NONE) return;
        boolean enforce = plugin.block(p, "Flight", fault.name().toLowerCase(Locale.ROOT));
        Location ground = s.ground;
        if (!enforce) {
            s.resetMotion(tick + 5);
            return;
        }
        if (ground != null && ground.getWorld() == here.getWorld()
                && ground.getWorld().isChunkLoaded(ground.getBlockX() >> 4, ground.getBlockZ() >> 4)
                && p.wouldCollideUsing(supportBox(body).shift(ground.toVector().subtract(here.toVector())))
                && !p.collidesAt(ground)) {
            ground.setYaw(here.getYaw());
            ground.setPitch(here.getPitch());
            if (p.teleport(ground, PlayerTeleportEvent.TeleportCause.PLUGIN)) return;
        }
        // No safe return point after spawning or when another plugin vetoed the move.
        p.setVelocity(new Vector(0, -.45, 0));
        s.resetMotion(tick + 5);
    }
}
