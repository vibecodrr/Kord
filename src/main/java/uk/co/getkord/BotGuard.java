package uk.co.getkord;

import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.text.Normalizer;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/** Shared only by async login/chat handlers. No world or permission calls under the lock. */
final class BotGuard {
    enum Verdict { ALLOW, ADDRESS, SERVER, CHAT_RATE, REPEAT, CAMPAIGN }

    private static final Pattern NON_TEXT = Pattern.compile("[^\\p{L}\\p{N}]++");
    private final Settings rules;
    private final Budget global = new Budget();
    private final Cache<Network, Budget> networks = new Cache<>(16384);
    private final Cache<UUID, Sender> senders = new Cache<>(8192);
    private final Cache<String, Campaign> campaigns = new Cache<>(2048);
    private long loginFlags;
    private long chatFlags;

    BotGuard(Settings rules) {
        this.rules = rules;
    }

    Verdict login(InetAddress address, long now) {
        return login(address, null, now);
    }

    synchronized Verdict login(InetAddress address, UUID bridgeAccount, long now) {
        if (!rules.bots()) return Verdict.ALLOW;
        networks.expire(now - 30000);
        var bucket = networks.get(Network.of(address, bridgeAccount), now, Budget::new);
        // An address already over its share cannot drain the entire server's credit.
        if (!bucket.take(now, 1, rules.address(), rules.address() / 10000.0)) {
            loginFlags++;
            return Verdict.ADDRESS;
        }
        if (!global.take(now, 1, rules.global(), rules.global() / 10000.0)) {
            loginFlags++;
            return Verdict.SERVER;
        }
        return Verdict.ALLOW;
    }

    Verdict message(UUID player, String message, long now) {
        if (!rules.bots()) return Verdict.ALLOW;
        String sample = message.substring(0, Math.min(512, message.length()));
        String text = NON_TEXT.matcher(Normalizer.normalize(sample, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)).replaceAll("");
        synchronized (this) {
            senders.expire(now - 30000);
            campaigns.expire(now - 15000);
            Sender sender = senders.get(player, now, Sender::new);
            Verdict result = Verdict.ALLOW;
            if (!sender.rate.take(now, 1, rules.messages(), rules.messages() / 10000.0)) {
                result = Verdict.CHAT_RATE;
            } else if (text.length() >= 10) {
                if (text.equals(sender.last) && now - sender.at < 8000) sender.repeat++;
                else sender.repeat = 1;
                sender.last = text;
                sender.at = now;
                Campaign group = campaigns.get(text, now, Campaign::new);
                if (now - group.start >= 10000 || group.players.isEmpty()) {
                    group.players.clear();
                    group.start = now;
                }
                if (group.players.size() < rules.duplicates()) group.players.add(player);
                if (group.players.size() >= rules.duplicates()) result = Verdict.CAMPAIGN;
                else if (sender.repeat >= 3) result = Verdict.REPEAT;
            }
            if (result != Verdict.ALLOW) chatFlags++;
            return result;
        }
    }

    synchronized void prune(long now) {
        networks.expire(now - 30000);
        senders.expire(now - 30000);
        campaigns.expire(now - 15000);
    }

    synchronized long loginFlags() { return loginFlags; }
    synchronized long chatFlags() { return chatFlags; }
    synchronized int networkCount() { return networks.entries.size(); }

    private record Network(boolean v6, long value, UUID account) {
        static Network of(InetAddress address, UUID bridgeAccount) {
            // A co-located bridge may present all Bedrock sessions as localhost.
            if (address.isLoopbackAddress() && bridgeAccount != null) return new Network(false, 0, bridgeAccount);
            var bytes = ByteBuffer.wrap(address.getAddress());
            return bytes.remaining() == 16 ? new Network(true, bytes.getLong(), null)
                    : new Network(false, bytes.getInt(), null);
        }
    }
    private static final class Sender {
        final Budget rate = new Budget();
        long at;
        int repeat;
        String last;
    }
    private static final class Campaign {
        final Set<UUID> players = new HashSet<>();
        long start;
    }

    private static final class Cache<K,V> {
        record Entry<T>(long time, T item) {}
        final LinkedHashMap<K, Entry<V>> entries = new LinkedHashMap<>();
        final int limit;
        Cache(int limit) { this.limit = limit; }
        V get(K key, long now, java.util.function.Supplier<V> create) {
            Entry<V> old = entries.remove(key);
            if (entries.size() >= limit) entries.pollFirstEntry();
            V result = old == null ? create.get() : old.item();
            entries.put(key, new Entry<>(now, result));
            return result;
        }
        void expire(long before) {
            while (!entries.isEmpty() && entries.firstEntry().getValue().time() < before) {
                entries.pollFirstEntry();
            }
        }
    }
}
