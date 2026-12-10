# Procedural Maze — The Glade (3.0.0)

Paper 1.21.11 / Java 21; classroom browser clients via the existing proxy. Select as a standalone classroom activity.

## Cooperative rounds
Players automatically spawn in the survival resource yard outside a 300×300 maze. Mine, harvest, craft and smelt in the yard; the maze and central Glade remain protected. The yard includes trees, a farm, water, starter surface stone and coal, underground copper, coal, iron, redstone, lapis, gold, diamonds, emeralds and very rare ancient debris, crafting tables and furnaces. Resources are finite unless renewable; plant saplings and crops. The yard persists between rounds and across restarts. PvP is off.

Find one round-tagged key in a chest and explore for a glowing iron exit (no gold trail). Hold the key and right-click during the five-minute day. One gate opens for up to 60 game seconds, never after nightfall. At closure, players who crossed into the Glade during that window and are still alive and present there share rewards; active, living players at opening form a fixed denominator. Late arrivals cannot inflate it; disconnects do not lower it. No overflow drops or pending claims. If nobody escapes, another attempt is allowed before nightfall; otherwise the round is solved and gates stay locked until dawn.

| Fraction escaped | Each escaping player's reward |
|---|---|
| Under 25% | 4 bread, 4 coal |
| 25–49% | 6 bread, 3 iron |
| 50–74% | 6 iron, 3 gold, 4 steak |
| 75–99% | 2 diamonds, 6 iron, golden apple |
| 100% | 4 diamonds, 2 golden apples, diamond pickaxe |

Hidden teamwork bonus: an eligible player who enters the Glade, returns into the maze for at least 300 server ticks, and reenters before close after a different cohort member first escapes during that trip earns a Sharpness II iron sword (diamond for Diamond/United tiers). This rule is not explained in player UI. Death/disconnect interrupts rescue. Gear carries over.

Night lasts four minutes; beasts remain active outside the Glade. At dawn all players return to the resource yard, the key is invalidated, and a new seeded maze is generated. This also happens after an unsuccessful day and on server restart. Old offline player locations/keys are invalidated by round IDs. Loaded maze chunks rebuild in batches of two per tick, and other chunks rebuild on load; the clock pauses and entry is restricted during the batch. No world deletion. Four exits remain distinct. Existing v2 world is retained separately; v3 uses procedural_maze_v3. Back up both worlds and plugin data.

## Installation
Run `mvn clean verify`; Actions publishes `dist/ProceduralMaze-3.0.0.jar`. The server catalog must select this version. Stop Paper before upgrading. Do not install on Velocity.

## Tests
Verify maze connectivity and varying seeds/key locations, gate window, cohort tiers, no late-join boost and rescue timing via Maven. Live test browser gate interactions, mining/placement boundaries, crafting, smelting, rewards with full inventories, death/reconnect, and dawn regeneration while preserving the yard. Test 20 simultaneous players and monitor MSPT/TPS, especially chunk generation/rebuild.
