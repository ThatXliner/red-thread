# Breadcrumbs for Minecraft 26.4.1 (Fabric)

A client-side trail recorder for cave trips, ported from [PurelyAndy/Breadcrumbs](https://github.com/PurelyAndy/Breadcrumbs) (MIT). It works on any server, because the server needs nothing installed.

## Install

Download the jar from [Releases](https://github.com/ThatXliner/breadcrumbs/releases).

1. Install Fabric Loader 0.20.1 or later for Minecraft 26.4.1.
2. Put `breadcrumbs-2.0.0+26.4.1.jar` and Fabric API (0.170.0+26.4.1 or later) in your `mods` folder.

## Use

| Key or command | Effect |
| --- | --- |
| `]` | Start or stop recording |
| `[` | Show or hide the trail |
| `/breadcrumbs` | Recording state, point count, trail length, and distance to the start |
| `/breadcrumbs start`, `stop`, `show`, `hide` | Same as the keys |
| `/breadcrumbs clear` | Delete the trail for the current dimension |

You can rebind both keys under Options, Controls, Breadcrumbs.

## Behavior

- **No length limit, no expiry.** Every point stays until you run `/breadcrumbs clear`.
- **Arrows point back toward the start.** A green marker shows the first point.
- **Persistent.** Trails are saved per server (or per singleplayer world) and per dimension in `.minecraft/breadcrumbs/`. If you disconnect or crash while recording, recording resumes when you rejoin. The save file is append-only, so a long trail is never rewritten in full.
- **Breaks on teleports.** If you move more than 8 blocks in one tick (a teleport, respawn, or portal), the trail starts a new segment instead of drawing a line across the gap.
- **Draws only what is near you.** Only the trail within `renderDistance` blocks is drawn. Points are indexed in blocks of 64, so the per-frame cost depends on how much trail is nearby, not on its total length.

## Config

`config/breadcrumbs.json` is created on first launch:

| Key | Default | Meaning |
| --- | --- | --- |
| `pointSpacing` | `0.5` | Blocks between recorded points |
| `renderDistance` | `48` | Only trail within this many blocks is drawn |
| `renderThroughWalls` | `true` | Draw the trail through blocks |
| `arrowEvery` | `12` | One arrow every N points |
| `lineColor`, `arrowColor`, `startColor` | cyan, yellow, green | `#RRGGBB` or `#AARRGGBB` |
| `lineWidth` | `3` | Line width |

## Build

Requires JDK 25.

```sh
./gradlew build              # jar in build/libs, runs the unit tests
./gradlew runClientGameTest  # in-game test: singleplayer, reopen, a 1M-point trail, a dedicated server
```
