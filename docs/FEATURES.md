# Features Specification: Hats & Tabula

This document specifies all user-visible features across the **Hats** and **Tabula** mods, detailing their current implementation in the reference codebases, step-by-step manual test procedures, and suggested scope classification (MVP vs. Later).

> [!NOTE]
> Scope recommendations (MVP vs. Later) provide architectural guidance based on project priorities and complexity. The final scope boundary is decided by the coordinator and human reviewer in ADR-003.

---

## 1. Feature Summary & Scope Matrix

| Feature ID | Mod | Feature Name | Suggested Scope | Complexity / Risk | Key Focus |
|---|---|---|:---:|:---:|---|
| `HAT-01` | Hats | Hat Discovery & Resource Loading | **MVP** | Medium | Folder scanning, zip extraction, asynchronous model loading |
| `HAT-02` | Hats | Hat Metadata & Rarity Engine | **MVP** | Low | Seeded pseudo-random rarity, custom pools, worth |
| `HAT-03` | Hats | Mob Hat Spawning | **MVP** | Medium | Entity spawn hook, config chance/weights, mob pool filtering |
| `HAT-04` | Hats | Mob Hat Drops & Unlocking | **MVP** | Medium | Mob kill detection, server inventory unlock, client toast |
| `HAT-05` | Hats | Player Hat Inventory & Persistence | **MVP** | High | Fabric Data Attachment API, versioned codecs, relog persistence |
| `HAT-06` | Hats | Hat Selection & Management GUI | **MVP** | High | BNS GUI workspace, 3D model preview, SDL3 focus, search/filter |
| `HAT-07` | Hats | Hat Color & HSB Customization | **MVP** | High | Dynamic texture generation, GPU texture memory management |
| `HAT-08` | Hats | Hat Accessories & Layering | **MVP** | Medium | Multi-level accessory hierarchy, part hiding (`hideParent`) |
| `HAT-09` | Hats | In-World Living Entity Hat Rendering | **MVP** | High | Decoupled 26.3 RenderState extraction, feature render layer |
| `HAT-10` | Hats | Hat Launcher Item & Projectile | Later | Medium | 3D item renderer, custom projectile entity, impact equipping |
| `HAT-11` | Hats | Server-Authoritative Network Sync | **MVP** | High | Custom payload networking, client-to-server validation |
| `HAT-12` | Hats | Command Suite (`/hats`) | **MVP** | Medium | Brigadier commands for giving, unlocking, rehatifying |
| `HAT-13` | Hats | Advancements & Unlock Toasts | Later | Low | Custom criteria triggers, GUI toast notifications |
| `HAT-14` | Hats | HeadInfo Entity Anchoring System | **MVP** | High | Offsets/scales for diverse mob anatomy (quadrupeds, baby mobs) |
| `HAT-15` | Hats | Hat Options & Keybindings | **MVP** | Low | Fabric KeyBindingHelper, client toggle settings |
| `TAB-01` | Tabula | Model Editor Workspace & Viewport | **MVP** | High | 3D orbital camera, grid/axes rendering, windowing |
| `TAB-02` | Tabula | Project File I/O (`.tbl` save/load) | **MVP** | Medium | File picker, pure-Java `tabula-format` integration |
| `TAB-03` | Tabula | Model Hierarchy & Part Tree | **MVP** | Medium | Add/delete/duplicate, parent/child transforms, visibility toggle |
| `TAB-04` | Tabula | Part & Box Transformations | **MVP** | High | Numerical text inputs, SDL3 focus handling, live updates |
| `TAB-05` | Tabula | Texture Mapping & UV Management | **MVP** | Medium | 2D UV sheet viewer, UV rectangle dragging, texture reload |
| `TAB-06` | Tabula | Undo / Redo History Stack | **MVP** | Medium | Action stack snapshots, state integrity |
| `TAB-07` | Tabula | Vanilla Minecraft Model Importer | Later | Medium | Reading vanilla entity models into Tabula parts |
| `TAB-08` | Tabula | Legacy Project Importer (Techne/v1-4) | Later | Low | Converting legacy `CubeInfo` to modern `Part`/`Box` |
| `TAB-09` | Tabula | Java & Block JSON Exporter | Later | Low | Code generation for `EntityModel` and block JSON |
| `TAB-10` | Tabula | Head / Hand Info Exporter | Later | Low | Visual anchor positioning tool with googly eye preview |
| `TAB-11` | Tabula | Hats Direct Integration Plugin | **MVP** | Low | Toolbar button to open/export hats directly to Hats folder |
| `TAB-12` | Tabula | Reference / Ghost Model Overlay | **MVP** | Low | Translucent player model in viewport for scale reference |
| `TAB-13` | Tabula | Tabula Rasa In-World Display Block | Later | High | Block entity with custom in-world model renderer |
| `TAB-14` | Tabula | Multiplayer Collaborative Sessions | Later | High | Multi-client session synchronization, fragment packets, chat |

