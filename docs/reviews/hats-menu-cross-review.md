# Hats Menu Cross-Review (Cobble M3)

- **Reviewer**: HYDROGEN
- **Author**: OPUS (base `origin/opus/q5-cobble-m3` at `0e5f2ee`)
- **Fix Branch**: `S3nc0/hats-review`
- **Scope**: `hats` module — `HatsScreen`, `HatsMenuModel`, `en_us.json`, `HatsMenuClientGameTest`, `TabulaExportClientGameTest`, and `docs/screenshots/hats-menu/*.png`
- **Ground Truth Checked**: `docs/ADR-011-cobble-m3.md`, `docs/ADR-010-ui.md`, `docs/API_NOTES.md`, `ichunutil` UI kit (`UiTokens`, `UiTheme`, `UiDraw`, `Card`, `Progress`, `VirtualGrid`, `ColorPicker`, `ModelPreview`), legacy `WorkspaceHats` / `ElementHatRender`, and all 6 baseline screenshots + 7 post-fix screenshots across Classic and Dark themes (`1920x1080` at scale 2 & 4, `854x480` at scale 2, and narrow `800x480` at scale 2 = `400x240`).
- **Verification**:
  - `./gradlew build` (`-Werror`): **PASSED** (0 warnings).
  - `scripts/client-gametest.sh hats`: **PASSED** (`HatsMenuClientGameTest`, `HatsGuiClientGameTest`, `TabulaExportClientGameTest`, `HardeningClientGameTest`, `ExtraHatsClientGameTest`).
  - `>= 500` hats benchmark (`520` hats): `setScreen` -> first rendered frame **`18.25 ms`**, average scroll frame time over 60 frames **`6.76 ms`**, max cells drawn per frame **`42`** (`<= 7 * (6 + 2) = 56` virtualisation cap), scrolled to end (`5404.0 / 5404`).

---

## Summary of Findings

| ID | Severity | Status | Location | Summary |
|---|---|---|---|---|
| **H-1** | `blocker` | Fixed | `TabulaExportClientGameTest.java:56,109-128` | Clicking `"T"` in Hats opens `TabulaEditorScreen` instead of `WorkspaceTabula` since `legacyEditor` now defaults to `false`, breaking `TabulaExportClientGameTest`. |
| **H-2** | `major` | Fixed | `HatsScreen.java:1256,1263,1315`, `hats_menu_*_854x480.png`, `classic_scale4.png` | Tall hats (e.g. `Top Hat`) clipped at top of `ModelPreview` (`1.25F` divisor) and `Toaster Hat` crowded the rarity chip in grid cells (`1.38F`, `previewTop = cy + 15`). |
| **H-3** | `major` | Fixed | `HatsScreen.java:659,1115-1121`, all 6 baseline screenshots | Footer `Progress` bar `4px` gap made right-aligned counts (`0/92`, `0/71`) visually read as belonging to the next tier label. |
| **H-4** | `major` | Fixed | `HatsScreen.java:351-394`, `hats_menu_*_854x480.png` | At `854x480` (`c.width() = 127`), `Sort: Name` truncated to `"Sort: N..."` and `SearchBox` squeezed to `59px`. |
| **H-5** | `major` | Fixed | `HatsScreen.java:681-812` | `rebuildAccessoryWidgets()` broke keyboard `Tab` order (appending toggles/`<`/`>` after `Wear` and `Options...`), lost focus on page turn, lacked accessible `<`/`>` narration, and overlapped pager onto row 0 when `availH < 42px`. |
| **H-6** | `major` | Fixed | `HatsScreen.java:333-348,402-490` | Narrow single-column layout (`800x480` scale 2 = `400x240`, `width < 420`) gave `Details -> Style` `86px` (`ColorPicker.HEIGHT = 88px`) and `Filters` tight vertical fit. |
| **H-7** | `major` | Fixed | `HatsScreen.java:1253-1281` | `HatsClient.configClient.disableHatNameRenderInHatSelector` was ignored in `renderHatCell`. |
| **H-8** | `major` | Fixed | `HatsScreen.java:838-862` | Clicking `Take Off` cleared `model.selected` but `VirtualGrid.setItems()` preserved the old highlight index. |
| **H-9** | `minor` | Fixed | `HatsMenuModel.java:153-173` | `getHatPartSource()` scanned `changedHats` linearly for every hat (`O(H * C)`). |
| **H-10** | `minor` | Fixed | `HatsScreen.java:510,1182-1186` | `initDetailsFull` capped `infoH` at `44px` even on tall viewports and never rendered `HatInfo` author metadata (`hats.gui.tooltip.author`). |
| **H-11** | `minor` | Fixed | `hats/src/main/resources/assets/hats_port/lang/en_us.json:134` | `"hats.gui.filter.favouritesOnly"` used UK spelling `"Favourites"` alongside US strings (`Favorite`, `Unfavorite`, `Colorize`, `Accessorize`, `By Favorite`). |
| **H-12** | `minor` | Fixed | `HatsMenuClientGameTest.java:302,312,331` | Stray mouse cursor hover produced tooltips covering grid cells in `classic_scale2`, `dark_scale2`, and `classic_scale4` screenshots. |
| **H-13** | `minor` | Noted (Kit/ADR-011) | `Progress.java`, `Card.java`, `ColorPicker.java`, `dark.json` / `classic.json` | Kit contrast/a11y observations documented for future `ichunutil` polish without diverging from ADR-011. |

