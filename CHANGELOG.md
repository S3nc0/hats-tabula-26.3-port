# Changelog

## 1.0.0-alpha.3 (2026-11-21)

Modern menus on the Cobble M3 design system (vanilla first, Material 3 second; `docs/ADR-011-cobble-m3.md`) and 100 new
hats. The old BNS screens stay available behind a config switch.

### Hats
- 100 new hats (30 common, 25 uncommon, 20 rare, 15 epic, 10 legendary), generated from specs in `hats-data/` and
  shipped in `hats_extra.zip`; they extract into `config/hats/extra/` next to the original set (313 hats in total).
  Previews and contact sheets are in `hats-data/previews/`.
- Hat names and descriptions come from lang keys (`hats-lang-key:` note) when the key exists.
- Server option `bundledExtraHats` (default on): off plus `/hats reload` loads only the original set; owned extra hats
  stay in players' inventories.
- New hat screen (`H`): filters, a virtualised grid of item-slot cells with 3D previews, details with preview, colour,
  accessories and Wear / Take Off, rarity progress bars. Works with keyboard only and down to 400x240. The old screen is
  `legacyHatsMenu = true`.
- Saves from 1.0.0-alpha.2 load unchanged.

### Tabula
- New editor screen: menu bar, outliner with drag-to-reparent, visibility, locks and inline rename, inspector with
  maths in number fields, texture panel, project properties, file browser, shortcuts list. The old workspace is
  `legacyEditor = true`.
- New viewport: move, rotate and scale gizmos (one undo step per drag), Front / Side / Top / Iso views, focus on the
  selection (`F`), corner axis key, hat head reference.

### iChunUtil
- UI kit re-themed to Cobble M3: Classic (default) and Dark themes, vanilla button, field, slider, tab and scroller
  sprites, green primary and red danger buttons, full-screen confirm dialogs, top-right toasts, an experience-bar style
  progress widget. Animations are off by default. The `light` theme name still works as an alias of `classic`.

### Tests
- In game: old-save loading, the `bundledExtraHats` toggle, every extra hat loading with its translated name, the hat
  screen with 520 hats (13 ms to first frame, 6.6 ms frames while scrolling, only visible cells drawn), the Tabula
  editor and viewport with real mouse input, and the editor's open/save round trip on all 26 fixtures.
- Each menu was cross-reviewed by a second worker (`docs/reviews/`).

### Known gaps
- Unverified by a test run: Tabula's Load Texture file-browser layout, arrow-key orbit in the viewport, and the mouse
  wheel on the inspector scrollbar at 320x180 (`docs/reviews/tabula-editor-cross-review.md`).
- Hat trading and the Hat Launcher are still not ported.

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