### Port status (updated at each gate)

Evidence is a gametest name (`scripts/client-gametest.sh <module>`), a production-server run, or "UNVERIFIED".

| Feature ID | Status | Evidence |
|---|---|---|
| `HAT-01` | Done (Gate 4) | `HatsClientGameTest`: 213 bundled hats extracted and loaded; production server log "213 hats, 275 accessories"; `/hats reload`. Plus 100 generated extra hats (`hats_extra.zip`, `config/hats/extra/`, 313 hats loaded), translated names via `hats-lang-key:` (`ExtraHatsClientGameTest`); `bundledExtraHats=false` + `/hats reload` drops them and switching back restores them (`SaveCompatClientGameTest`) |
| `HAT-02` | Done (Gate 4) | Seeded rarity pools (`HatPools`); mob rolls in `HatsClientGameTest`. Worth/selling is part of HAT-10 (Later) |
| `HAT-03` | Done (Gate 4) | `HeadInfoClientGameTest` + mob hat sync checks; config chance/weights in `hats_port-server.toml` |
| `HAT-04` | Done (Gate 4) | `HatsClientGameTest`: kill unlocks hat and accessories. Unlock toast is HAT-13 (Later); an action-bar message is shown |
| `HAT-05` | Done (Gate 4) | `HatsClientGameTest`: inventory, worn and mob hats persist across world reload; production server restart keeps a mob hat. Player data in the 1.0.0-alpha.2 format loads unchanged from a real world save, unknown hats kept (`SaveCompatClientGameTest`) |
| `HAT-06` | Done (Gate 5) | `HatsGuiClientGameTest`: H opens the screen; hat grid, search (SDL3 text input), sorter/filters, preview, Wear/Take off; keyboard-only (Tab/arrows/Enter) and mouse-only; GUI scales 1-4 and 640x360 in bounds; screenshots `hats_gui_*`. Untested: Ctrl+Enter options shortcut, sorter drag-reorder, keyboard slider stepping. Redesigned Cobble M3 screen (`HatsScreen`, ADR-011) is the default, old BNS screen behind `legacyHatsMenu`: `HatsMenuClientGameTest` (Classic/Dark, scales 2 and 4, 854x480, 400x240; 520 hats: 13 ms to first frame, 6.6 ms scroll frames, 42 cells drawn); screenshots `docs/screenshots/hats-menu/`; review `docs/reviews/hats-menu-cross-review.md` |
| `HAT-07` | Done (Gate 5) | Rendering (Gate 4); `WindowSetColouriser` RGBA/HSB sliders, glint, Save persists to the server (`HatsGuiClientGameTest`) |
| `HAT-08` | Done (Gate 5) | Rendering and part hiding (Gate 4); `WindowSetAccessory` Wear shows the accessory on the server (`HatsGuiClientGameTest`) |
| `HAT-09` | Done (Gate 4) | Render layer on players and all 93 vanilla living entities; screenshots `hats_on_zombie`, `hats_on_player`, `head_info_group_1..5` |
| `HAT-11` | Done (Gate 4) | Server-authoritative wear/customise packets (rate-limited); dedicated-server sync check in `HatsClientGameTest`. Literal two-client LAN test: UNVERIFIED |
| `HAT-12` | Done (Gate 4) | `CommandsClientGameTest` (all subcommands); `setHat`/`getHat` on a production server |
| `HAT-14` | Done (Gate 4) | `docs/HEAD_INFO_AUDIT.md` (93/93 paths checked against 26.3 models); `HeadInfoClientGameTest` screenshots of the flagged mobs |
| `HAT-15` | Done (Gate 5) | H key ("Hats Menu", Inventory category), taps shorter than a tick count; client options in the iChunUtil config editor and `WindowHatOptions` |
| `TAB-01` | Done (Gate 6) | `TabulaEditorClientGameTest`: "T" button on the title screen opens the editor; orthographic viewport with grid, axes, picking, orbit/pan/zoom, move gizmo; screenshots `tabula_editor_*`. Orthographic, not 1.16 perspective (PORTING_NOTES). Redesigned Cobble M3 editor (`TabulaEditorScreen`, `EditorViewport`) is the default, old BNS workspace behind `legacyEditor`: move/rotate/scale gizmos with one undo step per drag, Front/Side/Top/Iso views, focus, axis key, part locks (`TabulaEditorScreenClientGameTest`); screenshots `docs/screenshots/tabula-editor/`; review `docs/reviews/tabula-editor-cross-review.md` |
| `TAB-02` | Done (Gate 6) | New / Open / Save / Save As over `tabula/projects/` with an in-game file browser; dirty prompt; Save As then Open gives an identical project. Editor open/save keeps model.json and texture.png identical on all 26 fixtures (`EditorRoundTripClientGameTest`) |
| `TAB-03` | Done (Gate 6) | Model tree: click selects, viewport selection shows, visibility toggle, reparent with undo; add/delete/duplicate from the toolbar and shortcuts |
| `TAB-04` | Done (Gate 6) | Part and box info panels; typed values commit on Enter/focus loss, one undo step per field edit, SDL3 text input on focus, Backspace/Delete edit text instead of deleting the selection |
| `TAB-05` | Partial (Gate 6) | Texture panel: load/reload/clear a PNG from `tabula/textures/`, UV nets of the boxes drawn over it, saved into the project. Dragging UV rectangles on the sheet is not ported; edit UVs in the info panels |
| `TAB-06` | Done (Gate 6) | `EditHistoryTest`: 200 random edits undone and redone reproduce every state; drags and typing merge into one step |
| `TAB-11` | Done (Gate 6) | "New Hat" opens the Hats template; "Export Hats" writes `config/hats/<name>.tbl` (asks before overwriting) and Hats reloads through the `tabula_port:hats_exported` entrypoint; `TabulaExportClientGameTest`: GUI-built hat worn by a zombie, screenshot `hats_exported_on_zombie`. On a remote server the exported hat exists only on that client until the server has the file |
| `TAB-12` | Done (Gate 6) | Ghost player toggle on the toolbar, translucent player model in the viewport |

