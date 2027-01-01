# Cheat coverage

A working catalogue of common behaviours, including Java and Bedrock differences. It is not a count of distinct detectors or a guarantee that every variant is recognised.

**Block** cancels or corrects the described behaviour in enforce mode. **Review** reports a signal to staff. **Partial** checks some observable actions. **Optional** needs separate configuration. **Outside** has no dedicated Kord check.

## Combat

| Behaviour | Result | Check | Scope |
| --- | --- | --- | --- |
| **PvP bots** (fight bot, combat automation, duel bots) | Block | PvPBot | Pauses melee after repeated precise tracking with regular timing or rapid target switches. A separate check pauses bursts of clearly impossible player attacks. A flag alone cannot establish intent. |
| **KillAura** (killaura, force field, aura) | Partial | MultiAura, FightDirection, PvPBot | Cancels a third target in one tick and repeated strikes far off target. An aura that behaves like ordinary combat can still land hits. |
| **Aim assist** (aimbot, aim lock, smooth aim) | Review | AimLock | Flags repeated precision across changing target angles. Accuracy alone never pauses combat. |
| **Reach** (extended reach, long arms) | Block | Reach | Rejects attacks beyond the closest point of the target hitbox, allowing for weapon range, latency and a capped history of recent player positions. |
| **Hitbox expansion** (hitboxes, hitbox hack) | Partial | FightDirection | Repeated Java attacks missing an expanded server hitbox are rejected. Bedrock touch controls skip this facing check by default. |
| **Silent aim** (back hit, reverse aura) | Partial | BackHit, FightDirection | Rejects attacks behind the player and repeated clear misses when facing checks apply. Small aim adjustments can look normal. |
| **Through-wall hits** (wall hit, walls, occluded combat) | Block | WallInteract | Cancels an attack when all sampled paths from the attacker’s eyes to the target are obstructed. |
| **MultiAura** (multiple targets, multi attack) | Block | MultiAura | Rejects attacks on a third distinct target within a single server tick. Ordinary sweep damage is separate. |
| **Auto clicker** (autoclicker, CPS, macro, clicker) | Partial | AttackRate, SwingRate, ClickRhythm | Limits attack and animation bursts. Reports unusually even swing timing for review. A regular click alone never proves automation. |
| **Trigger bot** (triggerbot, auto attack) | Partial | PvPBot, AttackRate | Catches some repeated locks and excess attack bursts. A single automated click within natural timing can look legitimate. |
| **Anti-knockback** (velocity, antikb, knockback reduction) | Review | Velocity | Reports repeated weak responses to strong melee impulses in open space on Java. Collisions and high latency can invalidate a sample. |
| **Fast bow** (bow spam, rapid bow) | Block | FastBow | Limits ordinary bow launch bursts. Loaded crossbows and multishot use different mechanics. |
| **Fast throw** (auto pot, snowball spam, pearl spam) | Block | FastThrow | Throttles bursts of snowballs, eggs, thrown potions and ender pearls from the same player. |
| **Auto totem** (autototem, automatic refill) | Review | AutoTotem | Reports repeated rapid offhand refills after a totem activates. Server kits can also restore items. |
| **Critical hit automation** (criticals, auto crit) | Partial | Flight, Step | Only abnormal movement is checked. The server cannot determine intent behind a correctly timed jump. |
| **Crystal aura** (auto crystal, anchor aura) | Partial | UseRate, BlockReach, WallInteract | Checks excessive block interaction and certain illegal target actions. No end-crystal-specific timing classification. |
| **Bow aim assist** (bow aimbot, trajectory) | Outside | — | The server sees a valid projectile direction. It cannot tell who or what chose an otherwise plausible aim point. |
| **Auto shield** (auto block, shield assist) | Outside | — | A correctly timed shield raise looks like a manual input. No dedicated shield reaction check. |

## Movement

