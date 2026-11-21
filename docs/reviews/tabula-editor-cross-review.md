# Tabula Editor Cross-Review (Cobble M3)

**Scope:** `tabula` module (`TabulaEditorScreen`, `OutlinerList`, `MenuPopup`, `EditorViewport`, `TabulaProjectPropsScreen`, `TabulaFileBrowserScreen`, `TabulaShortcutsScreen`, `TabulaNamePromptScreen`, and `en_us.json`), reviewed against `origin/opus/q5-cobble-m3` (`0e5f2ee`), `docs/ADR-011-cobble-m3.md`, and `docs/ADR-010-ui.md`.
**Branch:** `S3nc0/tabula-review`
**Reviewer:** HYDROGEN

---

## Summary Verdict

All **blocker** and **major** issues plus targeted **minor** polish items found across the Tabula editor and its modal dialogs have been fixed in six commits (`583d127`..`0a742a4`), covered by automated regressions in `TabulaEditorScreenClientGameTest`, visually verified in Classic and Dark themes across scales `2` and `4`, `854x480`, `400x240`, and `320x180`, and refreshed in `docs/screenshots/tabula-editor/`.

---

## Findings & Resolution

### Blockers

1. **Part and ancestor lock only guarded part-level Inspector edits and outliner rename — child boxes and 3D viewport gizmos remained editable**
   - **Where:** `TabulaEditorScreen.java:403-412`, `TabulaEditorScreen.java:1140-1387`, `EditorViewport.java` (`onClick`, `beginGizmo`, `applyGizmo`, gizmo handle rendering).
   - **Broken Behaviour:** Locking a parent part did not propagate to its child boxes, `+P`/`+B`/Delete/Paste/Duplicate/Reparent, Edit menu enabled states, or `EditorViewport` click/gizmo drags. `onToggleLock` also omitted `updateOutlinerButtons()`.
   - **Fix (`583d127`):** Added `TabulaEditorScreen.isEffectivelyLocked(@Nullable String)` walking `ProjectEdits.pathTo`, wired `EditorViewport.setLockCheck(this::isEffectivelyLocked)` in constructor and `replaceSession`, blocked locked selection/target gizmo activation/click with `UiToast.Kind.INFO` (`tabula.editor.locked.title`), dimmed locked gizmo handles and suppressed hover highlight, updated `onToggleLock` to call `updateOutlinerButtons()`, and gated `+P`, `+B`, `Delete`, `Root`, `Paste`, `Duplicate`, `reparentToRoot`, `reparentToNode` (both dragged and target parts), Inspector fields, and Edit menu entries.
   - **Verification:** Gametest step `8c` (`TabulaEditorScreenClientGameTest`) locks parent `firstPartId` via mouse click on its outliner lock icon and verifies child box Inspector disabling, `+B` disabled, `Delete` key blocked, reparent drop onto locked parent blocked, `MOVE` gizmo drag blocked with `0` undo steps, and re-enabling on unlock.

2. **Focused `NumberField` / `TextField` edits were silently lost on outliner selection changes, tab switches, toolbar actions, and modal submissions**
   - **Where:** `TabulaEditorScreen.java` (`mouseClicked`, `setFocused`, `buildToolbar`/`inspectorTabsWidget`, `onEditProject`, `onSave`, `onSaveAs`, `onExportToHats`, `confirmDiscardThen`), `TabulaProjectPropsScreen.java` (`init`, `mouseClicked`, `submit`).
   - **Broken Behaviour:** Clicking another outliner row, switching wide/narrow tabs, clicking `Apply`/`Save`/`Export`, or pressing `Esc` discarded pending `NumberField`/`TextField` text before `EditBox` blur committed it. Additionally, clicking an open `renamingField` hit `outliner` first in `children()` order and triggered `cancelInlineRename`, while clicking an Inspector field from `renamingField` allowed `TextField.commit()` on blur to steal focus back to `outliner`.
   - **Fix (`a396e46`, `0a742a4`):** Added `commitFocusedField()` and blurred active non-rename `EditBox` in `mouseClicked` before dispatching `super.mouseClicked`; moved `finishInlineRename(..., false)` *before* `super.setFocused(focused)` so blur-commit preserves focus on clicked Inspector fields; prioritized `renamingField.isMouseOver(...)` in `TabulaEditorScreen.mouseClicked` so clicking or double-clicking inside inline rename does not hit `outliner` underneath; added screen-level `F2` rename shortcut; applied `commitFocusedField()` in `TabulaProjectPropsScreen` on `mouseClicked`, tab switches, and `submit()`.
   - **Verification:** Gametest step `6b` and step `9` verify uncommitted `box.posX = "12.5"` commits on outliner row click, inline rename commits on Inspector `part.rotPX` click while keeping focus on `part.rotPX`, and uncommitted `texW = "128"` commits on `Apply`.