---

## 2. Hats Detailed Feature Specifications

### HAT-01: Hat Discovery & Resource Loading
* **Description**: Discovers `.tbl` models from `config/hats/` and extracts default bundled hats from `hats.zip`.
* **Current Implementation**:
  - `me.ichun.mods.hats.common.hats.HatResourceHandler`: Checks for marker file `files.extracted`. If absent, unzips bundled `hats.zip` to disk.
  - `me.ichun.mods.hats.common.thread.ThreadReadHats`: Asynchronous worker thread that scans the directory tree recursively, reading `.tbl` files into memory through `ImportList.TABULA.createProject(file)`.
* **Manual Test Steps**:
  1. Remove `config/hats/files.extracted` (or delete `config/hats/`).
  2. Launch Minecraft client or dedicated server.
  3. Verify that `config/hats/` is populated with unzipped hat folders and `.tbl` files.
  4. Check the game log for `Loaded X hats and Y accessories`.
  5. Place a custom `.tbl` file into `config/hats/` and verify in the GUI that it appears.
* **Suggested Scope**: **MVP**. Essential foundation for all hat functionality.

---

### HAT-02: Hat Metadata & Rarity Engine
* **Description**: Parses configuration metadata from model notes and assigns gameplay rarity and pools.
* **Current Implementation**:
  - `me.ichun.mods.hats.common.hats.HatInfo`: Scans `project.notes` for `hats-rarity:`, `hats-pool:`, `hats-worth:`, `hats-contributor-uuid:`, `hats-contributor-mini-me:`, `hats-description:`.
  - `me.ichun.mods.hats.common.hats.EnumRarity`: Defines `COMMON` (White), `UNCOMMON` (Green), `RARE` (Blue), `EPIC` (Purple), `LEGENDARY` (Gold).
  - `me.ichun.mods.hats.common.hats.HatHandler`: Computes seeded pseudo-random rarity based on world seed + hat name hash if no forced rarity is defined.
* **Manual Test Steps**:
  1. Open the Hats GUI.
  2. Verify hats display formatted colored names matching their rarity tier.
  3. Locate a contributor hat (e.g. `(C) creeperdude12321`); verify it renders with Aqua text and Legendary tier.
  4. Confirm hover tooltips show descriptions parsed from `hats-description:`.
* **Suggested Scope**: **MVP**. Core progression and cosmetic categorization mechanic.

---

### HAT-03: Mob Hat Spawning
* **Description**: Automatically assigns random hats to newly spawned living entities in the world.
* **Current Implementation**:
  - `me.ichun.mods.hats.common.core.EventHandlerServer`: Listens to mob spawn events (`EntityJoinWorldEvent`, `LivingSpawnEvent`).
  - `me.ichun.mods.hats.common.hats.HatHandler`: Checks spawn probability against `ConfigServer.hatChance` (default 10%) and entity blacklist/whitelist. Selects a random hat from eligible pools and attaches it to the entity.
* **Manual Test Steps**:
  1. In Creative mode, use spawn eggs to spawn 50 zombies or cows.
  2. Observe that approximately 10% (or the configured percentage) spawn wearing 3D hats.
  3. Verify that blacklisted entities (or bosses if configured) never receive hats.
  4. Ensure hats do not obstruct mob pathfinding or combat AI.
* **Suggested Scope**: **MVP**. Primary in-game visual feature of the mod.

---