| Behaviour | Result | Check | Scope |
| --- | --- | --- | --- |
| **Speed** (speed hack, sprint boost) | Block | Speed | Applies a horizontal travel budget with extra room for short bursts, effects, fast surfaces and translated movement. |
| **Flight** (fly, airwalk, hover) | Block | Flight | Checks sustained unsupported movement and excessive lift. Confirms a return to a supported position or restricts movement until landing. Server-granted flight and special movement are exempt. |
| **Timer** (tick speed, timer hack) | Block | Timer | Limits sustained excess position changes against server ticks. Only movement events reaching Paper are counted. |
| **Bunny hop** (bhop, strafe speed) | Partial | Speed, Flight | Checks excess horizontal displacement and repeated unsupported acceleration. Legitimate sprint jumping is allowed. |
| **Air jump** (double jump, high jump) | Block | Flight | Checks renewed ascent after falling and lift above the server jump allowance. |
| **Step** (step hack, instant climb) | Block | Step | Rejects large upward moves exceeding jump and step allowances on normal surfaces. |
| **Phase** (noclip, no clip, vclip) | Partial | Phase, Step | Tests the torso path through full opaque cubes during horizontal movement. Thin shapes and every vertical route are outside this check. |
| **Water walking** (jesus, liquid walk) | Block | Flight | Checks sustained unsupported motion just above water. Swimming and vehicles have separate exemptions. |
| **No fall** (nofall, fall reset) | Partial | NoFall | Can restore an observed mid-air fall-distance reset so vanilla handles landing. Bedrock defaults to review only. |
| **No slow** (noslow, item slowdown) | Review | NoSlow | Flags sustained high ground speed while using food or a shield. Unusual movement plugins may also trigger it. |
| **Invalid rotations** (bad pitch, derp, invalid move) | Block | BadMove | Cancels non-finite movement or impossible pitch reported through a move event. |
| **Spider** (wall climb, spider climb) | Partial | Flight, Step | Checks unsupported vertical lift. Actual ladders, climbable blocks and special movement are allowed. |
| **Blink** (lag switch, fake lag) | Partial | Speed, Timer | Checks movement that exceeds burst allowances. Silence and network jitter alone are never treated as proof. |
| **Elytra flight cheats** (elytra fly, glide speed) | Review | GlideSpeed | Reports sustained extreme horizontal glide speeds. Allows for recent boosts. Special flight plugins can also trigger this signal. |
| **Vehicle flight** (boat fly, entity speed, mount fly) | Partial | BoatFlight | Applies downward velocity to an unsupported boat that holds altitude or climbs for 30 ticks. Repeats while the boat stays suspended. Other mounts are outside this check. |
| **Fast swim** (dolphin, liquid speed) | Review | SwimSpeed | Reports sustained extreme horizontal water speed. Skips Dolphin’s Grace, Speed and recent Riptide boosts. |
| **Anti-AFK** (anti idle, anti kick) | Outside | — | Occasional ordinary movements cannot reliably establish whether someone is away. |

## Building

| Behaviour | Result | Check | Scope |
| --- | --- | --- | --- |
| **Freecam interactions** (free cam, detached camera) | Partial | Freecam, BlockReach | Checks reach and visibility from the player’s real eyes. A camera that only views received world data is invisible to the server. |
| **Block reach** (long distance placement, remote chest) | Block | BlockReach | Rejects block use, mining and placement against a block beyond the interaction allowance. |
| **Scaffold** (auto bridge, scaffoldwalk) | Partial | Scaffold | Rejects repeated rapid underfoot bridging while looking away on Java. The facing rule is off by default for touch controls. |
| **Tower** (auto pillar, tower scaffold) | Review | Tower | Reports consecutive rapid upward placements beneath a player. The movement and placement budgets still apply. |
| **Fast place** (fastplace, printer, builder macro) | Block | FastPlace | Limits placement bursts. It cannot identify a schematic that is placed at normal speed. |
| **Fast break** (fast mine, speed mine, instant mine) | Block | FastBreak | Compares a matching mining start and break with the server’s tool-aware speed. Instant breaks remain allowed. |
| **Nuker** (area mine, mass break) | Block | Nuker | Limits bursts of block breaks. Tool speed and reach are checked independently. |
| **Through-wall mining** (ghost hand, ghosthand) | Block | Freecam | Cancels actions on a fully obstructed block when none of its sampled points are exposed. |
| **Use spam** (auto interact, rapid lever) | Block | UseRate | Limits main-hand right-click bursts against blocks. |
| **Ore seeking** (xray, x-ray, cave finder) | Review | OreTrail | Reports five separated diamond ore or ancient debris finds with little intervening mining. Caves and pre-exposed ore can do this too. |
| **Ore concealment** (anti xray, ore esp, resource pack) | Optional | Paper Anti-Xray | Use the bundled Overworld preset with Paper to obscure ore locations in outgoing chunks. Kord never rewrites world settings. |
| **Auto tool** (autotool, tool switch) | Outside | — | Picking an effective tool is legal. The mining check uses server break speed and does not identify who selected the tool. |
| **Pathfinding miners** (baritone, auto mine, tunneller) | Partial | FastBreak, Nuker, OreTrail | Checks mining speed, bursts and unusual ore routes. Ordinary pathfinding and legal digging can be indistinguishable from manual play. |