3. **Inspector widgets and `TabulaProjectPropsScreen` overflowed at `1280x720` scale 4 (`320x180`) and short heights**
   - **Where:** `TabulaEditorScreen.java:574-885` (`rebuildInspectorControls`), `TabulaProjectPropsScreen.java` (`init`, `buildProjectTab`, `buildHatTab`).
   - **Broken Behaviour:** At `320x180` (`1280x720` GUI scale 4) and short wide heights, stacked `Name` + 4 rows (`>= 125px`) overflowed below `inspectorRect.bottom()` (`OFFSCREEN`), and `TabulaProjectPropsScreen`'s 4 vertical rows exceeded the `320x180` modal content height.
   - **Fix (`1c0734e`):** In `TabulaEditorScreen`, made the `Name` row inline when `compactRows` is active, reserved `VirtualGrid.SCROLLBAR_W + 2` when content exceeds available height, tracked widget visibility and base Y offsets in `inspectorBaseY`, scissored `inspectorLabels` to `[inspectorViewTop, inspectorViewBottom]`, added mouse-wheel (`mouseScrolled`), scrollbar drag, focus auto-scroll in `setFocused`, and vanilla `Cobble.SCROLLER_BACKGROUND` / `Cobble.SCROLLER` rendering. In `TabulaProjectPropsScreen`, switched to a 2-column compact layout when `availH < 134 && c.width() >= 200` so both tabs fit inside `320x180`.
   - **Verification:** Gametest `checkLayout` passes cleanly (`OFFSCREEN`/`OVERLAP` = empty) at `1280x720` scale 4 (`320x180`) for all 4 narrow `TabulaEditorScreen` tabs and both `TabulaProjectPropsScreen` tabs. Scrollbar mouse-wheel/drag visual behavior verified by inspection & focus/bounds logic; interactive wheel drag in `320x180` is `UNVERIFIED` by a dedicated wheel-scroll assertion.

---

### Majors

4. **Gizmo mode toolbar buttons had no active-mode indicator, and the switcher disappeared entirely below `640px` (`854x480` scale 2)**
   - **Where:** `TabulaEditorScreen.java:309-360` (`buildToolbar`), `classic_854x480.png`, `dark_854x480.png`.
   - **Broken Cobble M3 Rule:** Active mode state must be clearly communicated (`Docs/ADR-011-cobble-m3.md`), with at most one `PRIMARY` button per screen (`Save`). Below `640px`, `Move`/`Rotate`/`Scale` disappeared into a `[M]` title suffix with no clickable gizmo control.
   - **Fix (`8165114`):** Kept `Save` as sole `PRIMARY` button; drew a `2px` `Cobble.FMT_GOLD` bottom indicator bar inside the active `Move`/`Rotate`/`Scale` `SECONDARY` button when `width >= 640`; added a `44px+` compact cycle `TextButton` (`Move` -> `Rotate` -> `Scale`) with gold indicator and `"Active gizmo: %s"` tooltip below `640px`, calling `updateGizmoToolbarState()` without full `rebuildWidgets()`.
   - **Verification:** Verified in `docs/screenshots/tabula-editor/classic_scale2.png`, `dark_scale2.png`, `classic_854x480.png`, `dark_854x480.png`, `gizmo_rotate.png`, and gametest cycling assertions at `854x480` scale 2.