### HAT-04: Mob Hat Drops & Player Unlock Mechanic
* **Description**: Killing a hatted mob unlocks that hat for the player and awards hat tokens/fragments.
* **Current Implementation**:
  - `me.ichun.mods.hats.common.core.EventHandlerServer`: Intercepts `LivingDeathEvent`.
  - Checks if the killed entity possessed a hat and if the damage source was a player. Unlocks the hat in the player's saved data, broadcasts `PacketNewHatPart`, and triggers advancement checks.
* **Manual Test Steps**:
  1. Switch to Survival mode and locate or spawn a zombie wearing a hat.
  2. Slay the zombie.
  3. Verify a toast appears on the top-right: "New Hat Discovered: [Hat Name]".
  4. Open the Hat Manager GUI and verify the hat is now marked as unlocked and selectable.
* **Suggested Scope**: **MVP**. Primary gameplay loop for unlocking cosmetic content.

---

### HAT-05: Player Hat Inventory & Server Persistence
* **Description**: Stores each player's unlocked hats, favorites, count, and active equipment server-side across relogs and restarts.
* **Current Implementation**:
  - `me.ichun.mods.hats.common.world.HatsSavedData`: 1.16 used WorldSavedData and NBT serialization (`CompressedStreamTools`).
  - `me.ichun.mods.hats.common.packet.PacketHatsList`, `PacketHatsListResponse`: Syncs complete unlocked inventory when client joins.
* **Modern Target**: Fabric Data Attachment API (`fabric-data-attachment-api-v1`) with versioned `Codec` attached to the player entity and saved into player `.dat`.
* **Manual Test Steps**:
  1. Join a server or singleplayer world. Unlock 3 different hats.
  2. Mark one hat as favorite, and equip another.
  3. Disconnect from the world and rejoin. Verify the hat remains equipped and favorites remain marked.
  4. Shut down the server, restart it, and rejoin. Verify data persisted to disk.
* **Suggested Scope**: **MVP**. Critical data integrity requirement.

---

### HAT-06: Hat Selection & Management GUI
* **Description**: In-game visual workspace to browse unlocked hats, view 3D previews, search, filter, and equip.
* **Current Implementation**:
  - `me.ichun.mods.hats.client.gui.WorkspaceHats`: Fullscreen GUI screen based on iChunUtil BNS framework.
  - `WindowHatManagement`, `WindowAllHats`, `WindowHatsList`: Window layout with player avatar viewport, hat list, and control toolbar.
  - `ElementHatRender`: Viewport element rendering interactive 3D model with orbital drag.
  - Sorters & Filters: Alphabetical, Rarity, Count, Discovered, Favorite, Contributor, Accessories.
* **Manual Test Steps**:
  1. Press default key 'H' to open GUI.
  2. Drag avatar preview with mouse; verify player model rotates smoothly.
  3. Type into search bar; verify list filters instantaneously.
  4. Click "Rarity" sort button; verify hats group by rarity order.
  5. Click an unlocked hat and click "Equip". Close GUI and verify player is wearing the hat in third-person view (F5).
  6. Test GUI at scales 1, 2, 3, 4, and in a resized small window.
* **Suggested Scope**: **MVP**. Core user interface for the mod.

---

### HAT-07: Hat Color & HSB Customization
* **Description**: Allows recoloring hats using Hue, Saturation, and Brightness adjustments.
* **Current Implementation**:
  - `me.ichun.mods.hats.client.gui.window.WindowSetColouriser`: Modal window with HSB sliders and RGB color picker.
  - `me.ichun.mods.hats.client.render.NativeImageTexture`: Reads texture bytes from `Project`, calculates pixel-by-pixel HSB shifts, and registers a dynamic texture in `TextureManager`.
  - `PacketHatCustomisation`: Sends colorizer float array `[R, G, B, A]` and HSB array `[H, S, B]` to server.
* **Manual Test Steps**:
  1. Open Hat Manager GUI, select an unlocked hat, and click "Colorize".
  2. Adjust Hue slider from 0° to 360°. Observe live 3D preview texture hue changing smoothly.
  3. Adjust Saturation down to 0 (grayscale) and Brightness to 50%.
  4. Click "Apply" and equip. Verify the custom-colored texture renders on the player in-game.
  5. Run repeated F3+T reloads to ensure no OpenGL texture memory leak occurs.
* **Suggested Scope**: **MVP**. Highly valued personalization feature.

---

### HAT-08: Hat Accessories & Layering
* **Description**: Supports multi-part accessory attachments, layer ordering, and part hiding rules.
* **Current Implementation**:
  - `me.ichun.mods.hats.client.gui.window.WindowSetAccessory`: Accessory picker modal.
  - `HatInfo.accessories`: Tree of accessory hats linked via `hats-accessory:` and `hats-accessory-parent:`.
  - `HatInfo.hideParent`: List of parent box names to suppress when accessory is active.
