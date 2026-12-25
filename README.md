![main](images/main.jpg)

# Pearl Helper

> A client-side Fabric mod for Minecraft **1.21.11** that turns ender pearl throwing from guesswork into
> ballistics: plan long-range strikes on a live tactical map, preview every trajectory before it flies,
> land exactly where a fleeing enemy lands, shoot incoming pearls out of the sky with wind charges,
> and hunt down pearl stasis chambers around you.

Every throw is solved against real Minecraft projectile physics — gravity, drag, your movement,
jump/sprint momentum and the terrain in the way. If a line is drawn, it is a line you can actually hit.

![Minecraft](https://img.shields.io/badge/Minecraft-1.21.11-green)
![Fabric Loader](https://img.shields.io/badge/Fabric_Loader-%3E%3D0.20.1-blue)
![Java](https://img.shields.io/badge/Java-21%2B-orange)
![License](https://img.shields.io/badge/License-CC0--1.0-lightgrey)

---

## Table of Contents

- [Features](#features)
- [Requirements](#requirements)
- [Installation](#installation)
- [Quick start](#quick-start)
- [Keybinds](#keybinds)
- [Chat commands](#chat-commands)
- [Configuration](#configuration)
- [How it works](#how-it-works)
- [Project structure](#project-structure)
- [Building from source](#building-from-source)
- [Notes & fairness](#notes--fairness)
- [License](#license)
- [Credits](#credits)

---

## Features

![strike](images/strike.jpg)

### 🎯 Pearl Strike — tactical target manager

Open the Strike Manager to plan a pearl from a bird's-eye view instead of aiming blind:

- **Live tactical map** around you with zoom and pan, showing other players in real time.
- **Orbit camera** that pivots around the point in view, plus a **freecam** (`C`) with adjustable
  sensitivity, ×10 boost and smooth movement for scouting a target before you commit.
- **Range dome** showing exactly how far a pearl can reach from your position — in *Classic* mode or
  *Terrain* mode, where the dome hugs the ground height of the world.
- Click a target, pick an arc (**Stable / Low / High**), and the mod instantly solves a throw for
  standing, jump-throw and sprint-jump depending on which one you can actually make right now.
- **Silent rotation + silent hotbar swap**, optional auto-jump, configurable throw **delay** and
  throw modes: **Instant**, **Confirm** or **Keybind**.
- **Risk guard** — optionally rejects throws whose landing spread (from pearl randomness) could miss
  the target, by a configurable safety radius.
- Optional spread samples and a risk indicator so you know how uncertain a landing is before throwing.

![interceptor](images/interceptor.jpg)

### 🛡️ Interceptor — counter-pearl automation

When an enemy pearls away from you — fleeing, repositioning, or landing past you — the Interceptor
reads their flight path, predicts exactly where they will land, and throws your own pearl to that
same landing spot so you arrive on top of them:

- Match on **impact point** or predicted **player landing**, with optional re-tracking when the enemy
  pearl is released.
- Accurate arc selection (Stable / Low / High), configurable reaction delay in milliseconds.
- Filters so it only reacts to the fights you care about: detection range, minimum distance,
  friends/targets lists, "targets only", and combat detection based on damage you dealt/received
  (with per-condition time windows and "same opponent" / "match all" logic).
- Enemy pearl paths can be drawn on screen so you can see what the Interceptor sees.

![irondome](images/irondome.jpg)

### ⛨ Iron Dome — automatic pearl defense

A dedicated defensive system that watches incoming ender pearls — aimed at you, already inside your
area, or just passing through — and automatically shoots them down with **wind charges**: it solves a
wind-charge shot that intersects the enemy pearl's path and knocks it off course before it lands:

- **Protection radius** and **detection range** are configurable; incoming, already-inside and
  passing-through pearls are all handled.
- Targeting strategies: **Smart**, **Earliest**, **Accuracy**, **Closest** — with priority rules
  (Interceptor first, Iron Dome first, Iron Dome only, or fallback).
- **Movement correction**, **latency/ping compensation** (automatic or manual) and extra-tick tuning,
  because a wind charge that leaves 200 ms late only hits the ground where the pearl used to be.
- Spread analysis with a minimum-confidence threshold before firing.
- Safety options: avoid the knockback of your own wind charge, keep a reserve of wind charges,
  minimum distance, optional retries on missed shots (with max attempts).
- Live HUD and stats: tracked / solved / fired / likely / missed / blocked / cooldown counters.

### 🧵 Trajectory preview

See the arc before you throw — for your own held items and for projectiles already in flight:

- Supported: **ender pearls, bows, crossbows, tridents, snowballs, eggs, XP bottles, splash and
  lingering potions, wind charges, fishing rods** — plus flying arrows, tridents, fireballs, dragon
  fireballs, wither skulls, fireworks and more (each toggleable for held items and in-flight ones,
  including other players' projectiles and mobs').
- Line styles: **Solid, Dashed, Dots, Pulse, Gradient**; configurable thickness, opacity and colour
  (Mint, Sky, Gold, Pink, White).
- Impact markers: ring, cross, box, pulse, dot or none; optional convergence fade near the target,
  offhand mirroring and on-screen offsets (hand / centered / left / custom positions).
- Compare the planned path against the actual flight of your own pearls.

### 🎯 Throw Assist — small corrections, kept honest

Aims your *manual* throws with a small, capped angular correction:

- Maximum correction angle (1–30°), silent rotation, arc preservation.
- Optional corrected-path vs. original-path preview and correction-point marker.
- Target surface filter: correct against **all faces** or the **top face only**, and fall back to a
  normal throw when nothing can be corrected.

### 👁️ Landing ESP

Shows exactly where a flying pearl (yours or anyone else's) is about to land:

- Outline, filled, both, face-only, corners or pulsing render modes with configurable colour,
  fill opacity and outline width.
- Optional impact point, player hitbox projection, distance and flight-time labels.
- Dynamic colour that shifts with urgency, and a spread preview showing the landing uncertainty cone.

### 🛰️ Stasis Finder & waypoints

Automatically scans the loaded chunks around you for pearl stasis chambers — bubble columns pushed
down over soul sand with a pearl resting in them:

- Configurable scan radius and interval; requires bubble column and/or soul sand (both optional).
- A chamber must stay stable for a configurable number of confirm-seconds before it is reported.
- Optional detection of **empty** columns (a chamber that *could* be built there).
- Nearby pulls HUD (max entries, scale, hide-when-empty), sound alerts with repeat delay, and
  persistent **waypoints** with distance / coordinates / direction readouts and optional beams.
  Waypoints are saved per world/server and survive relogging.

### 🖥️ HUD & interface

- Draggable, fully editable HUD: watermark with icon/version, status notices, target HUD,
  Iron Dome HUD and the nearby-pulls list — reposition everything in the built-in **Edit HUD** mode.
- **Feature tips** that periodically explain modules you haven't tried yet (hide-in-combat and
  hide-in-menus options, no-repeat rotation).
- 14-tab settings panel, collapsible groups, sliders + click/scroll editing, keybind tab with
  conflict highlighting (red = conflict), one-click restore of default keys.
- Built-in **debug overlay** and diagnostics for troubleshooting trajectories.

---

## Requirements

| Component        | Version          |
|------------------|------------------|
| Minecraft        | ~1.21.11         |
| Fabric Loader    | ≥ 0.20.1         |
| Fabric API       | any (required)   |
| Java             | 21 or newer      |

Client-only mod (`"environment": "client"`) — no server installation needed.

## Installation

1. Install **Fabric Loader** for Minecraft 1.21.11 and **Fabric API**.
2. Build the mod from source (see [Building from source](#building-from-source)) or drop a release
   jar you built into your `mods` folder.
3. Launch the game, open **Settings**, and bind anything you like — most actions are unbound by default.

> This repository contains **source code only** (`src/`). There is no pre-built jar and no build
> scripts included — drop `src/` into a Fabric Loom template for 1.21.11 to compile it.

## Quick start

1. Put ender pearls in your hotbar.
2. Press **Right Shift** to open Settings and turn on what you need (Trajectory, Landing ESP, …).
3. Press **P** for the Strike Manager, click a target on the map, and throw with **V** — or just use
   the trajectory preview and throw manually.
4. Enable **Interceptor** / **Iron Dome** before engaging in pearl fights.
5. Manage **friends** (ignored by automation) with the middle mouse button on a player, or with
   `+add friend <name>` in chat.

## Keybinds

Defaults (everything is rebindable in **Settings → Keybinds**):

| Action                     | Default        |
|----------------------------|----------------|
| Settings menu              | Right Shift    |
| Strike Manager             | P              |
| Throw at target            | V              |
| Clear target               | X              |
| Switch camera (in Manager) | C              |
| Toggle friend (middle-click a player) | Middle mouse |
| HUD interaction            | Left Alt       |
| Interceptor, Trajectory, Throw Assist, Landing ESP, Iron Dome, Dome preview, Stasis Finder, Nearest pull, Mark nearest, Waypoints, Feature tips, Debug overlay, Edit HUD | *unbound* |

## Chat commands

Commands use a configurable prefix — **`+`** by default (change it in Settings → Keybinds →
*Command prefix*, or with `+prefix <char>`). The short `.`-prefixed aliases (`.add`, `.toggle`, …)
also work.

```
+help                                  list command groups
+menu | +strike | +hud                 open a panel
+toggle <module>                       interceptor, trajectory, throwassist, landingesp,
                                       watermark, debug, dome, irondome, stasis, waypoints
+status                                print the state of every module
+version                               print the mod version

+add friend|target <name>              manage the friend / target lists
+remove friend|target <name>
+list friends|targets  /  +clear friends|targets

+target set <x> <y> <z>                lock a strike target at coordinates
+target info  /  +target clear
+throw                                 throw at the locked target

+bind <action> <key>  /  +bind list  /  +bind reset
+unbind <action>

+irondome status | range <m> | preview | stats | resetstats
+stasis list | nearest | waypoint <id> | ignore <id> | clear
+waypoint list | remove <id> | clear | toggle
+tips on | off | next

+config save | reload | reset confirm
```

## Configuration

All settings, keybinds, friends/targets lists, HUD positions and stasis waypoints are stored in:

```
config/pearlhelper.json
```

- The file is written atomically (temp file + move) and only overwritten on successful saves —
  a broken config never destroys your existing one.
- Older configs are migrated automatically (pre-3.5 / pre-4.0 / pre-4.5 backups are kept next to
  the original file).
- `+config reset confirm` restores default settings while keeping your lists and keybinds.

## How it works

- **Ballistics solver** (`Flight`, `Launch`, `Envelope`) — simulates the discrete per-tick projectile
  motion Minecraft actually uses, searching standing / jump / sprint-jump launches and refining
  yaw/pitch against the exact landing point, including block collision along the path.
- **Interception math** (`InterceptMath`) — predicts where an enemy pearl will land (sampling its path
  tick by tick), then aims your pearl at that same landing point with ping-aware delay, so you touch
  down right where they do.
- **Iron Dome** (`IronDome`) — tracks hostile in-flight pearls, scores candidate **wind-charge** shots
  by strategy, and fires them silently (rotation/swap never visibly move your crosshair) to intersect
  and knock the enemy pearl out of the sky.
- **Rendering** — everything is drawn client-side in the HUD/world overlay: trajectories, impact
  markers, landing ESP, the range dome (with terrain height sampling), and the tactical map.
- **Stasis scanning** (`Stasis`) — walks chunk sections looking for soul sand under upward bubble
  columns and confirms a resting pearl stays at the same position across multiple scans.

## Project structure

```
src/
├── main/
│   └── resources/
│       ├── fabric.mod.json            mod metadata: id "pearlhelper", client-only, MC 1.21.11
│       └── assets/pearlhelper/lang/   keybind/category translations
└── client/
    ├── resources/pearlhelper.mixins.json
    └── java/dev/pearl/
        ├── Pearl.java          entry point, keybinds, interception tick loop, throw execution
        ├── Config.java         ~180 settings, friends/targets, atomic JSON config w/ migration
        ├── Flight.java  Launch.java  Envelope.java   projectile solver & simulation
        ├── InterceptMath.java  IronDome.java         landing-point interception & wind-charge defense
        ├── Strike.java  RangeDome.java  DomePreview.java  CameraFlight.java   tactical map & cameras
        ├── Projectiles.java  LandingEsp.java  Assist.java  trajectory / ESP / throw assist
        ├── Stasis.java         stasis chamber scanner & waypoints
        ├── Hud.java  Settings.java  OverlayPanel.java  PanelScreen.java  Diagnostics.java
        ├── Commands.java       chat command system
        └── mixin/              11 client mixins (camera, network, movement, render hooks)
```

## Building from source

This repo ships `src/` only. To build:

1. Create a **Fabric Loom** project for **Minecraft 1.21.11**, **Java 21**, with Fabric API —
   or copy these folders into the `fabric-example-mod` template structure:
   `src/main/...` and `src/client/...` (split client source set, as in recent templates).
2. Make sure `src/client/resources/pearlhelper.mixins.json` is registered in `fabric.mod.json`
   (already declared) and that the `${version}` placeholder in `fabric.mod.json` is expanded
   by your build (Loom does this automatically from `gradle.properties` → `mod_version`).
3. Build with `./gradlew build` — the jar lands in `build/libs/`; drop it into `mods/`.

## Notes & fairness

Pearl Helper is a client-side mod: it only reads game state your client already has and throws
pearls through the normal item-use path. Automation features (Interceptor, Iron Dome, Strike
throws) act on your behalf, so **check your server's rules** before using them in competitive
play — many servers restrict or ban such automation. Use responsibly.

## License

MIT — see `fabric.mod.json`. Do whatever you want, just credit me.

## Credits

- keplerqq (idea, coding everything.)
- SPECIAL THANKS TO: GPT 6.3 ASTRA
