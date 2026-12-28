package uk.co.getkord;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

public class Kord extends JavaPlugin implements Listener {
    private record Policy(Settings settings, BotGuard guard) {}
    private volatile Policy policy;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Concealment concealment = new Concealment(this);
    private final Movement movement = new Movement(this);
    private final JoinChallenges challenges = new JoinChallenges(this);
    private volatile Bedrock crossplay = new Bedrock(List.of());
    private long tick, total, lastJoins, lastMessages;
    private long lastSpike = -100;

    void joinAlert(boolean concentrated, boolean enforcing) {
        if (tick - lastSpike < 60) return;
        lastSpike = tick;
        alert("Join spike • " + (concentrated ? "same address" : "server wide")
                + (enforcing ? " • verification requested" : " • observed"));
    }

    @Override public void onEnable() {
        saveDefaultConfig();
        try {
            configure();
        } catch (IOException | InvalidConfigurationException | IllegalArgumentException e) {
            throw new IllegalStateException("Invalid Kord configuration", e);
        }
        var manager = getServer().getPluginManager();
        crossplay = Bedrock.discover(name -> {
            var plugin = manager.getPlugin(name);
            return plugin != null && plugin.isEnabled() ? plugin.getClass().getClassLoader() : null;
        }, getLogger()::warning);
        for (Player p : Bukkit.getOnlinePlayers()) session(p).bridge = crossplay.identify(p.getUniqueId());
        getLogger().info(crossplay.status());
        manager.registerEvents(this, this);
        manager.registerEvents(movement, this);
        manager.registerEvents(challenges, this);
        manager.registerEvents(new Actions(this), this);
        manager.registerEvents(new ExtraActions(this), this);
        getServer().getScheduler().runTaskTimer(this, this::sample, 1L, 1L);
        getLogger().info("Kord active in " + mode() + " mode.");
    }

    private void configure() throws IOException, InvalidConfigurationException {
        YamlConfiguration config = new YamlConfiguration();
        config.load(new File(getDataFolder(), "config.yml"));
        try (var reader = new InputStreamReader(Objects.requireNonNull(getResource("config.yml")), StandardCharsets.UTF_8)) {
            config.setDefaults(YamlConfiguration.loadConfiguration(reader));
        }
        Settings next = Settings.parse(config);
        concealment.restoreAll();
        policy = new Policy(next, new BotGuard(next));
        challenges.reset();
        lastJoins = lastMessages = 0;
        for (Player p : Bukkit.getOnlinePlayers()) session(p).resetContext(tick + 20);
    }

    @Override public void onDisable() {
        concealment.restoreAll();
        sessions.clear();
        challenges.reset();
    }

