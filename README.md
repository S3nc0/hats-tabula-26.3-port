# Minecraft Hats & Tabula (26.3 Fabric Port)

This project is an unofficial port of iChun's **Hats** and **Tabula** mods (and the **iChunUtil** library) to Minecraft 26.3 on the Fabric loader.

## Credits & License
- Original author and creator: **iChun** ([https://github.com/iChun](https://github.com/iChun))
- Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0). See [COPYING](COPYING) and [COPYING.LESSER](COPYING.LESSER) for details. Every jar ships both files.
- This is an unofficial community port and is not affiliated with or endorsed by iChun or Mojang Studios.

## Modules
- `:tabula-format`: Pure Java library for reading, writing, and validating Tabula `.tbl` model files (no Minecraft dependency).
- `:ichunutil`: Modern port of iChunUtil to 26.3 Fabric (config system, BNS window GUI toolkit, key handling).
- `:hats`: Hats mod for 26.3 Fabric.
- `:tabula`: Tabula in-game model editor mod for 26.3 Fabric.

## Installing
Requires Minecraft 26.3, Fabric Loader 0.20.1+, Fabric API 0.166.2+26.3 and Java 25. The `.tbl` library is bundled inside the Hats and Tabula jars.

| Jar | Needs | Side |
|---|---|---|
| `ichunutil-<version>.jar` | Fabric API | client and server |
| `hats-<version>.jar` | iChunUtil | client and server (the server decides who wears what) |
| `tabula-<version>.jar` | iChunUtil | client (the editor is client-side; harmless on a server) |

On first start Hats extracts its bundled hats into `config/hats/`. Put your own `.tbl` hats in that folder and run `/hats reload`.

## Controls
| Key / place | What it does |
|---|---|
| `H` ("Hats Menu", rebindable under Controls → Inventory) | Opens the hat screen: pick, wear, take off, colour and accessorise unlocked hats |
| "T" button next to Quit on the title screen | Opens the Tabula editor |
| Tabula: left drag / right drag / middle or Shift+right drag / wheel | Select and move with the gizmo / orbit / pan / zoom |
| Tabula: Ctrl/Cmd+Z, Ctrl/Cmd+Shift+Z or Ctrl/Cmd+Y, Ctrl/Cmd+D, Delete, Home | Undo, redo, duplicate, delete, reset camera |

## Commands (operators)
```
/hats setHat <targets> [silent] <names>      put hats on entities ("Top Hat" or "Top Hat:Accessory")
/hats getHat <target>                        show what an entity wears
/hats addCount <player> <names> <count>      give or take hats in a player's inventory
/hats remove <player> <names>                remove a hat from a player's inventory
/hats clear <player>                         clear a player's hat inventory
/hats reload                                 re-read config/hats
/hats reextract hats                         re-extract the bundled hats
```

## Building and testing
JDK 25 is required.
```
./gradlew build                          # all modules, -Werror, unit tests
scripts/client-gametest.sh hats          # in-game tests (needs a display)
scripts/client-gametest.sh tabula
scripts/client-gametest.sh ichunutil
```
Jars land in `<module>/build/libs/`. Screenshots from the in-game tests land in `<module>/build/run/clientGameTest/screenshots/`.

## Documentation
- `docs/FEATURES.md`: every feature of the originals, with its port status and the test that proves it.
- `docs/PORTING_NOTES.md`: what changed from 1.16 and why.
- `docs/API_NOTES.md`: every Minecraft/Fabric symbol used, checked against the 26.3 sources.
- `CHANGELOG.md`: release notes.
