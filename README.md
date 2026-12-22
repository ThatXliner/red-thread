![Red Thread: unlimited breadcrumbs for Minecraft 26.4.1](docs/art/banner.png)

# Red Thread

**Unlimited breadcrumbs for Minecraft 26.4.1.**

A port of [PurelyAndy's Breadcrumbs](https://github.com/PurelyAndy/Breadcrumbs) (MIT), named after Ariadne's thread through the Labyrinth. It's a client-side trail recorder for cave trips for Fabric, and it works on any server because the server needs nothing installed.

| | |
| --- | --- |
| ![The trail drawn through solid rock](docs/screenshots/through-walls.png) | ![Trail markers at a cave entrance](docs/screenshots/cave-entrance.png) |
| Drawn through rock, so you can see where the tunnel goes. Night vision was on for this shot. | Each trail's start gets a waypoint-style marker. Look at one to see its name. |
| ![The trail menu listing three named trails](docs/screenshots/trail-menu.png) | ![Trail before disconnecting](docs/screenshots/before-reconnect.png) ![The same trail continued after reconnecting](docs/screenshots/after-reconnect.png) |
| The trail menu (`/redthread menu`). | Before and after reconnecting to a server: recording picks up where it stopped. |

## Install

Download the jar from [Releases](https://github.com/ThatXliner/red-thread/releases).

1. Install Fabric Loader 0.20.1 or later for Minecraft 26.4.1.
2. Put `redthread-2.3.0+26.4.1.jar` and Fabric API (0.170.0+26.4.1 or later) in your `mods` folder.

## Use

| Key or command | Effect |
| --- | --- |
| `/redthread menu` | Open the trail menu. It has no key by default; you can bind one in Controls |
| `]` | Start or stop recording |
| `[` | Show or hide all trails |
| `/redthread` | Recording state and the selected trail's point count, length, and distance to its start |
| `/redthread start`, `stop`, `show`, `hide` | Same as the keys |
| `/redthread clear` | Delete the points of the selected trail |
| `/redthread throughwalls on`, `off` | Draw trails through blocks, or hide them behind blocks |
| `/redthread width <0.5-20>` | Set the line width |

You can change the keys, or give the menu a key, under Options, Controls, Red Thread.

### Trail menu

The menu lists every trail in the current world and dimension, the way a minimap mod lists waypoints. Each row shows the trail's color, name, point count, length, and how far you are from its start.

- **New trail** starts a trail and records into it. Type its name right away.
- **Record** and **Stop** pick the trail that new points go into. Only one trail records at a time.
- **Color** cycles through 8 colors.
- **Hide** and **Show** toggle one trail. `[` still hides all of them.
- **Delete** asks first, then removes the trail and its points.
- **Through walls** switches between drawing trails through blocks and hiding them behind blocks. The start markers stay visible either way.
- **Line width** cycles through 1, 2, 3, 4, 6 and 8.

Each trail's start gets a waypoint-style marker: a square in the trail's color with its initial, and your distance to it in blocks underneath. Markers stay the same size on screen at any distance. Look toward one to see the trail's name. Trails that start in the same place share one marker group. A red corner dot marks the trail you're recording.

## Behavior

- **No length limit, no expiry.** Every point stays until you delete the trail.
- **Arrows point back toward the start.** A marker in the trail's color shows its first point.
- **Persistent.** Trails are saved per server (or per singleplayer world) and per dimension in `.minecraft/redthread/<world>/<dimension>/`. Each trail's points are in `<id>.bct`, and names, colors, and visibility are in `trails.json`. If you disconnect or crash while recording, recording resumes into the same trail when you rejoin. The point files are append-only, so a long trail is never rewritten in full.
- **Upgrading from Breadcrumbs 2.0.0 or 2.1.0.** This mod used to be called Breadcrumbs. On first launch, `.minecraft/breadcrumbs/` moves to `.minecraft/redthread/` and `config/breadcrumbs.json` is copied to `config/redthread.json`. A 2.0.0 single trail becomes "Trail 1" the first time you enter its dimension. Key bindings reset to their defaults once, because their names changed.
- **Breaks on teleports.** If you move more than 8 blocks in one tick (a teleport, respawn, or portal), the trail starts a new segment instead of drawing a line across the gap.
- **Draws only what is near you.** Only the trail within `renderDistance` blocks is drawn. Points are indexed in blocks of 64, so the per-frame cost depends on how much trail is nearby, not on its total length.

## Config

`config/redthread.json` is created on first launch. You can edit it with the game closed.

**Optional settings screen.** If you also install [Mod Menu](https://modrinth.com/mod/modmenu) and [Cloth Config](https://modrinth.com/mod/cloth-config), open Mods, then Red Thread, then the settings button. Changes are saved to the same file and apply right away. Neither mod is required. Without them, Red Thread runs on Fabric API alone.

| Key | Default | Meaning |
| --- | --- | --- |
| `pointSpacing` | `0.5` | Blocks between recorded points |
| `renderDistance` | `48` | Only trail within this many blocks is drawn |
| `renderThroughWalls` | `true` | Draw the trail through blocks |
| `arrowEvery` | `12` | One arrow every N points |
| `arrowColor` | yellow | `#RRGGBB` or `#AARRGGBB` |
| `showLabels` | `true` | Show the start markers |
| `lineWidth` | `3` | Line width |

## Comparison with similar mods

Other mods solve the same problem in different ways, and each is worth a look. This table was checked against each project's Modrinth page and source code on 2026-12-21.

| Mod | Loader | Minecraft versions | Needs server install? | Trail length limit | How it starts | Direction cue |
| --- | --- | --- | --- | --- | --- | --- |
| **Red Thread** (this mod) | Fabric | 26.4.1 | No | None | Key (`]`) or the trail menu | Arrows pointing back to the start, plus waypoint-style start markers |
| [Breadcrumbs](https://modrinth.com/mod/breadcrumbs) by PurelyAndy | Fabric | 1.20.1 to 1.21.5 | No | None | Key | Arrows along the trail |
| [Ariadne's Thread](https://modrinth.com/mod/ariadnes-thread) by aaronhowser1 | Forge, NeoForge | 1.19.2 to 1.21.1 | Yes | None by default; optional cap | Right-click a craftable thread item | Color gradient from start to end |
| [Footsteps Trail](https://modrinth.com/mod/footsteps-trail) | Fabric, Forge, NeoForge | 1.12.2 to 26.4 | No | Up to 500 footprints back or 300 seconds (default 50 or 60 s) | Key (`Z`) | Footprints face the way you walked |
| [PathTracker](https://modrinth.com/mod/pathtracker) by itamarcps | Fabric | 1.20 to 1.21.4 | No | None | Key (`K`) | Colored lines, no arrows |

Notes:

- **Breadcrumbs** is the mod Red Thread was ported from. It keeps the trail in memory only, so it is gone when you leave the world. With smoothing on (the default), [it re-smooths the whole trail](https://github.com/PurelyAndy/Breadcrumbs/blob/b058a677158906aedda13311803a7ea28f494310/src/main/java/tech/encrusted/breadcrumbs/State.java#L127) on [every frame](https://github.com/PurelyAndy/Breadcrumbs/blob/b058a677158906aedda13311803a7ea28f494310/src/main/java/tech/encrusted/breadcrumbs/Breadcrumbs.java#L57) while recording. Red Thread dropped smoothing so the cost stays flat on long trails.
- **Ariadne's Thread** saves your position [every 20 ticks by default](https://github.com/Berry-Club/Ariadnes-Thread/blob/3f86d6a40405ef29063132563ec704124756b89b/src/main/kotlin/dev/aaronhowser/mods/ariadnesthread/config/ServerConfig.kt#L35) if you moved far enough, and [stores the points on the item](https://github.com/Berry-Club/Ariadnes-Thread/blob/3f86d6a40405ef29063132563ec704124756b89b/src/main/kotlin/dev/aaronhowser/mods/ariadnesthread/item/ThreadItem.kt#L52). Its [maximum point count](https://github.com/Berry-Club/Ariadnes-Thread/blob/3f86d6a40405ef29063132563ec704124756b89b/src/main/kotlin/dev/aaronhowser/mods/ariadnesthread/config/ServerConfig.kt#L43) is 0 (unlimited) unless you set one. It was itself inspired by AtomicStryker's Magic Yarn.
- **Footsteps Trail** draws footprints that fade by design. It's a good fit if you want recent tracks rather than a permanent record. It is closed source, so its row comes from its Modrinth page.
- **PathTracker** [saves paths to disk](https://github.com/itamarcps/pathtracker/blob/c405ecc08fcc873b5b8e2d187cdbf0e39cb24e31/src/main/java/com/pathtracker/PathStorageSessions.java) per dimension and supports multiple named sessions.

Pick Red Thread if you play Fabric 26.4.1, want a trail with no length limit that is saved across sessions, and can't install anything on the server.

## Build

Requires JDK 25.

```sh
./gradlew build              # jar in build/libs, runs the unit tests
./gradlew runClientGameTest  # in-game test: singleplayer, reopen, the menu, a 1M-point trail, a dedicated server
./gradlew runClientGameTest -PwithOptionalMods  # the same, with Mod Menu and Cloth Config, plus the settings screen
./gradlew runClientGameTest -Pscreenshots  # retakes the README screenshots into build/run/clientGameTest/screenshots
```

## Credits and disclosure

- **Derivative work.** Red Thread is a port of [PurelyAndy's Breadcrumbs](https://github.com/PurelyAndy/Breadcrumbs), which is MIT licensed. The original copyright is kept in [LICENSE](LICENSE).
- **AI assistance.** Most of the code and docs were written with an AI coding assistant (Claude). The author directed and reviewed the work, and an automated in-game test checks it in a real Minecraft client and server.
- **Screenshots.** The screenshots are real in-game captures. A script in the in-game test generates a normal world (seed 20261221), walks a real cave, and presses F2. It places the torches and turns on night vision for the through-rock shot.
- **Banner.** The banner is built by [docs/art/banner.py](docs/art/banner.py) from the cave screenshot, the icon, and [Pixelify Sans](docs/art/fonts/OFL.txt) (SIL Open Font License).
- **Icon.** The icon is Minecraft's own string item texture, recolored red by [docs/art/recolor.py](docs/art/recolor.py). The script reads the texture from your game jar, so the original is not stored here.
