package uk.co.getkord;

import static org.junit.jupiter.api.Assertions.*;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.io.File;
import java.net.InetAddress;
import java.nio.file.Files;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.FluidCollisionMode;
import org.bukkit.block.BlockFace;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

class KordTest {
    ServerMock server;
    Arena world;
    Kord plugin;
    PlayerMock player;
    File config;

    @BeforeEach void start() {
        server = MockBukkit.mock();
        world = new Arena();
        world.setName("arena");
        server.addWorld(world);
        plugin = MockBukkit.load(Kord.class);
        player = arenaPlayer("Builder");
        // MockBukkit otherwise randomises the player address and can consume
        // one of the login test's 192.0.2.1 tokens during fixture setup.
        player.setAddress(new java.net.InetSocketAddress("198.51.100.30", 25565));
        server.addPlayer(player);
        player.setGameMode(GameMode.SURVIVAL);
        player.setLocation(new Location(world, .5, 70, .5));
        config = new File(plugin.getDataFolder(), "config.yml");
    }

    @AfterEach void end() { MockBukkit.unmock(); }

    private PlayerMock arenaPlayer(String name) {
        return new PlayerMock(server, name) {
            @Override public boolean isInLava() { return false; }
            @Override public boolean wouldCollideUsing(BoundingBox box) { return box.getMinY() < 70; }
            @Override public boolean collidesAt(Location pos) { return pos.getY() < 70; }
        };
    }

    // MockBukkit has no block ray tracer. Model an optional north-facing wall at z=2.
    static class Arena extends WorldMock {
        boolean wall;
        @Override public RayTraceResult rayTraceBlocks(io.papermc.paper.math.Position start, Vector direction,
                double length, FluidCollisionMode fluids, boolean ignorePassable,
                java.util.function.Predicate<? super org.bukkit.block.Block> filter) {
            var blocked = rayTraceBlocks(new Location(this,start.x(),start.y(),start.z()), direction, length, fluids, ignorePassable);
            return blocked != null && filter.test(blocked.getHitBlock()) ? blocked : null;
        }
        @Override public RayTraceResult rayTraceBlocks(Location start, Vector direction, double length,
                FluidCollisionMode fluids, boolean ignorePassable) {
            if (!wall || direction.getZ() <= 0) return null;
            double t = (2 - start.getZ()) / direction.getZ();
            if (t < 0 || t > length) return null;
            Vector hit = start.toVector().add(direction.clone().multiply(t));
            return new RayTraceResult(hit, getBlockAt(hit.getBlockX(), hit.getBlockY(), 2), BlockFace.NORTH);
        }
    }

    void set(String path, Object value) throws Exception {
        var yaml = YamlConfiguration.loadConfiguration(config);
        yaml.set(path, value);
        yaml.save(config);
        assertTrue(server.dispatchCommand(server.getConsoleSender(), "kord reload"));
    }

    @Test void defaultPolicyAndStaffCommands() {
        assertTrue(plugin.isEnabled());
        assertTrue(plugin.rules().enforce());
        assertFalse(player.hasPermission("kord.staff"));
        player.setOp(true);
        assertFalse(player.hasPermission("kord.bypass"));
        assertTrue(player.performCommand("kord alerts"));
        assertTrue(plugin.session(player).muted);
        assertTrue(player.performCommand("kord status"));
        assertTrue(player.performCommand("kord inspect Builder"));
    }

    @Test void invalidReloadPreservesCurrentPolicy() throws Exception {
        set("mode", "monitor");
        assertFalse(plugin.rules().enforce());
        Settings previous = plugin.rules();
        set("combat.attacks-per-second", -10);
        assertSame(previous, plugin.rules());
        Files.writeString(config.toPath(), "mode: [");
        assertTrue(server.dispatchCommand(server.getConsoleSender(), "kord reload"));
        assertSame(previous, plugin.rules());
    }