* **Manual Test Steps**:
  1. Select "Abraham Lincoln Hat" in GUI. Click "Accessories" button.
  2. Enable "Beard". Verify both stovepipe hat and beard appear on player preview.
  3. Select "The Lever". Equip "No Lever Here". Verify the base lever part disappears while the baseplate remains.
  4. Select a hat with multi-level accessories (e.g. `Portal Hat` -> `Looping Portals` -> `Companion Cube`). Verify nested accessories equip in correct hierarchy.
* **Suggested Scope**: **MVP**. Demonstrates the full power of Tabula's hat format.

---

### HAT-09: In-World Living Entity Hat Rendering Layer
* **Description**: Renders 3D hats on players and mobs in the game world with proper lighting, translucency, and head anchoring.
* **Current Implementation**:
  - `me.ichun.mods.hats.client.layer.LayerHat`: Subclass of `LayerRenderer`. Intercepts render calls, applies head bone matrix transformations, applies baby mob scale (0.5x), and renders `ModelHat`.
* **Modern Target**: Decoupled 26.3 rendering architecture. Hat data extracted into `LivingEntityRenderState` during extraction phase; submitted via `FeatureRenderer` during draw phase without live entity access.
* **Manual Test Steps**:
  1. Equip hat and switch to F5 view. Walk, sprint, sneak, swim, sleep in a bed, and ride a horse.
  2. Verify hat remains anchored to the head bone at all times without jitter or detaching.
  3. Equip various helmets (leather, netherite); verify hat renders with or without helmet according to config.
  4. Spawn 100 hatted mobs; verify frame rate remains stable with no draw call spikes.
* **Suggested Scope**: **MVP**. Core visual render pipeline.

---

### HAT-10: Hat Launcher Item & Projectile
* **Description**: Fun weapon that fires hats as projectiles, forcibly equipping them onto targets on impact.
* **Current Implementation**:
  - `me.ichun.mods.hats.common.item.ItemHatLauncher`: Weapon item with custom 3D model `ModelHatLauncher`.
  - `me.ichun.mods.hats.common.entity.EntityHat`: Custom projectile entity.
  - `ItemRenderHatLauncher`, `RenderHatEntity`: Custom item and entity renderers.
* **Manual Test Steps**:
  1. Obtain Hat Launcher via `/give @p hats:hat_launcher`.
  2. Sneak + right-click to open ammo selection GUI; select a hat.
  3. Fire projectile at an unhatted villager or mob.
  4. Verify projectile travels with 3D model and particle trail, hits mob, and equips the hat onto the mob.
* **Suggested Scope**: **Later**. Non-essential novelty item; defer to keep MVP focused.

---

### HAT-11: Server-Authoritative Network Synchronization
* **Description**: Ensures all hat inventory operations, unlocks, and equipment changes are validated and synced by the server.
* **Current Implementation**:
  - 15 packet classes under `me.ichun.mods.hats.common.packet.*`.
  - Client sends requests (`PacketUpdateHats`, `PacketHatCustomisation`); server validates ownership before updating player state and broadcasting to tracking clients (`PacketEntityHatDetails`).
* **Modern Target**: Fabric Networking API with `CustomPacketPayload` and `StreamCodec` per packet.
* **Manual Test Steps**:
  1. Start a dedicated server and connect two independent client accounts (Player A and Player B).
  2. Player A equips a hat. Verify Player B immediately sees Player A wearing the hat with correct colors.
  3. Simulate/test a hacked client attempting to equip a locked hat ID; verify server rejects packet and logs warning.
  4. Player A moves out of Player B's render distance and returns; verify hat re-syncs accurately.
* **Suggested Scope**: **MVP**. Essential for multiplayer security and consistency.

---

### HAT-12: Command Suite (`/hats`)
* **Description**: Administrative commands for unlocking hats, giving hats, rehatifying mobs, and debugging.
* **Current Implementation**:
  - `me.ichun.mods.hats.common.command.CommandHats`: Brigadier command hierarchy.
  - `HatInfosArgument`: Custom argument type with tab-completion for registered hat names.
  - Subcommands: `give <targets> <hat>`, `unlock <targets> <hat>`, `rehatify <targets>`, `headinfo`.
* **Manual Test Steps**:
  1. Type `/hats unlock @p ` and press Tab. Verify all registered hat names auto-complete.
  2. Execute `/hats unlock @p Crown`. Verify Crown is unlocked in player inventory.
  3. Execute `/hats rehatify @e[type=zombie]`. Verify all loaded zombies have their hats randomized.
* **Suggested Scope**: **MVP**. Essential for testing, debugging, and server administration.

---

