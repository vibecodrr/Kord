package uk.co.getkord;

import java.util.Locale;
import org.bukkit.configuration.ConfigurationSection;

record Settings(boolean enforce, boolean movement, double horizontal, int hoverTicks, int velocityGrace,
                boolean protectFalls, boolean travelReview, boolean combat, double combatMargin, int attacks,
                boolean interactions, double blockMargin, int placements, int breaks, int inventory,
                boolean fastBreak, boolean sight, boolean conceal, int radius, int pairs,
                boolean bots, int address, int global, int challengeAt, int networkPrompt, int messages, int duplicates, int commands,
                int cooldown, boolean console, Crossplay bedrock, CombatRules pvp, Extra extra) {
    record CombatRules(boolean bots, int hold, boolean direction, boolean projectiles, boolean knockback) {}
    record Extra(boolean useTiming, boolean scaffold, boolean automation) {}
    record Crossplay(boolean forms, double speed, int hover, double reach, int mining,
                     boolean facing, boolean restoreFalls) {}
    static Settings parse(ConfigurationSection c) {
        String mode = c.getString("mode", "").toLowerCase(Locale.ROOT);
        if (!mode.equals("monitor") && !mode.equals("enforce")) {
            throw new IllegalArgumentException("mode must be enforce or monitor");
        }
        return new Settings(mode.equals("enforce"),
                flag(c, "movement.enabled"), decimal(c, "movement.horizontal", .2, 5),
                number(c, "movement.hover-ticks", 6, 120), number(c, "movement.velocity-grace", 0, 100),
                flag(c, "movement.protect-falls"), flag(c, "movement.travel-review"), flag(c, "combat.enabled"),
                decimal(c, "combat.reach-margin", 0, 3), number(c, "combat.attacks-per-second", 1, 100),
                flag(c, "interaction.enabled"), decimal(c, "interaction.reach-margin", 0, 3),
                number(c, "interaction.placements-per-second", 1, 100),
                number(c, "interaction.breaks-per-second", 1, 200),
                number(c, "interaction.inventory-clicks-per-second", 1, 200),
                flag(c, "interaction.fast-break"), flag(c, "freecam.line-of-sight"),
                flag(c, "freecam.conceal-players"), number(c, "freecam.radius", 12, 96),
                number(c, "freecam.pairs-per-tick", 1, 512), flag(c, "bots.enabled"),
                number(c, "bots.logins-per-address", 1, 10000), number(c, "bots.logins-global", 1, 100000),
                number(c, "bots.challenge-at", 0, 10000),
                number(c, "bots.challenge-per-address", 0, 1000),
                number(c, "bots.messages-per-10s", 1, 500), number(c, "bots.duplicate-senders", 2, 64),
                number(c, "bots.commands-per-second", 1, 200),
                number(c, "alerts.cooldown-seconds", 1, 300), flag(c, "alerts.console"),
                new Crossplay(flag(c, "bedrock.native-forms"), decimal(c, "bedrock.horizontal-multiplier", 1, 2),
                        number(c, "bedrock.extra-hover-ticks", 0, 30), decimal(c, "bedrock.extra-reach", 0, 1),
                        number(c, "bedrock.extra-mining-ticks", 0, 20), flag(c, "bedrock.check-facing"),
                        flag(c, "bedrock.restore-falls")),
                new CombatRules(flag(c, "combat.pvp-bots"), number(c, "combat.pvp-hold-ticks", 0, 100),
                        flag(c, "combat.check-direction"), flag(c, "combat.projectile-bursts"),
                        flag(c, "combat.knockback-review")),
                new Extra(flag(c, "interaction.use-timing"), flag(c, "interaction.scaffold"),
                        flag(c, "interaction.automation-review")));
    }

    private static boolean flag(ConfigurationSection c, String key) {
        if (!c.isBoolean(key)) throw new IllegalArgumentException(key + " must be true or false");
        return c.getBoolean(key);
    }

    private static int number(ConfigurationSection c, String key, int min, int max) {
        if (!c.isInt(key)) throw new IllegalArgumentException(key + " must be an integer");
        return (int) decimal(c, key, min, max);
    }

    private static double decimal(ConfigurationSection c, String key, double min, double max) {
        if (!(c.get(key) instanceof Number value) || !Double.isFinite(value.doubleValue())
                || value.doubleValue() < min || value.doubleValue() > max) {
            throw new IllegalArgumentException(key + " must be between " + min + " and " + max);
        }
        return value.doubleValue();
    }
}