    @Test void remoteBreakCancelledButLocalCreativeExempt() {
        BlockBreakEvent event = new BlockBreakEvent(world.getBlockAt(0, 70, 15), player);
        server.getPluginManager().callEvent(event);
        assertTrue(event.isCancelled());
        assertEquals(1, plugin.session(player).flags);
        player.setGameMode(GameMode.CREATIVE);
        event = new BlockBreakEvent(world.getBlockAt(0, 70, 15), player);
        server.getPluginManager().callEvent(event);
        assertFalse(event.isCancelled());
    }

    @Test void monitorRecordsWithoutInterfering() throws Exception {
        set("mode", "monitor");
        BlockBreakEvent event = new BlockBreakEvent(world.getBlockAt(0, 70, 14), player);
        server.getPluginManager().callEvent(event);
        assertFalse(event.isCancelled());
        assertEquals(1, plugin.session(player).flags);
        for (int i = 0; i < 20; i++) assertEquals(AsyncPlayerPreLoginEvent.Result.ALLOWED, login());
    }

    private AsyncPlayerPreLoginEvent.Result login() throws Exception {
        var event = new AsyncPlayerPreLoginEvent("User", InetAddress.getByName("192.0.2.1"), UUID.randomUUID());
        plugin.onLogin(event);
        return event.getLoginResult();
    }

    @Test void loginAndCommandFlood() throws Exception {
        for (int i = 0; i < plugin.rules().address(); i++)
            assertEquals(AsyncPlayerPreLoginEvent.Result.ALLOWED, login());
        assertEquals(AsyncPlayerPreLoginEvent.Result.KICK_OTHER, login());
        PlayerCommandPreprocessEvent event = null;
        for (int i = 0; i < 10; i++) {
            event = new PlayerCommandPreprocessEvent(player, "/help");
            server.getPluginManager().callEvent(event);
        }
        assertTrue(event.isCancelled());
    }

    @Test void distantAttackRejected() {
        var other = server.addPlayer("Distant");
        other.setLocation(new Location(world, .5, 70, 15));
        var event = new PrePlayerAttackEntityEvent(player, other, true);
        server.getPluginManager().callEvent(event);
        assertTrue(event.isCancelled());
    }

    private void duel(boolean translated, boolean enforce) throws Exception {
        if (!enforce) set("mode", "monitor");
        var s = plugin.session(player);
        if (translated) s.bridge = new TestBridge();
        var target = new PlayerMock(server, "Opponent");
        var events = new Actions(plugin);
        int needed = translated ? 36 : 24;
        for (int i = 1; i <= needed; i++) {
            server.getScheduler().performTicks(3);
            float yaw = (i % 12) * 4 - 22;
            var origin = new Location(world, 8, 70, 8, yaw, 0);
            player.setLocation(origin);
            target.setLocation(origin.clone().add(origin.getDirection().multiply(2.6)));
            var e = new PrePlayerAttackEntityEvent(player, target, true);
            events.handleAttack(e, plugin.tick() * 50);
            assertEquals(enforce && i == needed, e.isCancelled(), "attack " + i);
        }
        assertEquals(needed / 12, s.pvp.evidence().streak());
        assertEquals(enforce ? 30 : 0, s.pvp.remaining(plugin.tick()));
        assertTrue(s.notes().iterator().next().text().startsWith("PvPBot "));
    }

    @Test void javaDuelPausesOnlyOnSecondWindow() throws Exception { duel(false, true); }
    @Test void translatedDuelWaitsForThirdWindow() throws Exception { duel(true, true); }
    @Test void monitoredDuelReportsWithoutBlocking() throws Exception { duel(false, false); }

    @Test void sustainedGlideAppearsInStaffEvidenceWithoutSetback() {
        server.getScheduler().performTicks(30);
        player.setGliding(true);
        for (int i = 0; i < 5; i++) {
            player.setLocation(new Location(world, 24*i, 80, 0));
            server.getScheduler().performTicks(5);
        }
        assertEquals(96, player.getLocation().getX());
        assertTrue(plugin.session(player).notes().iterator().next().text().startsWith("GlideSpeed review"));
    }

