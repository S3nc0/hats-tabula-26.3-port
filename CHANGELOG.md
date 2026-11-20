# Changelog

## 1.0.0-alpha.2 (2026-11-20)

First full port of Hats, Tabula and iChunUtil to Minecraft 26.3 Fabric. Feature-by-feature status and the test behind each
claim are in `docs/FEATURES.md`; differences from 1.16 are in `docs/PORTING_NOTES.md`.

### Hats
- Loads the bundled hats (213 hats, 275 accessories) and any `.tbl` in `config/hats/`; `/hats reload` and `/hats reextract hats`.
- Mobs spawn wearing seeded-rarity hats; killing them unlocks the hat and its accessories.
- Head positions for all 93 vanilla living entities checked against the 26.3 models (`docs/HEAD_INFO_AUDIT.md`).
- Hats, colours (HSB) and accessories render on players and mobs; the server decides who wears what and syncs it.
- Hat inventories, worn hats and mob hats persist across world reloads and server restarts.
- `/hats` command suite (setHat, getHat, addCount, remove, clear, reload, reextract).
- `H` opens the hat screen.

### Tabula
- `.tbl` read/write library (`tabula-format`) that reads 1.16-era projects unchanged.
- In-game editor (title screen "T" button): orthographic viewport with picking, move gizmo and ghost player; model tree,
  part/box info, texture panel; New/Open/Save/Save As over `tabula/projects/`; undo/redo for every change.
- "New Hat" starts from the Hats template and "Export Hats" puts the model straight into Hats.

### iChunUtil
- Config system with an in-game editor, BNS window GUI toolkit on the 26.3 GUI pipeline (SDL3 text focus), key handling
  that also catches taps shorter than a tick.

### Hardening
- 100 mobs wearing 20 different hats: frame time logged against the same mobs without hats, no spikes
  (`HardeningClientGameTest`).
- Five F3+T resource reloads plus hat reloads keep the hat texture count level; leaving the world releases all of them.
- Fixed: hat textures stayed alive on the title screen after leaving a world.

### Known gaps
- Hat trading, worth and selling, unlock toasts and the remaining "Later" features in `docs/FEATURES.md` are not ported.
- Two separate clients on one LAN game has not been run by hand (dedicated-server sync is tested).