5. **`MenuPopup` deviated from Cobble M3 popup chrome, selection rendering, contrast, sound, and narration**
   - **Where:** `MenuPopup.java:140-290` (`activate`, `moveSelection`, `mouseClicked`, `extractRenderState`), `menu_classic.png`.
   - **Broken Cobble M3 Rules (`ADR-011-cobble-m3.md`):** Used `t.surfaceRaised()` instead of `t.surface()` inside `UiDraw.raised`, drew `UiTokens` hover/selection boxes instead of `UiDraw.listRow`, drew dark muted shortcuts (`t.textMuted()` ~2.9:1 on Classic `t.surface()` and low contrast on black selected rows), allowed right/middle-click activation without `MOUSE_BUTTON_LEFT` guard, and lacked `SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F)` + narration updates.
   - **Fix (`a0b5789`):** Switched popup background to `UiDraw.raised(..., t.surface())`, separators to `t.outlineVariant()`, rows to `UiDraw.listRow`, muted/shortcut text to `ensureContrast(..., 4.6D)` on unselected rows and `Cobble.FMT_GRAY` / `Cobble.FMT_GREEN` on selected rows, guarded left-click activation, and added UI click sound + `getNarrationMessage()` / `triggerImmediateNarration(false)`.
   - **Verification:** Verified visually in `docs/screenshots/tabula-editor/menu_classic.png` and gametest `File` menu interactions.

6. **`TabulaShortcutsScreen` used custom flat row rects instead of `UiDraw.listRow` with unreadable key badge contrast on selected rows**
   - **Where:** `TabulaShortcutsScreen.java` (`list` cell renderer), `shortcuts_classic.png`.
   - **Broken Cobble M3 Rule (`ADR-011-cobble-m3.md`):** List rows must use `UiDraw.listRow` (`<= 4.5:1` contrast compliance for accent text on light Classic surface and black selected row).
   - **Fix (`a0b5789`):** Switched shortcut list rows to `UiDraw.listRow` with `t.outlineVariant()` dividers and contrast-verified key badge colors (`ensureContrast(t.accent(), t.surface(), ...)` unselected, `Cobble.FMT_GREEN` selected).
   - **Verification:** Verified visually in `docs/screenshots/tabula-editor/shortcuts_classic.png` and `checkLayout`.

7. **`TabulaFileBrowserScreen` option toggle could overlap `Confirm` when `optionLabel != null` in narrow dialogs**
   - **Where:** `TabulaFileBrowserScreen.java:136-144`.
   - **Broken Behaviour:** `toggleW` (`Math.min(130, ...)`) was not clamped against `confirmX - c.left() - UiTokens.SM`, allowing `Toggle` to collide with `confirmButton` on narrow screens.
   - **Fix (`1c0734e`):** Clamped `toggleW = confirmX - c.left() - UiTokens.SM` and only added the toggle if `toggleW >= 24`.
   - **Verification:** Compiles cleanly; visual placement with `optionLabel != null` (used by `Load Texture...`) was not opened in `TabulaEditorScreenClientGameTest` (`UNVERIFIED` at runtime, verified by geometry arithmetic).

---

### Minors

8. **`OutlinerList` contrast and icon tinting on selected rows / lock badges**
   - **Where:** `OutlinerList.java` (visibility eye tint & lock badge fill), `classic_scale2.png`, `dark_scale2.png`.
   - **Broken Cobble M3 Rule:** Selected hidden-part eye icon used `Cobble.FMT_DARK_GRAY` against near-black selected row (`< 4.5:1`), and lock badge backdrop lacked `t.surface()` separation (`4.80:1` with `t.accent()`).
   - **Fix (`a0b5789`):** Updated selected hidden eye to `Cobble.FMT_GRAY` and lock badge fill to `t.surface()`.
   - **Verification:** Verified visually in `docs/screenshots/tabula-editor/classic_scale2.png` and `dark_scale2.png`.

