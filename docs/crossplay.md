# Crossplay setup

Kord runs on the Paper server that hosts the world. [Geyser](https://geysermc.org/wiki/geyser/setup/) translates Minecraft Bedrock connections into Java sessions. [Floodgate](https://geysermc.org/wiki/floodgate/setup/) lets authenticated Bedrock players use those sessions without requiring a Java account. ViaVersion handles protocol differences when Geyser targets a newer client version than the server.

## One Paper server

1. For a fresh installation, download [kord-crossplay.mjs](https://getkord.co.uk/downloads/kord-crossplay.mjs). Run `node kord-crossplay.mjs` from the download folder with Node 22 or later. It downloads pinned JARs from their publishers, verifies all four hashes and creates `Kord-Crossplay-0.2.1/plugins`. It refuses to overwrite an existing kit. The [source](../tools/prepare-crossplay.mjs) receives the Kord build hash during packaging.
2. Stop Paper. Copy the four JARs into the server’s `plugins` directory. If you already use compatible bridge plugins, keep your existing setup and add only Kord. Never load two versions of the same plugin.
3. Start Paper to generate the files, then stop it. In `plugins/Geyser-Spigot/config.yml`, set `auth-type` to `floodgate`. Keep Java online mode enabled on a standalone Paper server. Follow [Geyser's networking instructions](https://geysermc.org/wiki/geyser/setup/) for your host. The usual Bedrock port is 19132. The website domain serves downloads and does not host a game server.
4. Restart Paper and run `/kord status` as an operator. Look for the active bridge names. Join from both editions. Use `/kord inspect <player>` with the player's actual server name to confirm the session type. If you see Java for a Bedrock connection, check the backend bridge configuration before enabling enforcement.

## Proxy networks

Use the appropriate Geyser and Floodgate builds on the proxy. Put Kord and Floodgate on the Paper backend. Follow [Floodgate's backend instructions](https://geysermc.org/wiki/floodgate/setup/), including `send-floodgate-data` and matching private keys. Keep those keys outside Git and the public website. Verify forwarding and access controls with your proxy's official setup guide. A standalone translator with no backend identity bridge leaves Kord unable to distinguish Bedrock players.

## Behaviour

- Kord asks [Floodgate](https://geysermc.org/wiki/floodgate/api/) and [Geyser](https://geysermc.org/wiki/geyser/api/) about the UUID. It never uses a username prefix to skip checks. If neither API recognises the account, the Java rules apply.
- The `bedrock` configuration gives translated players 12% extra horizontal travel, five extra hover ticks, a 0.20 block range margin and three mining ticks by default. Facing-only rejections are off for touch controls. Fall-distance resets are advisory by default. Range, wall, speed, rate and bot checks remain active. These are starting values for testing.
- Repeated PvP bot evidence requires three groups of 12 attacks for a translated player. Java requires two. Bedrock uses tighter tracking thresholds, extra movement margins for glide and swim review, and skips the open-container movement and knockback reviews.
- During join spikes, Bedrock players can use a native Cumulus form or type `/kordverify <word>`. A stale form response cannot resolve a later prompt. Set `bedrock.native-forms: false` to use chat only.
- For recognised Bedrock connections from loopback, Kord budgets login attempts by account while retaining the server-wide limit. Forwarded public addresses still share their network quota.

## Kit versions

| Plugin | Pinned distribution |
| --- | --- |
| Kord | 0.2.1 |
| Geyser-Spigot | 2.13.0 build 1358 |
| Floodgate-Spigot | 2.2.5 build 143 |
| ViaVersion | 5.13.2 |

Bedrock updates can require new bridge builds. Check [Geyser protocol support](https://geysermc.org/wiki/geyser/supported-versions/) before deployment. The kit downloads the publishers' original distributions. Third-party JARs, credentials and server worlds stay outside this repository.

Kord’s automated coverage includes simulated Java and Bedrock actions plus form creation and responses against both bridge distributions. A live crossplay session is still required to establish device behaviour and tune thresholds.
