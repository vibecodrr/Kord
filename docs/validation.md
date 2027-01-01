# Validation

## Automated coverage

The suite uses deterministic motion traces, concurrent login tests, event handling in MockBukkit and synthetic visibility fixtures. The test world models a floor and a wall because MockBukkit lacks full Minecraft collision and ray tracing. The test suite checks enforcement and monitoring separately. It cannot establish a live-server false positive rate.

- `ChecksTest` covers motion budgets, jump and fall traces, geometry, target switching, swing timing, mining and bounded evidence.
- `BotGuardTest` covers atomic quotas, IPv6 prefixes, cache bounds, normalised campaigns, shared traffic, expiry and configuration validation.
- `KordTest` loads the plugin and dispatches events. Cases include a blocked attack, legitimate mining, wall checks, a ground correction, hidden-player restoration, invalid reloads, join verification, permission defaults and command bursts.
- `PvpDetectorTest` covers ordinary duels, target switching, angle wrap, repeated timing, translated sessions, latency, server stalls and pause expiry. `KordTest` feeds a full moving-target sequence into the attack handler for each edition and for monitor mode.
- `PatternsTest` and `TravelWatchTest` exercise burst budgets, scaffold, totem and fishing signals, separated ore finds and travel samples across boost, vehicle and inventory transitions.
- `BridgeCheck` loads the actual Geyser and Floodgate JARs separately. It simulates an account and a button response, exercising the API methods and real Cumulus form implementations. Network transport, login, translation and device rendering are outside this test.

### Regression tests for 0.2.2

The tests exercise persistent airborne boats and descent, delayed sprint steps, a visible block face and fast alternation between two targets. For staging, check a stationary beached boat, a flowing river and an ordinary drop. Confirm that a review in monitor mode never changes velocity.

### Regression tests for 0.2.1

The earlier version could report a flight block before a return had succeeded. A plugin correction could itself start a fresh teleport grace period. The new tests assert the resulting position and repeat the attempt after a successful return. They also simulate a missing ground point, ignored velocity, several jumps where a landing falls between scheduled samples, low tick rate movement bursts and recent target motion. Combat tests cover repeated impossible hits across separate ticks, jittered tracking and clean duels. Join tests exercise the shared address prompt, expiry, a manual staff request and the monitor exemption.

These are constructed test cases informed by reported symptoms. They cannot reproduce a particular server's full client traffic, collision model, plugin stack or latency. No player logs or identifiable gameplay records are shipped.

## Website checks

Run the [build](../README.md#build-and-verify) first. `node --test site/worker.test.mjs` checks routing. `node site/prepare.mjs` builds the six example fight traces by running [GenerateReplay](../tools/GenerateReplay.java) through the compiled detector. The samples are synthetic. Edit [catalogue.mjs](../site/catalogue.mjs) to change the coverage list. Commit the regenerated JSON and Markdown with any changes.

With `playwright-core` and its matching Chromium installed, run `node site/browser-test.cjs`. It serves the local files to a headless browser, checks nine screen widths, compares every entry with the catalogue, tries search and filters, compares six replay results and tests mobile navigation and command copying. Pass `--live` to start on the deployed www URL. [Cloudflare checks](cloudflare.md) separately verify the HTTP redirects and file contents.

## Staging checklist before a wide rollout

Use a disposable copy of the server and representative players. Record Paper build, Java version, plugin list, latency, TPS, configuration and the relevant check name for each unexpected flag.

1. Verify `/kord status` with staff and confirm a regular player cannot inspect other players. Toggle alerts. Check that an invalid configuration leaves the previous policy active.
2. Start with `mode: monitor`. Try ordinary sprint jumps, partial blocks, stairs, slabs, knockback, boats, ladders, ice, water, elytra, portals, fall protection and any custom abilities. Watch for false positives under real network jitter.
3. Compare melee with normal equipment and spears, attacks around corners, glass, fences, doors and small openings. Test block placement against a wall, mining with haste, instant breaks, tool swaps and quick inventory use.
4. Test the optional visibility filter across unobstructed space, opaque walls, glass, world changes, logout and reload. Confirm other plugins retain ownership of their visibility rules.
5. On the staging server only, temporarily lower `bots.challenge-at` to 2. Verify that a second test player can complete the check, regain access and still use normal chat. Confirm timeouts and shared-network handling. Restore the intended thresholds.
6. Enable enforcement on staging and repeat the same activities. Check for unintended setbacks, missed inputs or changes in fall damage. Compare median and high-percentile tick durations with and without the plugin at a representative population.
7. On a crossplay server, connect one Java and one Bedrock client at the same time. Inspect both editions. Test mining, touch placement, swimming, combat in both directions, visibility, chat and a Bedrock form. Test the typed fallback when forms are off. Confirm a delayed response cannot complete a fresh challenge.
8. Compare moving-target duels against normal trackpad, mouse, touch and controller input. Inspect the player after each session. Confirm the plugin leaves accurate aim alone without corroboration. Check shield use, knockback near obstacles, bursty inventory input, bridging, long slides, rocket boosts, boat drops and Riptide with your gameplay plugins.
9. If something goes wrong, set `mode: monitor` and run `/kord reload`. For a clean rollback, stop the server, remove the plugin JAR and restart.

No production server, live multiplayer session or exhaustive cheat-client evaluation was used for the 0.2.2 prerelease.