    private void sample() {
        tick++;
        challenges.tick(tick);
        Settings settings = rules();
        if (settings.movement() || settings.combat()) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (settings.combat()) session(p).targets.record(tick, p.getBoundingBox());
                if (settings.movement()) movement.sample(p);
            }
        }
        if (settings.conceal() && settings.enforce()) {
            concealment.tick(List.copyOf(Bukkit.getOnlinePlayers()), settings, tick);
        }
        if (tick % 100 == 0) {
            BotGuard guard = policy.guard;
            guard.prune(millis());
            long joins = guard.loginFlags(), messages = guard.chatFlags();
            if (joins > lastJoins || messages > lastMessages) {
                alert("Bot guard • " + (joins - lastJoins) + " logins, " + (messages - lastMessages)
                        + " chat messages flagged in 5s (" + mode() + ")");
            }
            lastJoins = joins;
            lastMessages = messages;
        }
    }

    static long millis() { return System.nanoTime() / 1_000_000L; }
    Settings rules() { return policy.settings; }
    long tick() { return tick; }
    private String mode() { return rules().enforce() ? "enforce" : "monitor"; }
    Session session(Player p) { return sessions.computeIfAbsent(p.getUniqueId(), id -> new Session()); }
    double reachPadding(Player p) { return session(p).bedrock() ? rules().bedrock().reach() : 0; }
    boolean checkFacing(Player p) { return !session(p).bedrock() || rules().bedrock().facing(); }
    static boolean exempt(Player p) {
        return p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR
                || p.hasPermission("kord.bypass");
    }

    boolean block(Player p, String check, String detail) {
        note(p, check, detail, rules().enforce() ? "blocked" : "observed");
        return rules().enforce();
    }

    void note(Player p, String check, String detail, String action) {
        total++;
        if (session(p).record(tick, check, action + " • " + detail, rules().cooldown() * 20)) {
            alert(p.getName() + " • " + check + " • " + detail + " (" + action + ")");
        }
    }

    private static void send(CommandSender who, String message) {
        who.sendMessage(Component.text("Kord ", NamedTextColor.AQUA)
                .append(Component.text(message, NamedTextColor.GRAY)));
    }

    private void alert(String text) {
        if (rules().console()) getLogger().info(text);
        for (Player staff : Bukkit.getOnlinePlayers()) {
            if (staff.hasPermission("kord.staff") && !session(staff).muted) send(staff, text);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onLogin(AsyncPlayerPreLoginEvent event) {
        if (event.getLoginResult() != AsyncPlayerPreLoginEvent.Result.ALLOWED) return;
        Policy active = policy;
        var address = event.getAddress();
        UUID localBridge = active.settings.bots() && address.isLoopbackAddress()
                && crossplay.identify(event.getUniqueId()) != null ? event.getUniqueId() : null;
        var decision = active.guard.login(address, localBridge, millis());
        if (decision != BotGuard.Verdict.ALLOW && active.settings.enforce()) {
            event.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER,
                    Component.text("Kord • Too many connections. Please try again in a few seconds."));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        Policy active = policy;
        if (!active.settings.bots()) return;
        if (challenges.pending(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        String plain = PlainTextComponentSerializer.plainText().serialize(event.message());
        var result = active.guard.message(event.getPlayer().getUniqueId(), plain, millis());
        if (result != BotGuard.Verdict.ALLOW && active.settings.enforce()) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCommandSpam(PlayerCommandPreprocessEvent event) {
        Player p = event.getPlayer();
        if (rules().bots() && !p.hasPermission("kord.bypass")
                && !session(p).commands.event(tick, rules().commands())
                && block(p, "Commands", "command flood")) event.setCancelled(true);
    }

    @EventHandler public void onJoin(PlayerJoinEvent event) {
        Player p = event.getPlayer();
        Session s = session(p);
        s.bridge = crossplay.identify(p.getUniqueId());
        s.resetContext(tick + 30);
        challenges.join(p, tick, rules());
    }
    @EventHandler public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        concealment.forget(id);
        challenges.leave(id);
        sessions.remove(id);
    }

    @Override public boolean onCommand(CommandSender who, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("kordverify")) {
            if (who instanceof Player p) challenges.answer(p, args);
            return true;
        }
        if (!who.hasPermission("kord.staff")) return true;
        String action = args.length == 0 ? "status" : args[0].toLowerCase(Locale.ROOT);
        switch (action) {
            case "status" -> {
                send(who, "v" + getPluginMeta().getVersion() + " • " + mode() + " • " + sessions.size()
                        + " players • " + total + " gameplay flags");
                send(who, policy.guard.loginFlags() + " login flags • " + policy.guard.chatFlags()
                        + " chat flags since configuration load");
                send(who, challenges.summary());
                send(who, sessions.values().stream().mapToInt(s -> s.pvp.signals()).sum()
                        + " PvP bot patterns in online sessions • " + sessions.values().stream()
                        .mapToInt(s -> s.returns).sum() + " confirmed ground returns");
                long count = sessions.values().stream().filter(Session::bedrock).count();
                send(who, crossplay.status() + " • " + count + " Bedrock, " + (sessions.size() - count) + " Java");
                send(who, "PvP bot checks " + (!rules().combat() || !rules().pvp().bots() ? "off"
                        : !rules().enforce() || rules().pvp().hold() == 0 ? "review only"
                        : "on • " + rules().pvp().hold() + " tick melee pause"));
            }
            case "alerts" -> {
                if (who instanceof Player p) {
                    Session session = session(p);
                    session.muted = !session.muted;
                    send(who, session.muted ? "Alerts muted for this session." : "Alerts on.");
                } else send(who, "Set alerts.console in config.yml for console alerts.");
            }
            case "verify" -> {
                if (!who.hasPermission("kord.verify")) { send(who, "Missing kord.verify."); break; }
                Player p = args.length == 2 ? Bukkit.getPlayerExact(args[1]) : null;
                if (p == null || who instanceof Player viewer && !viewer.canSee(p))
                    send(who, "Use /kord verify <online player>.");
                else if (challenges.request(p, tick)) send(who, "Verification sent to " + p.getName() + ".");
                else send(who, "Already pending, exempt, monitoring or bot guard disabled.");
            }
            case "inspect" -> {
                Player p = args.length == 2 ? Bukkit.getPlayerExact(args[1]) : null;
                if (p == null || who instanceof Player viewer && !viewer.canSee(p)) {
                    send(who, "Use /kord inspect <online player>.");
                } else {
                    Session s = session(p);
                    send(who, p.getName() + " • " + s.edition() + " • " + p.getPing() + " ms • " + s.flags + " gameplay flags");
                    send(who, "Movement • " + (!rules().movement() ? "off" : exempt(p) ? "exempt"
                            : p.getAllowFlight() ? "flight granted by server" : s.recovering ? "descent required"
                            : s.graceUntil > tick ? "grace" : s.ground == null ? "no ground saved" : "active")
                            + " • " + s.returns + " confirmed returns");
                    send(who, "PvP • " + s.pvp.progress() + "/12 samples • " + s.pvp.signals() + " bot patterns");
                    if (s.pvp.evidence() != null) send(who, "Last PvP window • " + s.pvp.evidence().describe());
                    if (s.pvp.remaining(tick) > 0) send(who, "Melee pause • " + s.pvp.remaining(tick) + " ticks left");
                    for (var note : s.notes()) send(who, (tick - note.tick()) / 20 + "s ago • " + note.text());
                }
            }
            case "reload" -> {
                if (!who.hasPermission("kord.reload")) {
                    send(who, "Missing kord.reload.");
                } else {
                    try {
                        configure();
                        send(who, "Reloaded in " + mode() + " mode.");
                    } catch (IOException | InvalidConfigurationException | IllegalArgumentException e) {
                        send(who, "Kept previous settings. " + e.getMessage());
                    }
                }
            }
            default -> { return false; }
        }
        return true;
    }

    @Override public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("kordverify")) return List.of();
        if (!sender.hasPermission("kord.staff")) return List.of();
        if (args.length == 1) return List.of("status", "alerts", "inspect", "verify", "reload").stream()
                .filter(s -> !s.equals("verify") || sender.hasPermission("kord.verify"))
                .filter(s -> !s.equals("reload") || sender.hasPermission("kord.reload"))
                .filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT))).toList();
        if (args.length == 2 && (args[0].equalsIgnoreCase("inspect")
                || args[0].equalsIgnoreCase("verify") && sender.hasPermission("kord.verify"))) return null;
        return List.of();
    }
}
