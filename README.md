# UHD-Boost

Client-side performance mod for Minecraft Java Edition **26.3** (Fabric), built to raise FPS on
an **Intel UHD 620 integrated GPU with 8 GB RAM** while running next to **Sodium**. It is safe to
use without Sodium too.

- Mod id: `uhdboost`
- Environment: client only (`"environment": "client"`)
- License: MIT

## Target hardware

| Part | Value |
| --- | --- |
| GPU | Intel UHD 620 (integrated, shared system RAM) |
| RAM | 8 GB total |
| Bottleneck | Fill rate and shared-memory bandwidth, not triangle count |

## What the mod does

All modules are toggles in `config/uhdboost.json` and do nothing when their toggle is off.
Every hook is wrapped in a fail-soft guard: a missing or renamed target logs one warning and is
skipped, it never crashes the game.

1. **Sub-native 3D world scaling** (`resolution.scale`, default `0.65`).
   The 3D world, post effects and 3D HUD render into a smaller `MainTarget`; the result is
   upscaled back to the native main target with a **linear-filtered** fullscreen blit before the
   GUI, HUD, chat, hotbar and crosshair are drawn. Text stays at native resolution. Window resize
   and F11 fullscreen recreate the scaled target automatically. Works with Sodium.
2. **Foliage and fill-rate stripping** (`foliage.*`).
   Forces fast leaves (culls faces between neighbouring leaves, including poplar leaves) in both
   the vanilla compiler and Sodium. Decorative cutout foliage (flowers, grass, ferns, vines,
   seagrass, kelp, shrubs, leaves) beyond `cutoutDistance` (default 20 blocks) is skipped during
   chunk tessellation on the vanilla renderer. Animated atlas uploads are throttled to every
   second tick while `animatedTextureRadius` is above 0.
3. **Underground and occlusion culling** (`occlusion.*`).
   On the vanilla terrain path, visible chunk sections farther than `radiusChunks` (default 4
   chunks) are skipped when they are fully below the surface while you are above ground, or when
   a camera ray crosses `minSolidLayers` (default 3) separate solid blocks. `aggressive` (off by
   default) lowers the test to one layer and also culls when you are underground.
4. **Entity, block-entity and particle limiter** (`entities.*`).
   Hard per-frame particle cap (`maxParticles`, default 80); falling-leaf and spore particles are
   dropped when FPS is below `ambientFpsThreshold` (default 75); entity ground shadows are
   disabled; passive mobs, item frames, paintings and armor stands are culled beyond 24 blocks;
   signs, chests and banners (block entities) are culled beyond 24 blocks.
5. **Intel-safe OpenGL path** (`gl.*`).
   On the OpenGL backend of 26.3, the Intel-safe path turns off the terrain multi-draw-indirect
   path, which old Intel Windows OpenGL drivers handle slowly. This is the same switch as the
   vanilla F3 debug shortcut. Only core OpenGL is used; there are no `GL_NV_*` calls and no
   mesh shaders. On the Vulkan backend this module is inert. UHD-Boost does not cache or skip
   OpenGL state calls: that broke the hotbar, chat, inventory and the F3 debug screen in 0.1.0, so
   the state cache was removed in this build.

## Requirements

| Component | Version |
| --- | --- |
| Minecraft Java Edition | **26.3** (stable) |
| Fabric Loader | **0.20.1** or newer |
| Java | **25** (Minecraft 26.3 requires Java 25) |
| Fabric API | **0.169.4+26.3** |
| Sodium (optional, recommended) | **0.9.4+mc26.3** (`sodium-fabric-0.9.4+mc26.3.jar`) |

## Install steps

1. Install **Java 25** (for example Eclipse Temurin 25). Make sure the Minecraft launcher profile
   uses that Java runtime, or use the launcher's bundled Java 25 runtime for 26.3.
2. In the Minecraft launcher, create a **Fabric** installation for Minecraft **26.3** with
   Fabric Loader **0.20.1** or newer, and start it once to create the game folder.
