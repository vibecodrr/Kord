package uk.co.getkord;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.util.Locale;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDamageAbortEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.util.BoundingBox;

final class Actions implements Listener {
    private final Kord plugin;
    private final Combat combat;
    Actions(Kord plugin) {
        this.plugin = plugin;
        this.combat = new Combat(plugin);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void attack(PrePlayerAttackEntityEvent event) {
        handleAttack(event, Kord.millis());
    }

    void handleAttack(PrePlayerAttackEntityEvent event, long receivedAt) {
        Player p = event.getPlayer();
        if (!plugin.rules().combat() || !event.willAttack() || Kord.exempt(p)) return;
        Entity target = event.getAttacked();
        Session s = plugin.session(p);
        long tick = plugin.tick();
        if (target instanceof Player && plugin.rules().pvp().bots() && plugin.rules().enforce()
                && s.pvp.remaining(tick) > 0) {
            event.setCancelled(true);
            return;
        }
        if (!s.attacks.event(tick, plugin.rules().attacks())) {
            if (plugin.block(p, "AttackRate", "attack burst")) event.setCancelled(true);
            return;
        }
        if (s.tooManyTargets(target.getUniqueId(), tick)) {
            if (target instanceof Player victim) combat.impossible(p, victim);
            if (plugin.block(p, "MultiAura", "three targets in a tick")) event.setCancelled(true);
            return;
        }
        if (entityDenied(p, target, true) || (target instanceof Player victim && combat.denied(p, victim, receivedAt)))
            event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void swing(PlayerArmSwingEvent event) {
        Player p = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND || !plugin.rules().combat() || Kord.exempt(p)) return;
        Session s = plugin.session(p);
        if (s.rhythm.sample(Kord.millis()))
            plugin.note(p, "ClickRhythm", "32 unusually regular swings", "review");
        if (!s.swings.event(plugin.tick(), Math.max(plugin.rules().attacks() + 6, 25))
                && plugin.block(p, "SwingRate", "animation burst")) event.setCancelled(true);
    }

    private boolean entityDenied(Player p, Entity target, boolean attack) {
        if (Geometry.invalid(target, p)) return plugin.block(p, "InvalidTarget", "self or wrong world");
        Location eye = p.getEyeLocation();
        BoundingBox box = target.getBoundingBox();
        double distance = Geometry.distance(eye.toVector(), box);
        double limit = Geometry.range(p, true, plugin.rules().combatMargin());
        if (attack) {
            var held = p.getInventory().getItemInMainHand();
            if (!held.getType().isAir()) {
                var reach = held.getData(DataComponentTypes.ATTACK_RANGE);
                if (reach != null) limit = Math.max(limit, reach.maxReach() + plugin.rules().combatMargin() + .2);
            }
        }
        limit += plugin.reachPadding(p);
        if (attack && target instanceof Player victim && distance > limit) {
            distance = plugin.session(victim).targets.closest(eye.toVector(), box, distance, p.getPing(), plugin.tick());
            if (distance > limit + .45) combat.impossible(p, victim);
        }
        if (distance > limit) return tooFar(p, "Reach", distance, limit);
        if ((attack || plugin.rules().sight()) && plugin.checkFacing(p) && distance > 1.25 && Geometry.behind(eye, box)) {
            if (attack && target instanceof Player victim) combat.impossible(p, victim);
            return plugin.block(p, attack ? "BackHit" : "Freecam", "target behind player");
        }
        if (plugin.rules().sight() && distance > .25 && !Geometry.visible(eye, box, null, false))
            return plugin.block(p, "WallInteract", "entity behind collision shape");
        return false;
    }

    private boolean tooFar(Player player, String check, double actual, double allowed) {
        return plugin.block(player, check,
                String.format(Locale.ROOT, "%.2f blocks, limit %.2f", actual, allowed));
    }

    private boolean blockDenied(Player p, Block block, Block placed) {
        Location eye = p.getEyeLocation();
        BoundingBox box = Geometry.box(block);
        double distance = Geometry.distance(eye.toVector(), box);
        double limit = Geometry.range(p, false, plugin.rules().blockMargin()) + plugin.reachPadding(p);
        if (block.getWorld() != p.getWorld() || distance > limit)
            return tooFar(p, "BlockReach", distance, limit);
        // During BlockPlaceEvent the new block is already in the world. Test the
        // newly occupied volume as well so the placement cannot block its own ray.
        if (plugin.rules().sight() && distance > .1 && !Geometry.visible(eye, box, block, false)
                && (placed == null || !Geometry.visible(eye, Geometry.box(placed), placed, false)))
            return plugin.block(p, "Freecam", "block behind collision shape");
        return false;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void interactEntity(PlayerInteractEntityEvent event) {
        Player p = event.getPlayer();
        if (plugin.rules().interactions() && !Kord.exempt(p) && entityDenied(p, event.getRightClicked(), false))
            event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void interactAt(PlayerInteractAtEntityEvent event) {
        interactEntity(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void interact(PlayerInteractEvent event) {
        Player p = event.getPlayer();
        if (plugin.rules().interactions() && event.getAction() == Action.RIGHT_CLICK_BLOCK
                && event.getHand() == EquipmentSlot.HAND && !Kord.exempt(p)
                && !plugin.session(p).patterns.use(plugin.tick())
                && plugin.block(p, "UseRate", "block interaction burst")) {
            event.setCancelled(true);
            return;
        }
        if (!plugin.rules().interactions() || event.getAction() == Action.PHYSICAL
                || event.getClickedBlock() == null || Kord.exempt(p)) return;
        Block target = event.getClickedBlock();
        if (blockDenied(p, target, null)) event.setCancelled(true);
        else if (plugin.rules().sight() && plugin.checkFacing(p) && Geometry.behind(p.getEyeLocation(), Geometry.box(target))
                && plugin.block(p, "Freecam", "clicked a block behind player")) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void place(BlockPlaceEvent event) {
        Player p = event.getPlayer();
        if (!plugin.rules().interactions() || Kord.exempt(p)) return;
        if (!plugin.session(p).places.event(plugin.tick(), plugin.rules().placements())) {
            if (plugin.block(p, "FastPlace", "placement burst")) event.setCancelled(true);
            return;
        }
        if (blockDenied(p, event.getBlockAgainst(), event.getBlockPlaced())) {
            event.setCancelled(true);
            return;
        }
        if (plugin.rules().extra().scaffold() && !p.isInsideVehicle() && !p.getAllowFlight()) {
            Block placed = event.getBlockPlaced();
            var at = p.getLocation();
            double below = at.getY() - placed.getY();
            boolean underfoot = below >= .8 && below <= 2.5
                    && Math.abs(at.getX() - placed.getX() - .5) <= 1.45
                    && Math.abs(at.getZ() - placed.getZ() - .5) <= 1.45;
            Session session = plugin.session(p);
            var kind = session.patterns.place(plugin.tick(), placed.getX(), placed.getY(), placed.getZ(),
                    underfoot, plugin.checkFacing(p) && at.getPitch() < 10);
            if (kind == Patterns.Placement.SCAFFOLD
                    && plugin.block(p, "Scaffold", "rapid underfoot bridge while looking away"))
                event.setCancelled(true);
            if (kind == Patterns.Placement.TOWER)
                plugin.note(p, "Tower", "rapid vertical pillar under player", "review");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void startMine(BlockDamageEvent event) {
        Player p = event.getPlayer();
        if (!plugin.rules().interactions() || !plugin.rules().fastBreak() || Kord.exempt(p)) return;
        Block block = event.getBlock();
        plugin.session(p).mine = event.getInstaBreak() ? null
                : new Session.Mine(block, plugin.tick(), block.getBreakSpeed(p));
    }

    @EventHandler public void abortMine(BlockDamageAbortEvent event) {
        var s = plugin.session(event.getPlayer());
        if (s.mine != null && s.mine.matches(event.getBlock())) s.mine = null;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void mine(BlockBreakEvent event) {
        Player p = event.getPlayer();
        if (!plugin.rules().interactions() || Kord.exempt(p)) return;
        var s = plugin.session(p);
        var mine = s.mine;
        s.mine = null;
        if (!s.breaks.event(plugin.tick(), plugin.rules().breaks())) {
            if (plugin.block(p, "Nuker", "block break burst")) event.setCancelled(true);
            return;
        }
        Block block = event.getBlock();
        if (blockDenied(p, block, null)) event.setCancelled(true);
        else if (plugin.rules().fastBreak() && mine != null && mine.matches(block)
                && mine.premature(plugin.tick() + (s.bedrock() ? plugin.rules().bedrock().mining() : 0),
                        block.getBreakSpeed(p))
                && plugin.block(p, "FastBreak", "insufficient mining time")) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void inventory(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player p) || !plugin.rules().interactions() || Kord.exempt(p)) return;
        if (!plugin.session(p).inventory.event(plugin.tick(), plugin.rules().inventory())
                && plugin.block(p, "InventoryRate", "inventory burst")) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void drop(PlayerDropItemEvent event) {
        Player p = event.getPlayer();
        if (plugin.rules().interactions() && !Kord.exempt(p)
                && !plugin.session(p).drops.event(plugin.tick(), 24)
                && plugin.block(p, "DropRate", "item burst")) event.setCancelled(true);
    }
}