---

## Detailed Findings

### [H-1] `TabulaExportClientGameTest` broke when `TabulaEditorScreen` became default
- **Severity**: `blocker`
- **Rule / Behaviour Broken**: `:hats` full client gametest gate (`scripts/client-gametest.sh hats`) failed at `TabulaExportClientGameTest.buildAndExportInEditor:122` (`AssertionError: Tabula->Hats check failed: opened Tabula workspace from Hats run`) on `0e5f2ee` because clicking `"T"` opened the new `TabulaEditorScreen` (`legacyEditor = false` default) while `TabulaExportClientGameTest` specifically exercises `WorkspaceTabula`.
- **Fix**: Toggle `ichunport.tabula.client.TabulaClient.configClient.legacyEditor = true` via reflection in `TabulaExportClientGameTest` inside a `try/finally` block (matching `TabulaEditorClientGameTest` without adding a compile dependency from `:hats` onto `:tabula`).

### [H-2] Tall hats clip in `ModelPreview` and crowd grid cell UI
- **Severity**: `major`
- **Location & Visual Evidence**: `HatsScreen.java` (`renderHatCell`, `renderPlayerPreview`), `docs/screenshots/hats-menu/hats_menu_{classic,dark}_854x480.png`, `hats_menu_classic_scale4.png`.
- **Details**: `HatPreview.extract` translates the entity downward by `boundingBoxHeight / 2 + 0.22F` (~`1.12m` below center on a `1.8m` player), so a bare head ends around `-0.68m` and a tall hat like `Top Hat` reaches `-1.18m`. With `renderPlayerPreview` using `player.getBbHeight() * 1.25F` (half-height `1.125m`), `Top Hat`'s crown clipped at the top edge of `ModelPreview` at `854x480` and grazed the border at `scale4`. Similarly `renderHatCell` used `1.38F` with `previewTop = cy + 15`, letting `Toaster Hat` crowd the `[Uncommon]` chip at `854x480`.
- **Fix**: Increased the preview scale divisors (`1.25F` -> `1.55F` in `renderPlayerPreview`, `1.38F` -> `1.50F` in `renderHatCell`) and set `previewTop = cy + 16`. Verified in updated screenshots that both `Top Hat` and `Toaster Hat` now have clean top clearance across scale 2, scale 4, `854x480`, and `400x240`.