3. Open the mods folder (`%APPDATA%\.minecraft\mods` on Windows).
4. Copy these files into `mods/`:
   - `uhdboost-0.1.0.jar` (from `build/libs/`)
   - `fabric-api-0.169.4+26.3.jar`
   - Optional: `sodium-fabric-0.9.4+mc26.3.jar`
5. Start the Fabric 26.3 profile. UHD-Boost writes `config/uhdboost.json` on first start.
6. Optional: press **F8** in game to cycle presets. Use `/uhdboost status` to check the state.

Do **not** install Yarn or intermediary jars; Minecraft 26.x is unobfuscated and this mod uses
the official Mojang names.

## Recommended JVM arguments (Java 25, 8 GB RAM laptop)

In the launcher: Installation → Edit → More Options → JVM arguments:

```
-Xms1G -Xmx2G -XX:+UseG1GC -XX:+UnlockExperimentalVMOptions -XX:+ParallelRefProcEnabled -XX:MaxGCPauseMillis=200 -XX:G1NewSizePercent=20 -XX:G1MaxNewSizePercent=40 -XX:G1HeapRegionSize=8M -XX:G1ReservePercent=15 -XX:G1HeapWastePercent=5 -XX:G1MixedGCCountTarget=4 -XX:InitiatingHeapOccupancyPercent=15 -XX:G1MixedGCLiveThresholdPercent=90 -XX:G1RSetUpdatingPauseTimePercent=5 -XX:SurvivorRatio=32 -XX:+PerfDisableSharedMem -XX:MaxTenuringThreshold=1 -XX:+DisableExplicitGC
```

Notes:
- `-Xms1G -Xmx2G` leaves room for Windows and the integrated GPU, which shares the same 8 GB.
  Do not raise `-Xmx` above 3 GB on an 8 GB machine.
- `-XX:+AlwaysPreTouch` is intentionally left out: it locks the whole heap into RAM at start.
- Only the G1 garbage collector flags above are used. No vendor-specific, native-access or
  OpenGL driver flags are needed.

## Recommended in-game settings to pair with UHD-Boost

Vanilla video settings:
- Render Distance: **8–10 chunks**
- Graphics: **Fast**
- Smooth Lighting: **off** or minimum
- Entity Distance: **50%**
- Particles: **Minimal** (UHD-Boost also caps them at 80)
- Entity Shadows: **off** (UHD-Boost forces this off while its entity module is on)
- Clouds: **off** or Fast
- Improved Transparency: **off**
- Fullscreen: **Borderless** if F11 causes slow mode switches
- VSync: **off** if you want the highest FPS, on only if you see tearing

Sodium settings (optional but recommended):
- Quality → Leaves: **Fast** (UHD-Boost also forces fast leaves)
- Quality → Lighting / Smooth Lighting: low or off
- Performance → Animate Only Visible Textures: **on**
- Performance → Chunk Builder Threads: **2–3** on a 4-thread laptop (leave headroom for the game)
- Performance → Use Persistent Mapping: **off** on old Intel OpenGL drivers
- Performance → CPU Render-Ahead Limit: **1** or **2**
- Keep Sodium's own render distance at 8–10 chunks as well.

## Keybind

| Key | Action |
| --- | --- |
| **F8** | Cycle preset: Default (0.65) → Balanced (0.75) → Ultra (0.55) → Off → Default. Saves the config. |

The keybind is in the **UHD-Boost** category under Controls → Key Binds.

## Commands (`/uhdboost`)

| Command | Effect |
| --- | --- |
| `/uhdboost` or `/uhdboost status` | Show on/off, preset, scale, Sodium detection and all module toggles. |
| `/uhdboost on` | Turn the mod on. Restores the 0.65 scale if the preset was Off. |
| `/uhdboost off` | Turn the mod off. Every module becomes a no-op. |
| `/uhdboost preset <default\|balanced\|ultra\|off>` | Apply a preset and save. |
| `/uhdboost scale <0.5-1.0>` | Set the render scale, turn the mod on and save. |
| `/uhdboost reload` | Reload `config/uhdboost.json` from disk. |

## Config (`config/uhdboost.json`)

