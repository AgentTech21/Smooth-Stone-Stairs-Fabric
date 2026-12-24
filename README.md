# Smooth Stone Stairs (Fabric, server-side)

Adds **Smooth Stone Stairs** (`smooth_stone_stairs:smooth_stone_stairs`), which vanilla Minecraft doesn't have.

- **Server-side.** Vanilla clients can join. They see the stairs as **stone stairs**, with the item named "Smooth Stone Stairs". Collision, placement and corner shapes match exactly.
- **Optional on clients.** Players who also install this jar see real smooth stone stairs.

## Install

**Server:** put these in `mods/`:
- The mod, from [Releases](https://github.com/AgentTech21/Smooth-Stone-Stairs-Fabric/releases). Pick the jar for your Minecraft version:
  - 26.4 and 26.4.1: `smooth-stone-stairs-1.0.1+26.4.jar`
  - 26.3: `smooth-stone-stairs-1.0.1+26.3.jar`
- [Fabric API](https://modrinth.com/mod/fabric-api) for the same Minecraft version

Requires Fabric Loader 0.20.1 or newer and Java 25.

**Client (optional):** the same two jars, to see the real texture. Use the same version as the server.

## What it adds

| | |
|---|---|
| Stats | Same as smooth stone: hardness 2.0, blast resistance 6.0, needs a pickaxe (wooden or better) to drop |
| Crafting | 6 smooth stone in a stair shape gives 4 stairs |
| Stonecutter | 1 smooth stone gives 1 stair |
| Tags | `#minecraft:stairs` (block and item), `#minecraft:mineable/pickaxe` |
| Creative tab | Building Blocks, after smooth stone (modded clients only; vanilla clients use `/give`) |

`/give @s smooth_stone_stairs:smooth_stone_stairs 64`

## Building

Needs JDK 25.

```
./gradlew build
```

The jar ends up in `build/libs/`. `build` also runs the game tests (`./gradlew runGameTest`) on a headless 26.4 server. They check the stats, tags, recipes and loot, and that every one of the 80 block states maps to stone stairs with identical collision and outline shapes.

`./gradlew runClientGameTest` runs a real client against a real server and checks that a client with the mod never shows the stairs as stone stairs. It needs a display, so `build` doesn't run it.

## License

[MIT](LICENSE). The built jar bundles [Polymer](https://github.com/Patbox/polymer), which has its own license (LGPL-3.0).
