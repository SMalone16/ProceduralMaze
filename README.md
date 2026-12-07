# Procedural Maze — The Valley

A survival challenge for TigerCraft / Eaglercraft Classroom Server (Paper 1.21.11, Java 21, browser client 1.12.2).

## Refined design brief

Explore by day, return to the Valley before dusk, or survive the night while an invulnerable wolf hunts you. Players can cooperate, warn one another and find routes.

| Mechanic | Rule |
|---|---|
| Entry | /maze join takes players to the Valley in a separate world. /maze leave returns them to the main world's spawn and forfeits the attempt. |
| Layout | Seeded 50×50 mossy stone and leaf maze, generated once. Two-block-wide passages, three-block walls, glass ceiling, central safe camp, four gates. |
| Day | Five minutes; gates open. A 30-second warning precedes dusk. |
| Night | Four minutes; gates close. One hostile wolf hunts players in corridors. Camp remains safe. |
| Hunter | Invulnerable, standard visible wolf model, ten raw damage points (five hearts before armor). Despawns at dawn or when no targets remain. |
| Camp | Right-click the hay bale supply station to restore hunger; 15-second personal cooldown. No eating in corridors. No custom thirst meter. |
| Survival | Players caught in corridors at dusk who remain there alive until dawn earn a survival message and a session point. Leaving, dying or disconnecting forfeits the attempt. |
| Reset | Dawn opens gates and removes the hunter. The maze stays unchanged; cycles advance only while players are present. |
| Protection | No building, mining, dropping/picking up items, PvP or teleporting into corridors. Death keeps carried items and returns players to camp. |

### Scope decisions
The brief proposed flattening land near spawn, piston gates and a huge wolf. To protect existing builds and avoid redstone/client compatibility issues, this version uses an isolated world, block-state gates with sound, and a normal-sized wolf with server-side combat behavior. There is no custom client, global time change, custom thirst, farming economy, or automatic terrain replacement. Points are session-only, with no physical rewards. No student names or classroom document links are published here.

## Commands
- /maze join — enter camp (first use prepares the world; retry when ready).
- /maze leave — return to main-world spawn, forfeit the attempt.
- /maze status — show phase, time remaining and survival points.

Survival/adventure players only. The maze is an opt-in attraction rather than a mandatory replacement spawn. Joining an existing night puts players in camp, not the corridors.

## Build and installation
Requires JDK 21 and Maven. Run `mvn clean verify`. Copy `target/ProceduralMaze-1.0.0.jar` to the Paper backend's `server/plugins/` directory while stopped. Do not install on Velocity. If startup manages plugin installation, add this opt-in entry to `classroom/plugins.conf` only after the distribution JAR exists:

```
proceduralmaze|Procedural Maze - The Valley|SMalone16/ProceduralMaze|main|dist/ProceduralMaze-1.0.0.jar|1.0.0|0|ProceduralMaze
```

The target server repository is intentionally unchanged. Back up the server before testing. The dedicated world is named `procedural_maze`; do not reuse that name. Keep its folder and plugin config together. Return players to the main world before disabling/removing the plugin. The original world, inventory contents and world time are not reset. A server restart starts a new day.

## Acceptance tests
- Verify seeded layout, connectivity, gates and camp in native Java and browser clients.
- Verify day, warning, night, dawn and phase pause when empty.
- At dusk, place one player in camp and one outside; only the latter should be targeted.
- Check death, disconnect, leave, restart, food cooldown and re-entry. Check no item loss/duplication.
- Try breaking/placing blocks, buckets, pearls, teleporting, climbing, PvP and crossing closed gates.
- Test with 20 players on the 4-core Codespace; measure MSPT/TPS during initial construction and pursuit, and confirm existing plugins still work. No performance guarantee until measured.
