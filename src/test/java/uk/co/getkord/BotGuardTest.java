package uk.co.getkord;

import static org.junit.jupiter.api.Assertions.*;
import static uk.co.getkord.BotGuard.Verdict.*;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class BotGuardTest {
    private final YamlConfiguration config = YamlConfiguration.loadConfiguration(
            new InputStreamReader(getClass().getResourceAsStream("/config.yml"), StandardCharsets.UTF_8));
    private BotGuard guard() { return new BotGuard(Settings.parse(config)); }

    @Test void networkQuotaRecoversAndDoesNotStarveOtherNetworks() throws Exception {
        config.set("bots.logins-global", 8);
        BotGuard guard = guard();
        var ip = InetAddress.getByName("192.0.2.5");
        for (int i = 0; i < 6; i++) assertEquals(ALLOW, guard.login(ip, 0));
        for (int i = 0; i < 60; i++) assertEquals(ADDRESS, guard.login(ip, 0));
        assertEquals(ALLOW, guard.login(InetAddress.getByName("192.0.2.6"), 0));
        assertEquals(ALLOW, guard.login(ip, 2000));
        guard.prune(34000);
        assertEquals(0, guard.networkCount());
    }

    @Test void ipv6SharesPrefix() throws Exception {
        config.set("bots.logins-per-address", 1);
        BotGuard guard = guard();
        assertEquals(ALLOW, guard.login(InetAddress.getByName("2001:db8:1::1"), 1));
        assertEquals(ADDRESS, guard.login(InetAddress.getByName("2001:db8:1::5"), 2));
        assertEquals(ALLOW, guard.login(InetAddress.getByName("2001:db8:2::5"), 3));
    }

    @Test void loopbackBridgeUsesSeparateAccountsButRetainsGlobalLimit() throws Exception {
        config.set("bots.logins-per-address", 1);
        config.set("bots.logins-global", 3);
        var local = InetAddress.getLoopbackAddress();
        var remote = InetAddress.getByName("192.0.2.3");
        var one = UUID.randomUUID();
        var two = UUID.randomUUID();
        var guard = guard();
        assertEquals(ALLOW, guard.login(local, one, 0));
        assertEquals(ADDRESS, guard.login(local, one, 0));
        assertEquals(ALLOW, guard.login(local, two, 0));
        assertEquals(ALLOW, guard.login(remote, one, 0));
        assertEquals(ADDRESS, guard.login(remote, two, 0));
        assertEquals(SERVER, guard.login(local, UUID.randomUUID(), 0));
    }

    @Test void distributedBurstAndBoundedState() throws Exception {
        config.set("bots.logins-global", 3);
        BotGuard guard = guard();
        for (int i = 0; i < 20000; i++) {
            var addr = InetAddress.getByAddress(new byte[] {10, 1, (byte) (i >> 8), (byte) i});
            assertEquals(i < 3 ? ALLOW : SERVER, guard.login(addr, 1));
        }
        assertEquals(16384, guard.networkCount());
        assertEquals(19997, guard.loginFlags());
    }

    @Test void simultaneousLoginsAreAtomic() throws Exception {
        BotGuard guard = guard();
        var address = InetAddress.getByName("198.51.100.5");
        List<Callable<BotGuard.Verdict>> calls = new ArrayList<>();
        for (int i = 0; i < 200; i++) calls.add(() -> guard.login(address, 0));
        try (var pool = Executors.newFixedThreadPool(8)) {
            int allowed = 0;
            for (var result : pool.invokeAll(calls)) if (result.get() == ALLOW) allowed++;
            assertEquals(6, allowed);
        }
        assertEquals(194, guard.loginFlags());
    }

    @Test void shortGreetingsDontTriggerCampaignsAndNormalizedCopiesDo() {
        BotGuard guard = guard();
        for (int i = 0; i < 40; i++) assertEquals(ALLOW, guard.message(UUID.randomUUID(), "gg", 0));
        for (int i = 0; i < 3; i++) assertEquals(ALLOW, guard.message(UUID.randomUUID(), "same long advert", 0));
        assertEquals(CAMPAIGN, guard.message(UUID.randomUUID(), "ＳＡＭＥ! long advert...", 2));
        assertEquals(ALLOW, guard.message(UUID.randomUUID(), "same long advert", 10001));
    }

    @Test void repeatedSenderAndMessageFlood() {
        BotGuard guard = guard();
        var player = UUID.randomUUID();
        for (int i = 0; i < 2; i++) assertEquals(ALLOW, guard.message(player, "my test message", i));
        assertEquals(REPEAT, guard.message(player, "MY TEST MESSAGE", 3));
        for (int i = 0; i < 5; i++) assertEquals(ALLOW, guard.message(player, "hi", 4));
        assertEquals(CHAT_RATE, guard.message(player, "hi", 5));
        assertEquals(ALLOW, guard.message(player, "hi", 3000));
        assertEquals(2, guard.chatFlags());
    }

    @Test void disabledDoesNotAccumulateRecords() {
        config.set("bots.enabled", false);
        BotGuard guard = guard();
        var player = UUID.randomUUID();
        for (int i = 0; i < 100; i++) {
            assertEquals(ALLOW, guard.login(InetAddress.getLoopbackAddress(), i));
            assertEquals(ALLOW, guard.message(player, "a long string", i));
        }
        assertEquals(0, guard.networkCount());
    }

    @Test void rejectInvalidConfiguration() {
        config.set("movement.horizontal", Double.NaN);
        assertThrows(IllegalArgumentException.class, () -> Settings.parse(config));
        config.set("movement.horizontal", .4);
        config.set("bots.enabled", "perhaps");
        assertThrows(IllegalArgumentException.class, () -> Settings.parse(config));
    }
}