| Key | Default | Meaning |
| --- | --- | --- |
| `enabled` | `true` | Master switch. |
| `debugHud` | `false` | Small top-left overlay with FPS, preset, scale and Sodium state. |
| `resolution.scale` | `0.65` | 3D world render target scale (0.50–1.00). |
| `foliage.enabled` | `true` | Foliage module switch. |
| `foliage.fastLeaves` | `true` | Force fast leaves. |
| `foliage.cutoutDistance` | `20.0` | Distance in blocks for decorative cutout culling; 0 disables. |
| `foliage.animatedTextureRadius` | `16.0` | Above 0 enables animation upload throttling; 0 disables. |
| `occlusion.enabled` | `true` | Occlusion module switch. |
| `occlusion.radiusChunks` | `4` | Culling only beyond this many chunks (1–16). |
| `occlusion.skipUnderground` | `true` | Skip sections fully below the surface. |
| `occlusion.skipOccluded` | `true` | Skip sections behind solid layers. |
| `occlusion.minSolidLayers` | `3` | Solid blocks needed on the camera ray (1–8). |
| `occlusion.aggressive` | `false` | Risky extra culling; leave off unless you accept holes. |
| `entities.enabled` | `true` | Entity/particle module switch. |
| `entities.maxParticles` | `80` | Per-frame rendered particle cap; 0 = unlimited. |
| `entities.skipAmbientParticles` | `true` | Drop falling-leaf/spore particles at low FPS. |
| `entities.ambientFpsThreshold` | `75` | FPS threshold for ambient particle skipping. |
| `entities.disableEntityShadows` | `true` | Disable entity ground shadows. |
| `entities.cullDistance` | `24.0` | Distance cull for passive/decorative entities and block entities; 0 disables. |
| `entities.cullPassive` | `true` | Cull passive animals beyond the distance. |
| `entities.cullDecoration` | `true` | Cull item frames, paintings and armor stands. |
| `entities.cullBlockEntities` | `true` | Cull signs, chests and banners. |
| `gl.enabled` | `true` | GL module switch. |
| `gl.intelSafePaths` | `true` | Disable the slow Intel multi-draw-indirect terrain path. |

Invalid values are clamped on load; a broken JSON file is backed up as `uhdboost.json.broken`
and replaced by defaults.

## Behaviour notes and limits (read before reporting bugs)

- **Sub-native scaling** runs before the GUI pass, so HUD and text stay sharp. First-person hand
  and screen effects are part of the 3D pass and are therefore scaled too.
- **Occlusion culling** filters the vanilla renderer's visible-section list. Sodium builds its own
  visible-section list, so this module does not cull Sodium terrain; entity and block-entity
  culling still work with Sodium.
- **Foliage distance cutoff** is applied by the vanilla section compiler. Sodium replaces that
  compiler, so the cutoff is inactive with Sodium (fast leaves still apply). On vanilla, sections
  near the cutoff are re-meshed when you enter a new chunk column; set `cutoutDistance` to `0` if
  you prefer no re-mesh work.
- **Animated texture throttling**: 26.3 animates all block-atlas sprites in one global upload, so
  the mod halves that upload rate instead of filtering per block. `animatedTextureRadius` is the
  on/off gate; Sodium's own animated-texture tracking already limits animation work.
- **OpenGL module** only runs on the OpenGL backend. On the Vulkan backend the hook is never
  called and costs nothing. The old GL state cache was removed because it could skip a needed
  OpenGL state change and break the HUD, chat, inventory and the F3 debug screen.
- An old config file that still has `gl.stateCache` keeps working: the unused field is ignored.
- FPS numbers depend on the scene; test with `debugHud: true` and compare at the same spot.

## Build from source

Requires JDK 25 and network access for the first Gradle run.

```
gradlew build --no-daemon --console=plain
```

Output: `build/libs/uhdboost-0.1.0.jar`. The build uses Fabric Loom 1.20.2, Gradle 9.9.4,
Minecraft 26.3 (official Mojang names), Fabric Loader 0.20.1, Fabric API 0.169.4+26.3 and a
`compileOnly` dependency on Sodium `mc26.3-0.9.4-fabric`.