    @Test void flightDuringJoinGraceReturnsToRecordedSupportAndCannotRenewGrace() {
        var s = plugin.session(player);
        world.loadChunk(0,0);
        server.getScheduler().performTicks(2);
        assertNotNull(s.ground);
        player.setLocation(new Location(world, .5, 74, .5));
        server.getScheduler().performTicks(30);
        assertEquals(70, player.getLocation().getY());
        assertEquals(1, s.returns);
        assertTrue(s.graceUntil <= plugin.tick());
        for (int i=0; i<3; i++) {
            player.setLocation(new Location(world, .5, 72.7, .5));
            server.getScheduler().performTicks(1);
            assertEquals(70, player.getLocation().getY());
        }
        assertEquals(4, s.returns);
        assertTrue(s.notes().iterator().next().text().startsWith("Flight returned to ground"));
    }

    @Test void missingGroundRequiresDescentEvenIfPlayerIgnoresVelocity() {
        var s = plugin.session(player);
        player.setLocation(new Location(world, .5, 88, .5));
        server.getScheduler().performTicks(51);
        assertNull(s.ground);
        assertTrue(s.recovering);
        assertEquals(0, s.returns);
        var sky = player.getLocation();
        for (int i=0; i<15; ++i) {
            var e = new PlayerMoveEvent(player, sky, sky.clone().add(.3, i % 2 * .1, 0));
            server.getPluginManager().callEvent(e);
            assertTrue(e.isCancelled());
            server.getScheduler().performTicks(1);
        }
        var down = new PlayerMoveEvent(player, sky, sky.clone().subtract(0, .4, 0));
        server.getPluginManager().callEvent(down);
        assertFalse(down.isCancelled());
        player.setLocation(new Location(world, .5, 70, .5));
        server.getScheduler().performTicks(1);
        assertFalse(s.recovering);
    }

    @Test void jumpAfterIntermediateLandingRestartsAirHistory() {
        world.loadChunk(0,0);
        server.getScheduler().performTicks(31);
        for (int jump = 0; jump < 8; jump++) {
            var floor = new Location(world, .5, 70, .5);
            var e = new PlayerMoveEvent(player, floor, floor.clone().add(.12,.42,0));
            server.getPluginManager().callEvent(e);
            assertFalse(e.isCancelled());
            for (double dy : new double[]{.42, .75, 1, 1.17, 1.25, 1.25, 1.17, 1, .77, .46, .08}) {
                player.setLocation(floor.clone().add(0, dy, 0));
                server.getScheduler().performTicks(1);
            }
        }
        assertEquals(0, plugin.session(player).flags);
    }

    @Test void repeatedImpossibleHitsCountAsBotEvidenceAndStopNextValidSwing() {
        var victim = new PlayerMock(server, "Rival");
        victim.setLocation(new Location(world, .5, 70, -2));
        for(int i=0; i<6; ++i) {
            server.getScheduler().performTicks(3);
            var attack = new PrePlayerAttackEntityEvent(player, victim, true);
            server.getPluginManager().callEvent(attack);
            assertTrue(attack.isCancelled());
        }
        var s = plugin.session(player);
        assertEquals(1, s.pvp.signals());
        assertEquals(30, s.pvp.remaining(plugin.tick()));
        victim.setLocation(new Location(world, .5,70,3));
        var next = new PrePlayerAttackEntityEvent(player, victim, true);
        server.getPluginManager().callEvent(next);
        assertTrue(next.isCancelled());
    }

    @Test void staffMayVerifyASinglePlayerAndMonitorModeCannot() throws Exception {
        assertTrue(server.dispatchCommand(server.getConsoleSender(), "kord verify Builder"));
        var held = new PlayerCommandPreprocessEvent(player, "/help");
        server.getPluginManager().callEvent(held);
        assertTrue(held.isCancelled());
        set("mode","monitor");
        assertTrue(server.dispatchCommand(server.getConsoleSender(), "kord verify Builder"));
        var free = new PlayerCommandPreprocessEvent(player, "/help");
        server.getPluginManager().callEvent(free);
        assertFalse(free.isCancelled());
    }