## Inventory

| Behaviour | Result | Check | Scope |
| --- | --- | --- | --- |
| **Fast eat** (fasteat, fast drink, fast use) | Block | FastUse | Cancels consumption completed far earlier than the server item duration when active use timing is available. |
| **Chest stealer** (cheststealer, auto loot) | Partial | ChestTransfer, InventoryRate | Limits rapid shift transfers from containers and overall inventory clicks. Slower automation can look manual. |
| **Inventory macros** (auto armour, auto armor, sorter) | Partial | InventoryRate | Limits click bursts without guessing whether a normal inventory action was scripted. |
| **Offhand spam** (hand swap, switch spam) | Block | HandSwap | Throttles repeated main-hand and offhand swaps. |
| **Drop spam** (item flood, fast drop) | Block | DropRate | Cancels player item drops exceeding a short burst allowance. |
| **Auto fishing** (autofish, fishing bot) | Review | AutoFish | Reports five almost immediate catches matched to actual bite events on the same hook per catch. |
| **Inventory move** (invwalk, inventory walk) | Review | InventoryMove | Reports sustained ground travel while repeatedly clicking in an open storage container on Java. Skips Bedrock controls and personal inventories. |
| **Item duplication** (dupe, duplicate items) | Outside | — | Kord does not verify inventory transactions or fix game and plugin bugs. Keep Paper and inventory plugins updated. |

## Bots

| Behaviour | Result | Check | Scope |
| --- | --- | --- | --- |
| **Login floods** (join bot, reconnect spam) | Block | Bot guard | Temporarily refuses excess login attempts per network and across the server. Shared public networks may need tuning. |
| **Distributed bots** (alt swarm, botnet, mass join) | Partial | Join check | Prompts on concentrated joins or global spikes using Java chat or a Bedrock form. Staff can request a check on one player. Clients that answer correctly can proceed. |
| **Chat spam** (spambot, repeated text) | Block | Bot guard | Throttles bursts and repeated long messages. Common short greetings are excluded from duplicate matching. |
| **Coordinated advertising** (ad bots, copy spam) | Block | Bot guard | Checks normalised long messages across accounts in a short window and suppresses matching campaigns. |
| **Command spam** (command flood, macro spam) | Block | Commands | Throttles rapid player commands. This does not inspect command intent. |
| **Automated farming** (farm bot, crop bot, macro farming) | Partial | FastPlace, Nuker, AutoFish | Checks bursts and some repeated fishing reactions. Routine harvesting at normal rates can look legitimate. |
| **Network flooding** (packet flood, DDoS) | Outside | — | Kord runs after traffic reaches Paper. Use suitable upstream protection and server limits for network floods. |

## Visibility

| Behaviour | Result | Check | Scope |
| --- | --- | --- | --- |
| **Player ESP** (wallhack, tracers, radar) | Optional | freecam.conceal-players | Optional concealment hides eligible players behind opaque walls within a limited radius. Nearby, exposed and already known positions can remain visible. |
| **Storage ESP** (chest esp, container finder) | Outside | — | Kord cannot erase block data already sent to the client. It still checks remote and through-wall interactions. |
| **Fullbright** (gamma, night vision, brightness) | Outside | — | Brightness changes happen on the client and do not create a unique server action. |
| **Name tags** (nametags, health overlay) | Outside | — | Changing how legitimate entity information is displayed does not produce a reliable server signal. |
| **Zoom and camera overlays** (zoom, minimap, waypoint, perspective) | Outside | — | Local rendering and saved waypoints cannot be verified from ordinary gameplay events. |
| **No visual effects** (no fog, no weather, no hurt cam) | Outside | — | Removing client-side effects does not change the server’s observable world state. |
