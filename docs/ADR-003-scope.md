# ADR-003: Scope (MVP vs. later)

Status: **PROPOSED, waiting for the human to confirm** (prompt §10: scope cuts are the human's call)

## MVP
- **Hats:** HAT-01 loading, HAT-02 metadata/rarity, HAT-03 mob spawning, HAT-04 drops/unlock, HAT-05 inventory + persistence, HAT-06 selection GUI, HAT-07 colour, HAT-08 accessories, HAT-09 rendering, HAT-11 sync, HAT-12 `/hats` commands, HAT-14 HeadInfo, HAT-15 options + keybind
- **Tabula:** TAB-01 viewport, TAB-02 `.tbl` I/O, TAB-03 hierarchy, TAB-04 transforms, TAB-05 textures/UV, TAB-06 undo/redo, TAB-11 export to Hats folder, TAB-12 ghost reference model

## Later (tracked in FEATURES.md)
- HAT-10 Hat Launcher item + projectile
- HAT-13 advancements + unlock toasts
- TAB-07 vanilla model importer
- TAB-08 legacy v1–4 / Techne import (no real fixtures exist; see FIXTURES.md)
- TAB-09 Java / block-JSON export
- TAB-10 head/hand info exporter
- TAB-13 Tabula Rasa block
- TAB-14 multiplayer sessions
- Server→client hat model transfer (ADR-001)

## Note
The original Hats had hat trading/worth between players. `hats-worth` metadata is **parsed** in MVP (round-trip safe), but any trading GUI is "later" unless the human says otherwise.