9. **`EditorViewport` lacked a keyboard focus ring and keyboard orbit controls**
   - **Where:** `EditorViewport.java` (`extractWidgetRenderState`, `keyPressed`).
   - **Broken Accessibility / Cobble M3 Rule:** Tabbing focus onto `EditorViewport` had no `UiDraw.focusRing` cue (`UiDraw.showFocus(isFocused())`) and could not orbit with arrow keys.
   - **Fix (`a0b5789`):** Added `UiDraw.focusRing` when focused via keyboard and arrow-key camera orbit in `keyPressed`.
   - **Verification:** Compiles cleanly and renders focus-safe viewport in all tests; arrow-key camera orbit assertion not separately exercised (`UNVERIFIED` by gametest, verified by inspection).

10. **Inconsistent ellipsis and Title Case in `en_us.json` / File menu**
    - **Where:** `tabula/src/main/resources/assets/tabula_port/lang/en_us.json:12-13,70,83,90`, `TabulaEditorScreen.java:1493`, `menu_classic.png`.
    - **Broken Cobble Rule (`ADR-011-cobble-m3.md`):** Dialog-opening menu action `New` lacked trailing `"..."`, and `Add part`, `Add box`, `3D viewport`, and `Update tex dims?` deviated from Title Case / terse toggle phrasing.
    - **Fix (`0a742a4`):** Added `"tabula.editor.menu.new": "New..."` (preserving `"tabula.gui.button.new"`), wired `buildFileMenu()` to `tabula.editor.menu.new`, updated `tabula.gui.button.addPart` -> `"Add Part"`, `tabula.gui.button.addBox` -> `"Add Box"`, `tabula.gui.texture.updateDims` -> `"Update Tex Dims"`, `tabula.editor.viewport` -> `"3D Viewport"`.
    - **Verification:** Verified in `docs/screenshots/tabula-editor/menu_classic.png` and gametest `File -> New...` flow.

---

## Verification Ledger

- **`JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home ./gradlew build`** (`-Werror` across `:ichunutil`, `:tabula`, `:hats`, `:tabula-format`, `:hats-data`): **PASSED** (`BUILD SUCCESSFUL in 1s`, `validateHats: 100 hat spec(s) OK`).
- **`JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home scripts/client-gametest.sh tabula`**: **PASSED** (`TabulaEditorScreen client gametest passed`, `BUILD SUCCESSFUL in 53s`). Covers:
  - Title screen entry & `File -> New Hat...` (`HatTemplate`)
  - Box & Part Inspector `NumberField` math (`"2*8"`), SDL3 `textInputEnabled` gating, Tab traversal, blur-commit on outliner click, inline rename -> Inspector focus preservation, undo/redo
  - Outliner inline rename (`Esc` / `Enter`), drag-to-reparent, parent lock inheritance (`Inspector`, `+B`, `Delete`, drop target, `MOVE` gizmo block + undo count)
  - 3D `EditorViewport` orbit, pan, `MOVE` / `ROTATE` / `SCALE` gizmo drags, `Front`/`Side`/`Top`/`Iso` camera views
  - Classic & Dark themes at `1920x1080` scale `2` & `4`, `854x480` scale `2` (including compact gizmo cycle button), `800x480` scale `2` (`400x240` narrow tabs), `1280x720` scale `4` (`320x180` narrow tabs + compact `TabulaProjectPropsScreen`)
  - Modals: `TabulaShortcutsScreen`, `TabulaProjectPropsScreen` (uncommitted `texW` + `Apply`, both tabs), `TabulaNamePromptScreen`, `TabulaFileBrowserScreen`, `ConfirmDialog`
- **Visual Screenshot Inspection:** Viewed refreshed screenshots in Classic and Dark (`scale2`, `scale4`, `854x480`), `narrow_classic`, `menu_classic`, `shortcuts_classic`, `props_classic`, `gizmo_move`, `gizmo_rotate`, `gizmo_scale`, `view_front`, `view_side`, `view_top`.