    @Test void concentratedJoinsPromptBeforeTheGlobalThresholdAndExpire() {
        var gate = new JoinChallenges(plugin);
        for (int i=1;i<=3;i++) {
            gate.join(player, i, plugin.rules());
            assertEquals(i == 3, gate.pending(player.getUniqueId()));
        }
        gate.leave(player.getUniqueId());
        gate.tick(220);
        gate.join(player, 221, plugin.rules());
        assertFalse(gate.pending(player.getUniqueId()));
    }

    @Test void pvpHoldCancelsMeleeAndIsClearedOnReload() throws Exception {
        var target = arenaPlayer("Target");
        server.addPlayer(target);
        target.setLocation(new Location(world, .5, 70, 3));
        player.setOp(true);
        // Seed a deterministic pair of evidence windows, then dispatch a real mock event.
        server.getScheduler().performTicks(26);
        var s = plugin.session(player);
        for (int i = 0; i < 24; i++)
            s.pvp.strike(new PvpDetector.Strike(i + 3, (i + 3) * 50, target.getUniqueId(), i * 4, 0, 0, 2, 40), false, 30);
        assertEquals(30, s.pvp.remaining(plugin.tick()));
        var attack = new PrePlayerAttackEntityEvent(player, target, true);
        server.getPluginManager().callEvent(attack);
        assertTrue(attack.isCancelled());
        assertTrue(player.performCommand("kord inspect Builder"));
        set("mode", "monitor");
        assertEquals(0, s.pvp.remaining(plugin.tick()));
        attack = new PrePlayerAttackEntityEvent(player, target, true);
        server.getPluginManager().callEvent(attack);
        assertFalse(attack.isCancelled());
    }

    @Test void wideMissesNeedThreeDistinctTicksAndRespectTouchControls() {
        var target = arenaPlayer("Side");
        server.addPlayer(target);
        target.setLocation(new Location(world, 3, 70, .5));
        for (int i = 0; i < 3; i++) {
            server.getScheduler().performTicks(2);
            var hit = new PrePlayerAttackEntityEvent(player, target, true);
            server.getPluginManager().callEvent(hit);
            assertEquals(i == 2, hit.isCancelled());
        }
        plugin.session(player).bridge = new TestBridge();
        var touch = new PrePlayerAttackEntityEvent(player, target, true);
        server.getPluginManager().callEvent(touch);
        assertFalse(touch.isCancelled());
    }

    @Test void upgradeLoadsNewDefaultsFromOldConfig() throws Exception {
        var yaml = YamlConfiguration.loadConfiguration(config);
        yaml.set("combat.pvp-bots", null);
        yaml.set("combat.pvp-hold-ticks", null);
        yaml.set("mode", "monitor");
        yaml.save(config);
        assertTrue(server.dispatchCommand(server.getConsoleSender(), "kord reload"));
        assertFalse(plugin.rules().enforce());
        assertTrue(plugin.rules().pvp().bots());
        assertEquals(30, plugin.rules().pvp().hold());
    }

    @Test void localLegitimateBreakAllowed() {
        world.wall = true;
        var block = world.getBlockAt(0, 71, 2);
        block.setType(Material.STONE);
        var event = new BlockBreakEvent(block, player);
        server.getPluginManager().callEvent(event);
        assertFalse(event.isCancelled());
        assertEquals(0, plugin.session(player).flags);
    }

    @Test void occludedBlockAndAttackBlockedButExposedAttackAllowed() {
        world.wall = true;
        var event = new BlockBreakEvent(world.getBlockAt(0, 71, 3), player);
        server.getPluginManager().callEvent(event);
        assertTrue(event.isCancelled());
        var other = server.addPlayer("Nearby");
        other.setLocation(new Location(world, .5, 70, 3));
        var attack = new PrePlayerAttackEntityEvent(player, other, true);
        server.getPluginManager().callEvent(attack);
        assertTrue(attack.isCancelled());
        world.wall = false;
        attack = new PrePlayerAttackEntityEvent(player, other, true);
        server.getPluginManager().callEvent(attack);
        assertFalse(attack.isCancelled());
    }