### [H-3] Footer `Progress` XP bar counts visually group with the next tier
- **Severity**: `major`
- **Location & Visual Evidence**: `HatsScreen.java` (`initFooter`, `extractRenderState`), all 6 baseline screenshots.
- **Details**: At `slotGap = UiTokens.XS (4px)`, the gap between one tier's right-aligned count (`"0/92"`) and the next tier's label (`"Uncommon"`) was much narrower than the gap between `"Common"` and `"0/92"` inside the same bar, creating a Law of Proximity misgrouping (`Common ... 0/92 Uncommon`).
- **Fix**: Widened `slotGap` to `UiTokens.SM + 1` (`9px`) and drew `1px` vertical `t.outlineVariant()` dividers centred between adjacent `tierProgressBars` inside `progressPanelRect`.

### [H-4] `Sort: Name` truncates to `"Sort: N..."` and `SearchBox` squeezes at `854x480`
- **Severity**: `major`
- **Location & Visual Evidence**: `HatsScreen.java` (`initHatsPanel`), `hats_menu_{classic,dark}_854x480.png`.
- **Details**: At `854x480` scale 2 (`427x240`), the centre panel content width is `127px`. Placing `SearchBox` and `Sort` side-by-side forced `SearchBox` to `59px` and `sortDropdown` to `64px` (truncating `"Sort: Name"` to `"Sort: N..."`).
- **Fix**: When `c.width() < 164`, stack `SearchBox` (`c.width()`) above `sortDropdown` (`c.width()`) and use `hatCellH = 64` so two full grid rows (`132px <= 136px`) still fit cleanly without cutting off row 2. When `!stackTop`, clamp `sortW` minimum to `76px` so `"Sort: Name"` never truncates.

### [H-5] `rebuildAccessoryWidgets()` breaks Tab order, loses focus on page turn, lacks narration, and can overlap pager
- **Severity**: `major`
- **Location**: `HatsScreen.java` (`rebuildAccessoryWidgets`, `initDetailsPanel`, `initFooter`).
- **Details**:
  1. Selecting any hat after `init()` called `addRenderableWidget(...)` for accessory toggles and `<`/`>`, appending them after `wearButton`..`optionsButton` in `Screen.children()` and scrambling keyboard `Tab` traversal.
  2. Turning an accessory page removed and replaced the `<`/`>` buttons, dropping keyboard focus and leaving `Component.literal("<")` / `">"` as button narration instead of `"Previous accessories page"` / `"Next accessories page"`.
  3. `rowsAvail = Math.max(1, (availH - pagerH + 2) / rowStep)` overlapped the `20px` pager on top of row 0 whenever `availH` fell in `17..41px`.
- **Fix**: Tracked `trailingWidgets` (`wearButton`, `takeOffButton`, `randomOwnedButton`, `favouriteButton`, `optionsButton`, `tierProgressBars`) and re-appended them after `accessoryWidgets` to preserve top-to-bottom `Tab` order; preserved focus across accessory rebuilds; overrode `createNarrationMessage()` on `<`/`>` to read the full translatable labels; and guarded row 0 (`headerH + CONTROL_HEIGHT`) and pager (`availH >= CONTROL_HEIGHT * 2 + 2`) heights to prevent overlap. Covered in `HatsMenuClientGameTest` step 8b.

### [H-6] Narrow single-column (`width < 420`) `Details -> Style` overflow
- **Severity**: `major`
- **Location**: `HatsScreen.java` (`initDetailsPanel`, `initFiltersPanel`).
- **Details**: At `800x480` scale 2 (`400x240`), `compactSections` uses top `Tabs` and a single full-width panel (`c.width() = 376px`), yet `initDetailsPanel` still split footer buttons into 2 rows (`43px`), leaving `bodyH = 86px` — 2px shorter than `ColorPicker.HEIGHT (88px)` on the `Style` tab.
- **Fix**: Put footer action buttons (`Wear`, `Take Off`, `Random Owned Hat`, `★`) on one row whenever `c.width() >= 250` (freeing `23px` vertically so `ColorPicker`, `Preview`, and `Info` with pager all fit cleanly), and placed `Favorites` / `Accessories` toggles side-by-side in `initFiltersPanel` when `twoColTiers && c.width() >= 180 && c.height() < 164`. Verified across all section and detail sub-tabs in `HatsMenuClientGameTest` (`*_400x240_section*`).

