package uk.co.getkord;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;

/** A friction check for basic automation during spikes, never proof of identity. */
final class JoinChallenges implements Listener {
    private final Kord plugin;
    JoinChallenges(Kord plugin) { this.plugin = plugin; }
    private static final List<String> WORDS = List.of("oak", "stone", "river", "moon", "cloud", "sand");
    private record Question(String answer, long start, int failures) {
        static Question create(long tick, int misses) {
            return new Question(WORDS.get(ThreadLocalRandom.current().nextInt(WORDS.size())), tick, misses);
        }
    }
    // Only containsKey is used by async chat. All mutations run on the server thread.
    private final Map<UUID, Question> waiting = new ConcurrentHashMap<>();
    private final ArrayDeque<Long> joins = new ArrayDeque<>();
    private final LinkedHashMap<java.net.InetAddress, ArrayDeque<Long>> recent = new LinkedHashMap<>();
    private long spikes, verified, failed;

    void join(Player p, long now, Settings rules) {
        if (!rules.bots() || rules.challengeAt() == 0 || p.hasPermission("kord.bypass")) return;
        while (!joins.isEmpty() && now - joins.peekFirst() >= 200) joins.removeFirst();
        if (joins.size() >= rules.challengeAt()) joins.removeFirst();
        joins.addLast(now);
        boolean concentrated = false;
        if (rules.networkPrompt() > 0 && p.getAddress() != null && p.getAddress().getAddress() != null) {
            var address = p.getAddress().getAddress();
            if (!(address.isLoopbackAddress() && plugin.session(p).bedrock())) {
                var history = recent.remove(address);
                if (history == null) history = new ArrayDeque<>();
                if (recent.size() >= 4096) recent.pollFirstEntry();
                while (!history.isEmpty() && now - history.peekFirst() >= 200) history.removeFirst();
                if (history.size() >= rules.networkPrompt()) history.removeFirst();
                history.addLast(now);
                recent.put(address, history);
                concentrated = history.size() >= rules.networkPrompt();
            }
        }
        if (joins.size() < rules.challengeAt() && !concentrated) return;
        spikes++;
        plugin.joinAlert(concentrated, rules.enforce());
        if (rules.enforce()) request(p, now);
    }

    boolean request(Player p, long now) {
        if (!plugin.rules().enforce() || !plugin.rules().bots() || p.hasPermission("kord.bypass")
                || pending(p.getUniqueId())) return false;
        Question q = Question.create(now, 0);
        waiting.put(p.getUniqueId(), q);
        prompt(p, q);
        return true;
    }

    boolean pending(UUID id) { return waiting.containsKey(id); }
    void leave(UUID id) { waiting.remove(id); }
    void reset() { waiting.clear(); recent.clear(); joins.clear(); spikes = verified = failed = 0; }
    String summary() {
        return spikes + " joins during spikes • " + waiting.size() + " pending • "
                + verified + " verified • " + failed + " expired or failed";
    }

    void tick(long now) {
        if (now % 20 == 0)
            while (!recent.isEmpty() && now - recent.firstEntry().getValue().peekLast() >= 200) recent.pollFirstEntry();
        if (waiting.isEmpty() || now % 20 != 0) return;
        waiting.forEach((id,q) -> {
            Player p = Bukkit.getPlayer(id);
            if (p == null) { leave(id); return; }
            if (now - q.start >= 900) reject(p);
            else if (now % 200 == 0 && now - q.start >= 100) prompt(p, q);
        });
    }

    private void reject(Player p) {
        failed++;
        p.kick(Component.text("Kord • Verification expired. Reconnect and select the requested word."));
    }

    private void prompt(Player p, Question q) {
        var options = new ArrayList<>(WORDS);
        Collections.shuffle(options);
        var bridge = plugin.session(p).bridge;
        UUID id = p.getUniqueId();
        if (bridge != null && plugin.rules().bedrock().forms()) {
            // Wait for the translated client to finish loading. A stale answer
            // must never resolve a newer challenge or another session.
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (waiting.get(id) != q) return;
                bridge.show(id, q.answer, options, choice -> {
                    if (!plugin.isEnabled()) return;
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (waiting.get(id) == q && p.isOnline()) answer(p, new String[]{choice});
                    });
                });
            }, 15L);
        }
        Component message = Component.text("Kord • Join check", NamedTextColor.AQUA)
                .append(Component.text("\nSelect " + q.answer.toUpperCase(Locale.ROOT)
                        + " below or type /kordverify " + q.answer + ".\n", NamedTextColor.WHITE));
        for (String word : options) {
            message = message.append(Component.text("[" + word + "] ", NamedTextColor.GREEN)
                    .clickEvent(ClickEvent.runCommand("/kordverify " + word)));
        }
        p.sendMessage(message);
    }

    void answer(Player p, String[] args) {
        UUID id = p.getUniqueId();
        Question q = waiting.get(id);
        if (q == null) {
            p.sendMessage(Component.text("Kord • No verification pending."));
        } else if (args.length != 1) {
            prompt(p, q);
        } else if (args[0].equalsIgnoreCase(q.answer)) {
            leave(id);
            verified++;
            p.sendMessage(Component.text("Kord • Verified. Welcome!", NamedTextColor.GREEN));
        } else if (q.failures >= 2) {
            reject(p);
        } else {
            Question next = Question.create(q.start, q.failures + 1);
            waiting.put(id, next);
            prompt(p, next);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void command(PlayerCommandPreprocessEvent e) {
        if (!pending(e.getPlayer().getUniqueId())) return;
        String name = e.getMessage().split(" ", 2)[0];
        if (name.startsWith("/")) name = name.substring(1);
        if (!name.equalsIgnoreCase("kordverify") && !name.equalsIgnoreCase("kord:kordverify"))
            e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void interact(PlayerInteractEvent e) { if (pending(e.getPlayer().getUniqueId())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST)
    public void entity(PlayerInteractEntityEvent e) { if (pending(e.getPlayer().getUniqueId())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST)
    public void entityAt(PlayerInteractAtEntityEvent e) { entity(e); }
    @EventHandler(priority = EventPriority.LOWEST)
    public void place(BlockPlaceEvent e) { if (pending(e.getPlayer().getUniqueId())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST)
    public void mine(BlockBreakEvent e) { if (pending(e.getPlayer().getUniqueId())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST)
    public void fight(EntityDamageByEntityEvent e) { if (pending(e.getDamager().getUniqueId())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST)
    public void projectile(ProjectileLaunchEvent e) {
        if (e.getEntity().getShooter() instanceof Player p && pending(p.getUniqueId())) e.setCancelled(true);
    }
    @EventHandler(priority = EventPriority.LOWEST)
    public void click(InventoryClickEvent e) { if (pending(e.getWhoClicked().getUniqueId())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.LOWEST)
    public void drop(PlayerDropItemEvent e) { if (pending(e.getPlayer().getUniqueId())) e.setCancelled(true); }
}
