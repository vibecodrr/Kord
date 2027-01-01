# Kord

Server-side anti-cheat for Java and Bedrock crossplay on Paper. Kord checks actions as players perform them. Staff can inspect recent evidence and switch to monitoring before changing enforcement settings.

[Website](https://getkord.co.uk) · [Download Kord 0.2.2](https://getkord.co.uk/downloads/Kord-0.2.2.jar) · [SHA-256](https://getkord.co.uk/downloads/Kord-0.2.2.jar.sha256) · [Default settings](src/main/resources/config.yml)

**Early access.** Reports from 0.2.0 included false positives and players continuing to fly after alerts. The 0.2.2 changes have automated coverage on the Paper 1.21.11 and 26.3 APIs with MockBukkit. Field testing is still needed on a running server. A server cannot see every client modification. Treat flags as evidence for review.

## Install

| Server target | Server runtime |
| --- | --- |
| Paper 1.21.11 | Java 21 |
| Paper 26.3 | Java 25 |

Use standard Paper. Bedrock players connect through Geyser. Kord uses the main server thread for world access. Native Bedrock Dedicated Server and Folia are outside the supported architecture. See the [Paper runtime table](https://docs.papermc.io/paper/getting-started/).

1. Start on a staging server. Stop it, remove any older Kord JAR, copy `Kord-0.2.2.jar` to `plugins/` and start the server.
2. Run `/kord status` as an operator. The default mode is `enforce`. To observe traffic without intervention, set `mode: monitor` in `plugins/Kord/config.yml` and run `/kord reload`. To start in monitor mode immediately, put the edited [config](src/main/resources/config.yml) there before the first launch.
3. Review the [staging checklist](docs/validation.md) with your normal movement plugins, proxy and gameplay rules. Retest after server upgrades.
4. To remove Kord, stop the server, remove the JAR and start again. Kord leaves its config in place.

## Java and Bedrock crossplay

For a new single-server installation, [download the setup script](https://getkord.co.uk/downloads/kord-crossplay.mjs) and run `node kord-crossplay.mjs` with Node 22+. It prepares a new folder containing Kord, Geyser-Spigot, Floodgate and ViaVersion with verified SHA-256 hashes. It leaves existing servers untouched. [Crossplay setup and proxy configuration](docs/crossplay.md) cover the remaining server settings.

On an existing Geyser server, add Kord and confirm the bridge with `/kord status`. Use `/kord inspect <player>` to check the edition. Java-only servers can still use Kord on its own.

## Coverage

The [coverage catalogue](docs/coverage.md) and [searchable cheat index](https://getkord.co.uk/#protection) document 69 behaviours across combat, movement, building, inventory, bots and visibility. Each entry names the response, relevant checks and known limitations. Some cheats share a check. The catalogue also calls out techniques a plugin cannot reliably identify.

| Area | Checks and responses |
| --- | --- |
| Movement | Horizontal travel budget, excessive step height, phase through solid cubes, mid-air ascent, hover, second jumps and water walking. Cancels excess moves or returns players to a checked ground position. Reports unusual gliding and swimming. Applies downward velocity to persistently unsupported boats in enforce mode when movement.travel-review is enabled. |
| Combat | Closest-point hitbox range with latency and weapon allowances, attacks behind the player, blocked sight lines, rapid target switching and attack bursts. Repeated corroborated PvP tracking can pause melee. Projectile bursts are limited. Regular swing timing and weak knockback responses are advisory signals. |
| Freecam | Checks actions from the server-side eye position against reach and sampled lines of sight. Optional hiding for fully occluded players. |
| Building | Placement and break rate limits, tool-aware mining time checks, remote block access, rapid bridging while facing away, inventory transfers, hand swaps, premature consumption and drop floods. Totem, ore and fishing patterns are advisory. |
| Bot guard | Token buckets for address and global login bursts, duplicate chat across accounts, repeated messages, command throttling and clickable join checks during spikes. |
| Crossplay | Identifies Bedrock sessions through server APIs, supports native verification forms and applies configurable movement, mining and interaction tolerances. |

Kord never issues a permanent ban. Enforcement cancels actions, corrects movement, temporarily refuses excess logins and can disconnect players who fail a join check. The plugin has no external service dependency or analytics.

### Flight and movement

Kord checks collisions under the player's feet, including during spawn grace and between scheduler samples. It records the last supported position. A correction counts as a return only after the server confirms the destination. If there is no valid point or a teleport fails, Kord requests descent and restricts further upward and level travel until landing. A normal jump, authorised flight, special movement and falling all need separate handling.

`/kord inspect <player>` reports confirmed returns, whether movement checks are active or exempt and recent evidence. Look for **returned to ground**, **descent required** or **observed**. At low tick rates the movement budget uses elapsed time to tolerate several position updates in one tick.

### PvP bot detection

[Compare the example duels](https://getkord.co.uk/#pvp) or inspect the [detector](src/main/java/uk/co/getkord/PvpDetector.java). Kord compares the attacker’s eye direction with the other player’s head or hitbox centre. It samples player melee in groups of 12 distinct attack ticks. Very close targets, long gaps, high ping and stalled ticks can invalidate the evidence.

- Accurate tracking over changing angles can raise an `AimLock` review. A `PvPBot` report additionally requires regular timing or repeated rapid target switches.
- A short burst of five near-centred switches of at least 85 degrees within three ticks per switch can trigger an earlier pause. Bedrock requires seven switches. For ordinary tracking, the first matching group raises a review. With default settings, two consecutive matching groups on Java or three on Bedrock cancel the triggering attack and pause player melee for 30 ticks. That is 1.5 seconds at 20 TPS. Players can still move, defend and interact.
- Repeated clear violations such as back hits, extreme range and attacks on a third player in a tick can also trigger a pause. This separate rule requires six distinct attack ticks on Java or eight on Bedrock inside 50 ticks. Recent target motion can adjust player reach decisions by up to 0.4 blocks. Review the evidence before drawing conclusions about automation.
- Inspect the latest counts, remaining pause and recent findings with `/kord inspect <player>`. Reproduce suspicious play under similar latency before moderating.
- Use `combat.pvp-hold-ticks: 0` for reviews without pauses, or `combat.pvp-bots: false` to turn the tracking detector off. Other combat checks are independent. `mode: monitor` suppresses enforcement across the plugin.

Upgrading preserves your configuration. Missing settings use the packaged defaults. Compare [config.yml](src/main/resources/config.yml) before rollout. Use `movement.travel-review`, `combat.knockback-review` and `interaction.automation-review` to tune advisory checks.

### Freecam and ore visibility

The camera location stays on the client. Looking at an already received chunk without interacting can be invisible to the server. Kord tests the target centre, six face centres and eight inset corners, plus the direct view ray for blocks. Partial exposure can allow an action. Hits and clicks that appear legal to the server can still come from automation.

Set `freecam.conceal-players: true` for opt-in player hiding. It uses Paper visibility APIs, changes the tab list and can conflict with teams, vanish systems or spectator tools. It skips nearby targets within 8 blocks, spectators and glowing players. The default outer radius is 48 blocks. After sustained occlusion, the subject is hidden until visible again. The feature restores visibility when the scanning budget would take over 10 ticks for a full pass, on reload and on shutdown. With the default 48 pairs per tick, it runs up to 22 players. Block and entity checks continue independently.

Use [Paper Anti-Xray](https://docs.papermc.io/paper/anti-xray/) alongside Kord to limit ore information in outgoing chunks. An [optional Overworld fragment](presets/overworld-anti-xray.yml) is included. Merge it into the appropriate world configuration and restart. Kord does not edit Paper’s world files.

### Bot protection and privacy

The default login budgets start at 6 per address and 90 globally, refilling continuously over 10 seconds. IPv6 shares a /64. Confirm that the backend sees forwarded player addresses and is only reachable as intended. Shared networks can exceed the default quota. A plugin runs after traffic reaches Paper and cannot replace upstream network protection.

Fresh installs prompt from join 6 globally or join 3 from a single address in a rolling 200-tick window. Existing configs may retain `bots.challenge-at: 15`. The new `bots.challenge-per-address` skips loopback Bedrock bridges. Use 0 for that setting to disable the shared-address prompt, or set `bots.challenge-at: 0` to disable both automatic prompts.

Players select the named word or type `/kordverify <word>`. Chat, unrelated commands, damage dealt, projectile launches and most interactions are held pending verification. Three wrong answers or about 45 seconds at 20 TPS result in a disconnect. This slows basic automation. Scripted clients may answer it. A single idle account can look like a real player. Staff can use `/kord verify <player>` to request a prompt in enforce mode.

Rate limits, address keys and normalised message samples are bounded in memory. Idle bot records expire after roughly 15–35 seconds at 20 TPS. Gameplay evidence covers up to 12 recent entries per online player. The plugin's own console alerts identify players by name and summarise bot counts. Disable these alerts with `alerts.console: false`. Your server can have separate logging and retention settings.

## Commands

| Command | Access | Result |
| --- | --- | --- |
| `/kord status` | `kord.staff` | Mode, session counts, gameplay and bot findings |
| `/kord inspect <player>` | `kord.staff` | Recent gameplay evidence for an online player |
| `/kord alerts` | `kord.staff` | Toggle your staff messages for this session |
| `/kord verify <player>` | `kord.staff` and `kord.verify` | Start a manual verification when the bot guard is enforcing |
| `/kord reload` | `kord.staff` and `kord.reload` | Validate and reload settings. Invalid values keep the previous policy. Successful reload clears bot counters, pending challenges and movement history. |
| `/kordverify <word>` | Anyone | Answer a pending join prompt |

Staff and reload permissions default to operators. `kord.bypass` defaults to false even for operators. It exempts gameplay, command limits and the join prompt. Login and chat limits remain active. Creative and spectator players skip gameplay checks. Vehicles, flight permissions, gliding, liquid movement, selected effects and short grace windows suppress movement checks.

## Build and verify

Use JDK 25 and Maven 3.9.11 or newer to run the full matrix. The default output targets Java 21 bytecode. No client mods or extra server plugins are required.

```sh
mvn -B -ntp -Ppaper26 clean verify
mvn -B -ntp clean verify
mvn -B -ntp -Ppaper26 surefire:test
node site/prepare.mjs
```

The third command reruns the already compiled classes against the Paper 26.3 test classpath. The final command regenerates the coverage list and PvP demo from the catalogue and compiled detector, creates a SHA-256 sidecar for `target/Kord-0.2.2.jar` and assembles the website downloads. The [CI workflow](.github/workflows/verify.yml) also builds the crossplay kit and exercises both bridges’ form APIs. Release binaries are attached to [GitHub Releases](https://github.com/vibecodrr/Kord/releases) separately.

## Website

The site uses static assets on Cloudflare Workers for `getkord.co.uk`. Use Node 22+ and Wrangler 4.175.0. Prepare the website with `node site/prepare.mjs --with-archive` to keep old JAR links active. Run `npx wrangler@4.175.0 dev --config site/wrangler.json` to preview or `npx wrangler@4.175.0 deploy --config site/wrangler.json` to publish to the configured zone. Keep credentials outside the repository. The site has no analytics, remote scripts or third-party font requests.

The [routing notes](docs/cloudflare.md) cover both hostnames and verification. The original voxel scene is generated by [art.mjs](site/art.mjs). Local Latin webfonts come from [DM Sans](https://fontsource.org/fonts/dm-sans) and [Space Grotesk](https://fontsource.org/fonts/space-grotesk), with their OFL notices in [site/public/fonts](site/public/fonts).

Independent Minecraft plugin. Not affiliated with Mojang or Microsoft.
