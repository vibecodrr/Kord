package uk.co.getkord;

import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.Material;
import org.bukkit.entity.Egg;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;

final class ExtraActions implements Listener {
    private final Kord plugin;
    ExtraActions(Kord plugin) { this.plugin = plugin; }

    private boolean review(Player p) {
        return plugin.rules().interactions() && plugin.rules().extra().automation() && !Kord.exempt(p);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void open(InventoryOpenEvent e) {
        if (!(e.getPlayer() instanceof Player p)) return;
        boolean storage = switch (e.getView().getType()) {
            case CHEST, BARREL, SHULKER_BOX, ENDER_CHEST, HOPPER -> true;
            default -> false;
        };
        plugin.session(p).travel.container(storage && review(p));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void close(InventoryCloseEvent e) {
        if (e.getPlayer() instanceof Player p) plugin.session(p).travel.container(false);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void containerAction(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player p && e.getClickedInventory() != null
                && e.getAction() != InventoryAction.NOTHING && e.getClickedInventory() == e.getView().getTopInventory())
            plugin.session(p).travel.click(plugin.tick());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void shoot(EntityShootBowEvent e) {
        // Multishot and preloaded crossbows do not share the bow budget.
        if (!(e.getEntity() instanceof Player p) || !plugin.rules().combat() || Kord.exempt(p)
                || !plugin.rules().pvp().projectiles() || e.getBow() == null
                || e.getBow().getType() != Material.BOW) return;
        if (!plugin.session(p).patterns.shot(plugin.tick())
                && plugin.block(p, "FastBow", "bow launch burst")) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void launch(ProjectileLaunchEvent e) {
        var projectile = e.getEntity();
        if (!(projectile instanceof Snowball || projectile instanceof Egg
                || projectile instanceof EnderPearl || projectile instanceof ThrownPotion)) return;
        if (projectile.getShooter() instanceof Player p && plugin.rules().combat()
                && plugin.rules().pvp().projectiles() && !Kord.exempt(p)
                && !plugin.session(p).patterns.thrown(plugin.tick())
                && plugin.block(p, "FastThrow", "throwable burst")) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void consume(PlayerItemConsumeEvent e) {
        Player p = e.getPlayer();
        if (!plugin.rules().interactions() || !plugin.rules().extra().useTiming() || Kord.exempt(p)
                || !p.hasActiveItem() || p.getActiveItem().getType() != e.getItem().getType()) return;
        var data = e.getItem().getData(DataComponentTypes.CONSUMABLE);
        if (data != null && Patterns.tooEarly(p.getActiveItemUsedTime(), data.consumeSeconds(), plugin.session(p).bedrock())
                && plugin.block(p, "FastUse", "consumed before server use duration")) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void swap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!plugin.rules().interactions() || Kord.exempt(p)) return;
        if (!plugin.session(p).patterns.handSwap(plugin.tick())
                && plugin.block(p, "HandSwap", "offhand swap burst")) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void transfer(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !plugin.rules().interactions() || Kord.exempt(p)
                || e.getAction() != InventoryAction.MOVE_TO_OTHER_INVENTORY
                || e.getClickedInventory() != e.getView().getTopInventory()
                || e.getView().getType() == InventoryType.CRAFTING) return;
        if (!plugin.session(p).patterns.transfer(plugin.tick())
                && plugin.block(p, "ChestTransfer", "container transfer burst")) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void totem(EntityResurrectEvent e) {
        if (!(e.getEntity() instanceof Player p) || e.getHand() != EquipmentSlot.OFF_HAND || !review(p)) return;
        var s = plugin.session(p);
        s.patterns.totem(plugin.tick());
        // Sample after Paper has consumed the original totem and applied inventory changes.
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (p.isOnline() && review(p) && p.getInventory().getItemInOffHand().getType() == Material.TOTEM_OF_UNDYING
                    && s.patterns.refill(plugin.tick()))
                plugin.note(p, "AutoTotem", "three rapid offhand refills", "review");
        }, 2L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void fishing(PlayerFishEvent e) {
        Player p = e.getPlayer();
        if (!review(p)) return;
        Patterns s = plugin.session(p).patterns;
        if (e.getState() == PlayerFishEvent.State.BITE) s.bite(plugin.tick(), e.getHook().getUniqueId());
        if (e.getState() == PlayerFishEvent.State.CAUGHT_FISH
                && s.catchFish(plugin.tick(), e.getHook().getUniqueId()))
            plugin.note(p, "AutoFish", "five nearly instant catches", "review");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void ore(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (!review(p)) return;
        var b = e.getBlock();
        var material = b.getType();
        boolean rare = material == Material.DIAMOND_ORE || material == Material.DEEPSLATE_DIAMOND_ORE
                || material == Material.ANCIENT_DEBRIS;
        if (plugin.session(p).patterns.block(plugin.tick(), b.getWorld().getUID(), b.getX(), b.getY(), b.getZ(), rare))
            plugin.note(p, "OreTrail", "five separated rare finds with little mining • check caves", "review");
    }
}
