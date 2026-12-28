# Validation

## Automated coverage

The suite uses deterministic motion traces, concurrent login tests, event handling in MockBukkit and synthetic visibility fixtures. The test world models a floor and a wall because MockBukkit lacks full Minecraft collision and ray tracing. The test suite checks enforcement and monitoring separately. It cannot establish a live-server false positive rate.

- `ChecksTest` covers motion budgets, jump and fall traces, geometry, target switching, swing timing, mining and bounded evidence.
- `BotGuardTest` covers atomic quotas, IPv6 prefixes, cache bounds, normalised campaigns, shared traffic, expiry and configuration validation.
- `KordTest` loads the plugin and dispatches events. Cases include a blocked attack, legitimate mining, wall checks, a ground correction, hidden-player restoration, invalid reloads, join verification, permission defaults and command bursts.
- `BridgeCheck` loads the actual Geyser and Floodgate JARs separately. It simulates an account and a button response, exercising the API methods and real Cumulus form implementations. Network transport, login, translation and device rendering are outside this test.

## Staging checklist before a wide rollout

Use a disposable copy of the server and representative players. Record Paper build, Java version, plugin list, latency, TPS, configuration and the relevant check name for each unexpected flag.

1. Verify `/kord status` with staff and confirm a regular player cannot inspect other players. Toggle alerts. Check that an invalid configuration leaves the previous policy active.
2. Start with `mode: monitor`. Try ordinary sprint jumps, partial blocks, stairs, slabs, knockback, boats, ladders, ice, water, elytra, portals, fall protection and any custom abilities. Watch for false positives under real network jitter.
3. Compare melee with normal equipment and spears, attacks around corners, glass, fences, doors and small openings. Test block placement against a wall, mining with haste, instant breaks, tool swaps and quick inventory use.
4. Test the optional visibility filter across unobstructed space, opaque walls, glass, world changes, logout and reload. Confirm other plugins retain ownership of their visibility rules.
5. On the staging server only, temporarily lower `bots.challenge-at` to 2. Verify that a second test player can complete the check, regain access and still use normal chat. Confirm timeouts and shared-network handling. Restore the intended thresholds.
6. Enable enforcement on staging and repeat the same activities. Check for unintended setbacks, missed inputs or changes in fall damage. Compare median and high-percentile tick durations with and without the plugin at a representative population.
7. On a crossplay server, connect one Java and one Bedrock client at the same time. Inspect both editions. Test mining, touch placement, swimming, combat in both directions, visibility, chat and a Bedrock form. Test the typed fallback when forms are off. Confirm a delayed response cannot complete a fresh challenge.
8. If something goes wrong, set `mode: monitor` and run `/kord reload`. For a clean rollback, stop the server, remove the plugin JAR and restart.

No production server, live multiplayer session or exhaustive cheat-client evaluation was used for the initial release.
