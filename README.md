# Procedural Maze — The Glade (Playtest 2)

Paper 1.21.11 / Java 21, for the TigerCraft Eaglercraft 1.12.2 browser client. Select this plugin in the classroom startup picker for a dedicated survival session. No join/leave commands. Players automatically enter the new maze world at the outside entrance; the main world and old 50x50 maze remain untouched. Use this plugin on its own for the first test.

## Rules
- A spawn title, chat instructions and live action-bar countdown explain the single shared key objective: find it in a chest and escape into the Glade before nightfall. When an exit is open, the objective shows its remaining seconds. Shields generated in loot chests have half their normal maximum durability (168); existing maze chest shields migrate on chunk load, while player-owned shields already collected are not modified.
- Seeded 300×300 footprint, stone roof and walls, sparse torches, 1–3-block-wide connections and 2–4-block-high tunnels. Glass skylights appear over maze loot chests only. The central 58×58 village is open to the sky.
- Players start in a bounded entrance apron outside the maze. Explore during the five-minute day, find food, clocks and random gear in chests. One gold-marked chest contains only the Glade Key. It lies on a bounded route from the north entrance. A gold floor trail leads from beside the key chest to the north exit. All four exits are visually distinct glowing iron gates. Right-click an iron gate with the key in the main hand during daytime; only that gate opens, for at most 60 game seconds or until nightfall, whichever comes first. Other players may follow while it is open. The reusable key remains with its holder; no permanent unlock, no extension while open. If the holder leaves, the key is reclaimed and restored when its chest is loaded. Old worlds receive marker and gate changes on chunk load, without resetting the seed or loot.
- The 30-second warning uses a large title, sound and final ten-second countdown. Four to twelve beasts per night based on exposed player count, staggered near players; 24 HP, six raw damage before armor. Defeat them with chest weapons; no infinite respawns. The closest active beast has a personal boss bar with its health and distance.
- The village contains timber cottages, paths, well, farm, village supply chests, gradual healing and hunger recovery. Beasts cannot target players in the village. Empty loaded supply chests refill at dawn. Death returns players to the outside entrance with inventory retained. No custom resource pack, models or thirst meter.
- Adventure mode plus high-priority block, teleport and interaction protections prevent breaking, placing and escape. Ordinary items may be carried between modes; this is not an inventory-isolated economy. Players' original game mode is restored when leaving the server or on plugin shutdown. Do not use alongside plugins that intentionally alter player modes, inventory or travel without testing.
- Day/night time is confined to the maze world and pauses when empty. Layout is generated on demand per chunk, not by editing 90,000 columns synchronously at startup. Initial exploration may still generate chunks.

## Installation
Use Java 21 and `mvn clean verify`. The Actions workflow publishes `dist/ProceduralMaze-2.0.2.jar` on main. Stop the server before changing plugins; back up all worlds/config. The new dedicated world is `procedural_maze_v2`, and the earlier `procedural_maze` is not deleted. Selecting the plugin automatically routes all connecting players to the maze; disabling it restores ordinary server play on next boot. The original world spawn is not overwritten.

Catalog entry:
```
proceduralmaze|Procedural Maze - The Glade|SMalone16/ProceduralMaze|main|dist/ProceduralMaze-2.0.2.jar|2.0.2|0|ProceduralMaze
```

## Test checklist
1. Fresh and returning player spawn, no /maze join or /maze leave, no escape by breaking, jumping, buckets or teleports.
2. Verify 1/2/3-wide connections, 2/3/4-high ceilings, glass skylights, torches, key-only chest, key recovery after quit and all four gates; verify the gold trail and a 60-second opening, shortened near dusk.
3. Test weapon and food use, chest inventory, death, reconnect, dawn refills, warning and boss bars on browser client.
4. Verify village safety and that wolves can be defeated, do not enter camp, and spawn near separated groups.
5. With 20 players measure MSPT/TPS during chunk exploration and pursuit. Verify plugin shutdown and normal-world return. Unit tests verify 100 layouts, connectivity, key distance, deterministic generation and phase clock; they do not replace live testing.