### [H-7] `HatsClient.configClient.disableHatNameRenderInHatSelector` was ignored
- **Severity**: `major`
- **Location**: `HatsScreen.java` (`renderHatCell`) vs `ElementHatRender.java:276`.
- **Fix**: Checked `HatsClient.configClient.disableHatNameRenderInHatSelector` before drawing the cell name label, expanding `previewBottom` to `cy + ch - 3` when names are hidden. Covered in `HatsMenuClientGameTest` step 8d.

### [H-8] Stale `VirtualGrid` selection after `Take Off`
- **Severity**: `major`
- **Location**: `HatsScreen.java` (`refreshGrid`), `VirtualGrid.java:108-115`.
- **Details**: `model.takeOff()` resets `model.selected` to `HatPart.EMPTY`, but `hatGrid.setItems(filtered)` keeps the previously selected index because the same `HatPart` instance remains in `filtered`.
- **Fix**: When `!sel.isAHat() && hatGrid.selectedIndex() >= 0`, reset `VirtualGrid`'s selection via `setItems(List.of())` then `setItems(filtered)` while preserving scroll offset. Covered in `HatsMenuClientGameTest` step 8c.

### [H-9] `O(H * C)` linear scan in `HatsMenuModel.getHatPartSource()`
- **Severity**: `minor`
- **Location**: `HatsMenuModel.java:153-173`.
- **Fix**: Indexed `changedHats` into a `HashMap<String, HatPart>` before iterating hats.

### [H-10] Full `Details` description clipping & missing author metadata
- **Severity**: `minor`
- **Location**: `HatsScreen.java` (`initDetailsFull`, `extractDetailInfo`).
- **Fix**: Gave `initDetailsFull` `infoH = 58` when `h >= 340` (fitting 2 description lines + author without shrinking accessories noticeably) and rendered `hats.gui.tooltip.author` in `t.textMuted()` when space permits.

### [H-11] Locale spelling inconsistency (`Favourites` vs `Favorites`)
- **Severity**: `minor`
- **Location**: `hats/src/main/resources/assets/hats_port/lang/en_us.json:134`.
- **Fix**: Changed `"hats.gui.filter.favouritesOnly"` from `"Favourites"` to `"Favorites"` to match `"Favorite"`, `"Unfavorite"`, `"Colorize"`, `"Accessorize"`, and `"By Favorite"`.

### [H-12] Stray hover tooltips in baseline screenshots
- **Severity**: `minor`
- **Location**: `HatsMenuClientGameTest.java:295,304`.
- **Fix**: Moved cursor to `(1, 1)` + `context.waitTick()` immediately before every `takeScreenshot` call so tooltips do not cover adjacent cells.

### [H-13] Kit / Theme observations (kept ADR-011 intact; noted for future `ichunutil` polish)
- **Severity**: `minor` (out-of-scope for `:hats`; tracked for completeness)
- **Notes**:
  1. In `classic.json`, `Progress` rarity fills (`#404040`..`#8A4000`) against `Cobble.XP_TRACK` (`#1E2A14`) have low graphic contrast (~1.43:1–1.94:1), relying on the 1px black border. Preserved `tokens().rarityColor(tier)` per `ADR-011`.
  2. In `classic.json`, hovered/selected `Card` white label (`#FFFFFF`) over lightened `slotHighlight` (`#C5C5C5` effective) relies on drop shadow (~1.77:1 contrast), and unowned `FMT_GRAY` (`#AAAAAA`) over dimmed slot (`#6B6B6B`) is ~2.28:1. Preserved Cobble M3 slot styling per `ADR-011`.
  3. `ColorPicker`'s hex `TextField` exposes narration title `"Hex"` without a visible text label beside `#RRGGBB`.