    @Test void invalidPitchCancelled() {
        var from = player.getLocation();
        var to = from.clone();
        to.setPitch(120);
        var event = new PlayerMoveEvent(player, from, to);
        server.getPluginManager().callEvent(event);
        assertTrue(event.isCancelled());
    }

    @Test void jumpAndSpeedChecksRespectSpawnGrace() {
        var from = player.getLocation();
        var to = from.clone().add(0, 4, 0);
        var event = new PlayerMoveEvent(player, from, to);
        server.getPluginManager().callEvent(event);
        assertFalse(event.isCancelled());
        server.getScheduler().performTicks(40);
        event = new PlayerMoveEvent(player, from, to);
        server.getPluginManager().callEvent(event);
        assertTrue(event.isCancelled());
        event = new PlayerMoveEvent(player, from, from.clone().add(4, 0, 0));
        server.getPluginManager().callEvent(event);
        assertTrue(event.isCancelled());
    }

    @Test void joinChallengeHoldsThenReleasesPlayer() throws Exception {
        set("bots.challenge-at", 2);
        server.addPlayer("Early");
        var late = server.addPlayer("Late");
        var command = new PlayerCommandPreprocessEvent(late, "/help");
        server.getPluginManager().callEvent(command);
        assertTrue(command.isCancelled());
        var action = new BlockBreakEvent(world.getBlockAt(0, 70, 2), late);
        server.getPluginManager().callEvent(action);
        assertTrue(action.isCancelled());
        String message;
        do {
            message = late.nextMessage();
            assertNotNull(message);
        } while (!message.contains("/kordverify "));
        String answer = message.split("/kordverify ")[1].split("[.]")[0];
        assertTrue(answer.matches("[a-z]+"), message);
        var typed = new PlayerCommandPreprocessEvent(late, "/kordverify " + answer);
        server.getPluginManager().callEvent(typed);
        assertFalse(typed.isCancelled());
        assertTrue(late.performCommand("kordverify " + answer));
        String result = late.nextMessage();
        assertTrue(result != null && result.contains("Verified"), message + " got " + result);
        command = new PlayerCommandPreprocessEvent(late, "/help");
        server.getPluginManager().callEvent(command);
        assertFalse(command.isCancelled());
    }

    @Test void challengeWindowExpiresAndMonitorDoesNotRestrict() throws Exception {
        set("bots.challenge-at", 2);
        var gate = new JoinChallenges(plugin);
        gate.join(player, 1, plugin.rules());
        gate.join(player, 201, plugin.rules());
        assertFalse(gate.pending(player.getUniqueId()));
        gate.join(player, 202, plugin.rules());
        assertTrue(gate.pending(player.getUniqueId()));
        gate.leave(player.getUniqueId());
        set("mode", "monitor");
        gate.join(player, 203, plugin.rules());
        assertFalse(gate.pending(player.getUniqueId()));
    }

    @Test void hiddenPlayersReappearWhenTheWallIsGone() throws Exception {
        set("freecam.conceal-players", true);
        var observer = new Concealment(plugin);
        var distant = server.addPlayer("Hidden");
        player.setLocation(new Location(world, 5, 70, 1));
        distant.setLocation(new Location(world, 5, 70, 13));
        world.loadChunk(0,0);
        var online = java.util.List.<org.bukkit.entity.Player>of(player, distant);
        world.wall = true;
        for (int x = 4; x <= 6; x++)
            for (int y = 69; y <= 73; y++) world.getBlockAt(x, y, 2).setType(Material.STONE);
        assertFalse(Geometry.visible(player.getEyeLocation(), distant.getBoundingBox(), null, true));
        for (int i = 0; i <= 7; i++) observer.tick(online, plugin.rules(), i);
        assertFalse(player.canSee(distant));
        world.wall = false;
        observer.tick(online, plugin.rules(), 8);
        assertTrue(player.canSee(distant));
    }