### HAT-13: Advancements & Unlock Toasts
* **Description**: Custom toast notifications and advancement progression for discovering hats.
* **Current Implementation**:
  - `Advancements.java`, `NewHatPartToast.java`: Custom advancement triggers (`ValueAtOrAboveTrigger`, `CodeDefinedTrigger`) and Minecraft Toast implementation.
* **Manual Test Steps**:
  1. Unlock your 1st hat in survival. Verify "First Hat" advancement completes.
  2. Collect 10 hats. Verify "Hat Collector" advancement triggers.
  3. Verify toast slides in smoothly from top-right corner of screen without overlapping chat.
* **Suggested Scope**: **Later**. Polishing feature; can be added after core mechanics are solid.

---

### HAT-14: HeadInfo Entity Anchoring System
* **Description**: Extensible alignment database defining head rotation pivots, translation offsets, and scale factors for vanilla and modded entities.
* **Current Implementation**:
  - `me.ichun.mods.ichunutil.common.head.HeadHandler`, `HeadInfo`: Maps entity types to specific alignment rules. Provides special handling for non-humanoid shapes (horses, bats, bees, ghasts, endermen, llamas, withers, spiders).
  - External Head Info JSON loader for mod compatibility.
* **Manual Test Steps**:
  1. Spawn a hatted Bat; verify hat sits between ears and rotates with bat hanging upside down.
  2. Spawn a hatted Horse; verify hat sits on horse head and follows neck animations.
  3. Spawn a hatted Ghast; verify hat scales appropriately to massive head size.
  4. Spawn a baby Zombie; verify hat scales to 0.5x and attaches to baby head bone.
* **Suggested Scope**: **MVP**. Critical to prevent hats from clipping or floating erratically.

---

### HAT-15: Hat Options & Keybindings
* **Description**: In-game configuration screen and keybind settings to personalize client display.
* **Current Implementation**:
  - `WindowHatOptions`, `ConfigClient`: Options to toggle hat rendering on self, players, mobs, first-person view, and toast notifications.
  - Keybinding registration for opening Hat Manager GUI (default 'H').
* **Modern Target**: Fabric `KeyBindingHelper` and integration with ModMenu/cloth-config or iChunUtil config GUI.
* **Manual Test Steps**:
  1. Open Hat Options. Toggle "Render Hats on Mobs" off. Verify all mob hats vanish from world.
  2. Toggle back on; verify mob hats reappear.
  3. Go to Minecraft Controls -> Key Binds. Rebind "Open Hats Menu" from 'H' to 'U'.
  4. Press 'U'; verify Hat GUI opens.
* **Suggested Scope**: **MVP**. Standard quality-of-life configuration.

---

## 3. Tabula Detailed Feature Specifications

### TAB-01: Model Editor Workspace & 3D Viewport
* **Description**: Fullscreen 3D modeling environment with interactive orbital camera, grid floor, origin axes, and docking windows.
* **Current Implementation**:
  - `me.ichun.mods.tabula.client.gui.WorkspaceTabula`: Master screen.
  - `me.ichun.mods.tabula.client.tabula.Mainframe`: Manages viewport rendering, projection matrices, camera orbit/pan/zoom math, grid rendering, and ray picking.
* **Manual Test Steps**:
  1. Launch Tabula editor.
  2. Click and drag left mouse button in 3D viewport: verify camera orbits smoothly around target.
  3. Drag right mouse button: verify camera pans horizontally and vertically.
  4. Scroll mouse wheel: verify camera zooms in and out.
  5. Confirm ground grid and X/Y/Z coordinate axes render accurately at origin.
* **Suggested Scope**: **MVP**. Core modeling canvas.

---

### TAB-02: Project File I/O (`.tbl` save/load)
* **Description**: Save, Save As, and Open operations for `.tbl` files through an in-engine file browser.
* **Current Implementation**:
  - `WindowNewProject`, `WindowOpenProject`, `WindowSaveAs`, `WindowSaveOverwrite`.
  - `ImporterTabula.java`: Reads ZIP archive, parses `model.json`, extracts `texture.png`.
  - `Project.save()`: Writes ZIP stream with formatted `model.json` and PNG image.
* **Manual Test Steps**:
  1. Click "New Project". Enter Name "Test_Hat", Author "Modeler", Texture 64x32.
  2. Add a part, modify position and dimensions.
  3. Click "Save As", name file `my_test_hat.tbl`. Confirm file writes to disk.
  4. Close Tabula. Reopen Tabula, click "Open Project", select `my_test_hat.tbl`.
  5. Verify model geometry and properties load with 100% fidelity.
* **Suggested Scope**: **MVP**. Core persistence requirement.

---

### TAB-03: Model Hierarchy & Part Tree Management
* **Description**: Tree view displaying parts and nested children, allowing adding, duplicating, deleting, and reparenting parts.
* **Current Implementation**:
  - `me.ichun.mods.tabula.client.gui.window.WindowModelTree`: Collapsible tree view widget.
  - Buttons: Add Part, Add Child Part, Duplicate, Delete, Move Up/Down, Reparent.
  - Visibility eye toggle per part.
