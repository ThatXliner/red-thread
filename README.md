# Red Thread

**Unlimited breadcrumbs for Minecraft 26.4.1.**

A port of [PurelyAndy's Breadcrumbs](https://github.com/PurelyAndy/Breadcrumbs) (MIT), named after Ariadne's thread through the Labyrinth. It's a client-side trail recorder for cave trips for Fabric, and it works on any server because the server needs nothing installed.

## Install

Download the jar from [Releases](https://github.com/ThatXliner/red-thread/releases).

1. Install Fabric Loader 0.20.1 or later for Minecraft 26.4.1.
2. Put `redthread-2.2.0+26.4.1.jar` and Fabric API (0.170.0+26.4.1 or later) in your `mods` folder.

## Use

| Key or command | Effect |
| --- | --- |
| `B` | Open the trail menu |
| `]` | Start or stop recording |
| `[` | Show or hide all trails |
| `/redthread` | Recording state and the selected trail's point count, length, and distance to its start |
| `/redthread start`, `stop`, `show`, `hide` | Same as the keys |
| `/redthread clear` | Delete the points of the selected trail |

You can rebind the keys under Options, Controls, Red Thread.

### Trail menu

The menu lists every trail in the current world and dimension, the way a minimap mod lists waypoints. Each row shows the trail's color, name, point count, length, and how far you are from its start.

- **New trail** starts a trail and records into it. Type its name right away.
- **Record** and **Stop** pick the trail that new points go into. Only one trail records at a time.
- **Color** cycles through 8 colors.
- **Hide** and **Show** toggle one trail. `[` still hides all of them.
- **Delete** asks first, then removes the trail and its points.

Each trail's name and distance float over its first point, and the label stays readable from far away.

## Behavior

- **No length limit, no expiry.** Every point stays until you delete the trail.
- **Arrows point back toward the start.** A marker in the trail's color shows its first point.
- **Persistent.** Trails are saved per server (or per singleplayer world) and per dimension in `.minecraft/redthread/<world>/<dimension>/`. Each trail's points are in `<id>.bct`, and names, colors, and visibility are in `trails.json`. If you disconnect or crash while recording, recording resumes into the same trail when you rejoin. The point files are append-only, so a long trail is never rewritten in full.
- **Upgrading from Breadcrumbs 2.0.0 or 2.1.0.** This mod used to be called Breadcrumbs. On first launch, `.minecraft/breadcrumbs/` moves to `.minecraft/redthread/` and `config/breadcrumbs.json` is copied to `config/redthread.json`. A 2.0.0 single trail becomes "Trail 1" the first time you enter its dimension. Key bindings reset to their defaults once, because their names changed.
- **Breaks on teleports.** If you move more than 8 blocks in one tick (a teleport, respawn, or portal), the trail starts a new segment instead of drawing a line across the gap.
- **Draws only what is near you.** Only the trail within `renderDistance` blocks is drawn. Points are indexed in blocks of 64, so the per-frame cost depends on how much trail is nearby, not on its total length.

## Config

`config/redthread.json` is created on first launch:

| Key | Default | Meaning |
| --- | --- | --- |
| `pointSpacing` | `0.5` | Blocks between recorded points |
| `renderDistance` | `48` | Only trail within this many blocks is drawn |
| `renderThroughWalls` | `true` | Draw the trail through blocks |
| `arrowEvery` | `12` | One arrow every N points |
| `arrowColor` | yellow | `#RRGGBB` or `#AARRGGBB` |
| `showLabels` | `true` | Show trail names over their start points |
| `lineWidth` | `3` | Line width |

## Build

Requires JDK 25.

```sh
./gradlew build              # jar in build/libs, runs the unit tests
./gradlew runClientGameTest  # in-game test: singleplayer, reopen, the menu, a 1M-point trail, a dedicated server
```