    private static final class TestBridge implements Bedrock.Bridge {
        UUID account;
        Runnable chooseCorrect;
        public String name() { return "Test bridge"; }
        public boolean identifies(UUID id) { return id.equals(account); }
        public boolean show(UUID id, String word, java.util.List<String> options,
                            java.util.function.Consumer<String> response) {
            assertEquals(account, id);
            assertTrue(options.contains(word));
            chooseCorrect = () -> response.accept(word);
            return true;
        }
    }

    @Test void bedrockFormAnswersAndStaleResponses() throws Exception {
        set("bots.challenge-at", 1);
        var bridge = new TestBridge();
        bridge.account = player.getUniqueId();
        var clients = new Bedrock(java.util.List.of(bridge));
        assertNull(clients.identify(UUID.randomUUID()));
        plugin.session(player).bridge = clients.identify(player.getUniqueId());
        var gate = new JoinChallenges(plugin);
        gate.join(player, 0, plugin.rules());
        server.getScheduler().performTicks(16);
        assertNotNull(bridge.chooseCorrect);
        Runnable stale = bridge.chooseCorrect;
        gate.leave(player.getUniqueId());
        gate.join(player, 16, plugin.rules());
        stale.run();
        server.getScheduler().performTicks(16);
        assertTrue(gate.pending(player.getUniqueId()));
        bridge.chooseCorrect.run();
        server.getScheduler().performTicks(2);
        assertFalse(gate.pending(player.getUniqueId()));
    }

    @Test void translatedPlayersKeepDistanceAndWallChecks() {
        var s = plugin.session(player);
        assertEquals("Java", s.edition());
        assertTrue(plugin.checkFacing(player));
        assertEquals(0, plugin.reachPadding(player));
        s.bridge = new TestBridge();
        assertTrue(s.bedrock());
        assertFalse(plugin.checkFacing(player));
        assertEquals(.2, plugin.reachPadding(player));
        var target = server.addPlayer("Java");
        target.setLocation(new Location(world, .5, 70, 3));
        var open = new PrePlayerAttackEntityEvent(player, target, true);
        server.getPluginManager().callEvent(open);
        assertFalse(open.isCancelled());
        world.wall = true;
        var wall = new PrePlayerAttackEntityEvent(player, target, true);
        server.getPluginManager().callEvent(wall);
        assertTrue(wall.isCancelled());
        world.wall = false;
        target.setLocation(new Location(world, .5, 70, 8));
        var distant = new PrePlayerAttackEntityEvent(player, target, true);
        server.getPluginManager().callEvent(distant);
        assertTrue(distant.isCancelled());
        var remoteBlock = new BlockBreakEvent(world.getBlockAt(1, 71, 12), player);
        server.getPluginManager().callEvent(remoteBlock);
        assertTrue(remoteBlock.isCancelled());
    }

    @Test void bedrockMotionAllowanceIsBoundedAndDoesNotAlterJava() {
        server.getScheduler().performTicks(40);
        var from = player.getLocation();
        var event = new PlayerMoveEvent(player, from, from.clone().add(1.72, 0, 0));
        server.getPluginManager().callEvent(event);
        assertTrue(event.isCancelled());
        plugin.session(player).bridge = new TestBridge();
        plugin.session(player).resetMotion(0);
        var translated = new PlayerMoveEvent(player, from, from.clone().add(1.72, 0, 0));
        server.getPluginManager().callEvent(translated);
        assertFalse(translated.isCancelled());
        var excessive = new PlayerMoveEvent(player, from, from.clone().add(4, 0, 0));
        server.getPluginManager().callEvent(excessive);
        assertTrue(excessive.isCancelled());
    }

    @Test void scheduledTasksRun() {
        world.loadChunk(0, 0);
        server.getScheduler().performTicks(50);
        assertEquals(50, plugin.tick());
        assertEquals(0, plugin.session(player).flags);
        assertTrue(world.isChunkLoaded(0, 0));
        assertEquals(70, plugin.session(player).ground.getY());
        player.setLocation(new Location(world, .5, 74, .5));
        server.getScheduler().performTicks(1);
        assertEquals(1, plugin.session(player).flags);
        assertEquals(70, player.getLocation().getY());
    }
}