* **Manual Test Steps**:
  1. Click "Add Part". Verify `shape1` appears in tree.
  2. Rename `shape1` to `Base`. Click "Add Child". Name it `Antenna`.
  3. Click "Duplicate" on `Antenna`. Verify `Antenna1` appears with identical transforms.
  4. Drag or move `Antenna` out of `Base` to root level. Verify hierarchy updates.
  5. Click eye icon next to `Base`. Verify `Base` and its children become hidden in 3D viewport.
* **Suggested Scope**: **MVP**. Fundamental modeling hierarchy tool.

---

### TAB-04: Part & Box Geometric Transformations
* **Description**: Precise numerical property inspector for editing position, rotation, dimensions, offsets, scale expansion, and texture mirror.
* **Current Implementation**:
  - `WindowPartInfo`: Edits Part Pivot (rotPX/Y/Z), Rotation Angles (rotAX/Y/Z), Texture Offsets (texOffX/Y), Mirror boolean.
  - `WindowBoxInfo`: Edits Box Dimensions (dimX/Y/Z), Box Position Offset (posX/Y/Z), Expansion / Dilation (expandX/Y/Z).
* **SDL3 Critical Rule**: All text input fields must call `onTextInputFocusChange` so SDL3 keyboard input is dispatched correctly.
* **Manual Test Steps**:
  1. Select a box. Click into `Dim X` text field; verify keyboard focus is acquired.
  2. Type `16` and press Enter. Verify box width expands to 16 voxels in viewport.
  3. Change `Rot Y` to `45.0`. Verify part rotates 45 degrees around pivot.
  4. Toggle `Mirror` checkbox. Verify texture coordinates mirror across geometry.
  5. Check `Expand X/Y/Z` with value `0.5`; verify geometry inflates smoothly.
* **Suggested Scope**: **MVP**. Core geometric editing capability.

---

### TAB-05: Texture Mapping & UV Management
* **Description**: Visual 2D texture sheet inspector showing UV bounding boxes of selected parts, with texture import and reload capabilities.
* **Current Implementation**:
  - `WindowTexture`: 2D viewport showing active PNG texture sheet. Draws highlighted UV layout rectangles for selected parts.
  - `WindowNewTexture`: File picker to import replacement texture PNG.
  - Reload texture button to re-read PNG from disk.
* **Manual Test Steps**:
  1. Open `WindowTexture`. Verify 64x32 texture sheet renders clearly.
  2. Select a part in the model tree. Observe highlighted UV rectangle on the texture sheet.
  3. Drag UV offset handles in the texture window; observe texture repositioning on the 3D model.
  4. Edit texture PNG in external image editor (e.g. Paint/GIMP) and click "Reload Texture". Verify texture updates immediately in Tabula.
* **Suggested Scope**: **MVP**. Essential for texturing models.

---

### TAB-06: Undo / Redo History Stack
* **Description**: Multi-level history stack allowing users to revert and re-apply modeling operations.
* **Current Implementation**:
  - `Mainframe.undo()`, `Mainframe.redo()`: Manages serialized project state snapshots on an undo/redo stack.
  - Hotkeys: Ctrl+Z (Undo), Ctrl+Y (Redo).
* **Manual Test Steps**:
  1. Perform 10 consecutive distinct edits (move, rotate, resize, add cube, delete cube).
  2. Press Ctrl+Z 10 times. Verify model reverts step-by-step back to initial state.
  3. Press Ctrl+Y 10 times. Verify all 10 edits are restored identically.
  4. Confirm no memory leak or corrupted references after 50 undo/redo cycles.
* **Suggested Scope**: **MVP**. Essential for user modeling productivity and error recovery.

---

### TAB-07: Vanilla Minecraft Model Importer
* **Description**: Imports vanilla mob and block models into Tabula as editable parts.
* **Current Implementation**:
  - `WindowImportMCProject`, `ModelHelper`: Reflectively introspects vanilla `EntityRenderer` model definitions and extracts box dimensions, rotations, and textures.
* **Manual Test Steps**:
  1. Click "Import Vanilla Model". Select "Creeper".
  2. Confirm head, body, and four legs load into the Tabula parts tree.
  3. Verify creeper skin texture is automatically mapped onto parts.
* **Suggested Scope**: **Later**. Useful feature, but not required to model hats or edit `.tbl` files.

---

### TAB-08: Legacy Project Importer (Techne & Tabula v1–v4)
* **Description**: Converts legacy Techne (`.xml`) and older Tabula project files into modern v5 format.
* **Current Implementation**:
  - `ImportTabulaLegacy.java`, `TechneConverter.java`, `ProjectInfo.java`.
* **Manual Test Steps**:
  1. Click "Import Legacy Model". Select a Techne 2 `.xml` model.
  2. Confirm importer runs without error and translates legacy cubes into modern Parts/Boxes.
* **Suggested Scope**: **Later**. Modern `.tbl` (v5) covers 100% of current hat pack assets.

---

### TAB-09: Java & Block JSON Exporter
* **Description**: Exports models directly as Java source code (`EntityModel` subclass) or Block JSON model definitions.
* **Current Implementation**:
  - `ExportJava.java`, `ExportBlockJson.java`, `WindowExportJava`, `WindowExportBlockJson`.
* **Manual Test Steps**:
  1. Build a model in Tabula. Click "Export" -> "Java Model".
  2. Specify class name and output directory.
  3. Inspect generated `.java` file; verify valid Java syntax and model part definitions.
* **Suggested Scope**: **Later**. Hats only requires `.tbl` format, not compiled Java code.

---

### TAB-10: Head / Hand Info Exporter
* **Description**: Interactive tool to define and export Head Info and Hand Info positioning offsets with 3D googly eyes preview.
* **Current Implementation**:
  - `ExportHeadInfo.java`, `WindowExportHeadInfo.java`, `ModelGooglyEye.java`, `PreviewRenderHandler.java`.
* **Manual Test Steps**:
  1. Load entity model in Tabula. Open "Export Head Info".
  2. Position googly eyes on entity head; observe 3D preview.
  3. Click "Export". Verify JSON output contains correct translation and rotation matrices.
* **Suggested Scope**: **Later**. Specialized authoring tool; head info can be created by hand in JSON.

---

### TAB-11: Hats Direct Integration Plugin
* **Description**: Direct bridge between Tabula and Hats, adding toolbar shortcuts to open installed hats and export directly into the Hats directory.
* **Current Implementation**:
  - `me.ichun.mods.hats.client.module.tabula.HatsTabulaPlugin`: Extends `TabulaPlugin`.
  - Injects "Open Hat" button on Tabula toolbar, opening a file picker rooted in `config/hats/`.
  - Saves models directly with hat pack metadata.
* **Manual Test Steps**:
  1. Launch Tabula with Hats mod loaded.
  2. Observe Hats icon button on Tabula top toolbar.
  3. Click Hats icon; select an installed hat (e.g. `Crown.tbl`).
  4. Modify the model and click "Export to Hats".
  5. Return to Minecraft, open Hats GUI, and confirm the hat reflects changes.
* **Suggested Scope**: **MVP**. Core interoperability requirement connecting Hats and Tabula.

---

### TAB-12: Reference / Ghost Model Overlay
* **Description**: Renders a semi-transparent reference avatar (player, mob) in the viewport to aid proportion and fit when designing hats.
* **Current Implementation**:
  - `WindowGhostProject.java`: Loads a secondary project (e.g. `PlayerGhost.tbl`) into a background render pass with semi-transparent blending.
* **Manual Test Steps**:
  1. In Tabula, click "Load Ghost Model". Select `PlayerGhost.tbl`.
  2. Verify a translucent Minecraft player figure appears centered at the coordinate origin.
  3. Model a hat resting on the ghost player's head.
  4. Toggle ghost model visibility on and off.
* **Suggested Scope**: **MVP**. Low complexity to implement, extremely high utility for hat creators.

---

### TAB-13: Tabula Rasa In-World Display Block
* **Description**: Decorative pedestal block that renders a chosen `.tbl` model inside the Minecraft game world.
* **Current Implementation**:
  - `BlockTabulaRasa`, `TileEntityTabulaRasa`, `TileRendererTabulaRasa`.
  - Tile entity stores model file name and rotation; tile renderer uses `ModelTabula` to render in world.
* **Manual Test Steps**:
  1. Place Tabula Rasa block in world.
  2. Right-click block with a `.tbl` file.
  3. Verify the 3D model appears floating/standing on the pedestal.
* **Suggested Scope**: **Later**. Block entity rendering overhaul is non-essential for hat modeling.

---

### TAB-14: Multiplayer Collaborative Modeling Sessions
* **Description**: Real-time collaborative multi-user editing session over dedicated server network packets.
* **Current Implementation**:
  - `PacketEditorStatus`, `PacketRequestSession`, `PacketListenerChange`, `PacketKillSession`, `PacketProjectFragment`, `PacketRequestProject`, `PacketChat`.
  - In-engine chat window `WindowChat`.
* **Manual Test Steps**:
  1. Host a session on client 1. Client 2 sends join request.
  2. Client 1 approves. Client 2 receives full project via packet fragments.
  3. Edits made on client 1 sync to client 2 in real time.
* **Suggested Scope**: **Later**. Complex distributed state sync; high risk and out of scope for single-user porting.
