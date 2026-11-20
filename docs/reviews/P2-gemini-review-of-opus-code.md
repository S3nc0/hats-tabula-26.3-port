# Phase 2 Cross-Review: Opus Code (Networking, BNS GUI Port, Config Editor GUI, Config Sync, Gametests)

- **Reviewer**: GEMINI (Independent Gate 2 Reviewer)
- **Author**: OPUS
- **Reviewed Branch**: `opus/p2-core` (`0f6f93ad06c51bd19d82c555bd36d45e397b0367`) compared against `main`
- **Review Branch**: `S3nku/p2-review`
- **Verdict**: **APPROVE WITH FIXES**

---

## Executive Summary & Findings Count

| Severity | Count | Summary |
| --- | ---: | --- |
| **Blocker** | 0 | — |
| **Major** | 1 | `ElementList.unfocus` is a no-op (`{}`), preventing `ElementTextField.unfocus()` -> `EditBox.setFocused(false)` -> `Minecraft.onTextInputFocusChange(this, false)` when an `ElementTextField`/`ElementNumberInput` inside an `ElementList.Item` loses focus via window close, `Workspace.removed()`, or clicking outside the list (`ElementList.java:235-238`, `ElementTextField.java:157,264-275`). |
| **Minor** | 3 | (1) Mechanical-pass dead local variables (`mouseX`/`mouseY`/`button`, `keyCode`/`p_keyPressed_2_`, `Matrix3x2fStack stack`) across 18 BNS files; (2) Broad class-level / redundant / uncommented `@SuppressWarnings("unchecked")` and `@SuppressWarnings("rawtypes")` annotations across 15 files; (3) Runtime log files (`ichunutil/logs/**`) committed to git and `logs/` missing from `.gitignore`. |
| **Nit** | 3 | (1) `ElementList.extractRenderState` unconditionally re-renders the focused item in the same stratum even when not dragging (`ElementList.java:199-204`); (2) Redundant `byte[] -> String -> byte[] -> String` round-trip in `IChunUtilClient` -> `ConfigHandler.receiveServerConfig` -> `ConfigBase.applySynced` (`IChunUtilClient.java:27-28`); (3) Scissor regions in `Window`, `View`, `ElementList`, `ElementScrollView`, and `ElementSharedSpace` are balanced on all normal paths but not wrapped in `try/finally`. |

---

## Findings

### [MAJOR-1] SDL3 Text Input Focus Leak when `ElementTextField` / `ElementNumberInput` is inside an `ElementList.Item`

- **Severity**: Major
- **Location**:
  - `ichunutil/src/client/java/ichunport/ichunutil/client/gui/bns/window/view/element/ElementList.java:235-238`
  - `ichunutil/src/client/java/ichunport/ichunutil/client/gui/bns/window/view/element/ElementTextField.java:157, 264-275`
- **Evidence**:
  1. In MC 26.3, SDL3 text input is controlled by `com.mojang.blaze3d.platform.TextInputManager` (`minecraft-clientOnly-1b0498e74c-26.3-sources.jar!com/mojang/blaze3d/platform/TextInputManager.java:11,58-76`), which tracks a single active `owner` and only stops SDL text input when `stopTextInput(Object owner)` is called with `this.owner == owner`:
     ```java
     // TextInputManager.java:58-62
     private void stopTextInput(final Object owner) {
         if (this.owner == owner) {
             this.stopTextInput();
         }
     }
     ```
     `EditBox.setFocused(boolean)` (`EditBox.java:531-536`) notifies `Minecraft.getInstance().onTextInputFocusChange(this, focused)`.
  2. `Workspace.removed()` (`Workspace.java:231-235`) unfocuses the hierarchy on screen close by calling `this.setFocused(null)`, which invokes `Fragment.setFocused(null)` -> `oldFocused.unfocus(guiListener)` (`Fragment.java:371-379`) recursively down `Window` -> `View` -> child `Element`s.
  3. However, `ElementList.java:235-238` overrides `unfocus` as an empty no-op:
     ```java
     @Override
     public void unfocus(@Nullable GuiEventListener guiReplacing)
     {
     }
     ```
     In both `ViewValues` (`ViewValues.java:164-202`, which places `ElementNumberInput` and `ElementTextField` inside `ElementList.Item`) and `ViewEditList` (`ViewEditList.java:135-161`, which places `ElementTextField`/`ElementNumberInput` inside `ElementList.Item`), the focus chain is:
     `WorkspaceConfigs` -> `WindowValues` -> `ViewValues` -> `ElementList` -> `ElementList.Item` -> `ElementNumberInput` (`ElementTextField`).
  4. Because `ElementList.unfocus(guiReplacing)` is `{}`:
     - Closing the screen while a config number/text field is focused (`Workspace.removed()` -> `this.setFocused(null)`) stops at `ElementList.unfocus(null)` and **never** reaches `ElementList.Item.unfocus(null)` or `ElementTextField.unfocus(null)`. `widget.setFocused(false)` is never called, leaving `TextInputManager.textInputEnabled == true` and `TextInputManager.owner` pointing to the closed screen's `FilteredEditBox`.
     - Clicking an element outside the `ElementList` in the same `View` (e.g., clicking one of the config-type tabs in `ViewValues.java:83-102`, or clicking the `"Done"`/`"Cancel"` buttons in `ViewEditList.java:81-106`, which closes the `WindowEditList` via `parent.removeWindow(window)`) calls `View.setFocused(button)` -> `ElementList.unfocus(button)` -> `{}`. The `ElementTextField` inside the `ElementList.Item` never runs `unfocus`, and `parent.removeWindow(window)` (`Workspace.java:133-140`) only calls `window.onClose()` (which `ElementTextField` does not override to unfocus `widget`).
     - Additionally, `ElementTextField.init()` (`ElementTextField.java:157`) unconditionally overwrites `widget = new FilteredEditBox(...)` without calling `widget.setFocused(false)` on any existing focused `widget` first; if `init()` is re-invoked (e.g., on theme/config reload via `ViewValues.java:149`), `TextInputManager.owner` remains permanently stuck on the orphaned `FilteredEditBox` instance.
  5. **Why `ConfigEditorClientGameTest` did not catch this**: In `ConfigEditorClientGameTest.java:135-146`, after clicking `bnsDockBorder` (`ElementNumberInput`), the test immediately clicked `bnsTheme` (`ElementDropdownContextMenu`), which is a sibling `ElementList.Item` *inside the same `ElementList`*. Clicking a different item inside the same `ElementList` calls `ElementList.setFocused(otherItem)` -> `Fragment.setFocused(otherItem)`, which directly calls `oldItem.unfocus(otherItem)` and bypasses `ElementList.unfocus()`.
- **Concrete Fix**:
  1. In `ElementList.java:235-238`, preserve list selection if desired, or unfocus any active child widget inside the focused `Item`:
     ```java
     @Override
     public void unfocus(@Nullable GuiEventListener guiReplacing)
     {
         // Keep the list item selected visually, but unfocus any active child widget (e.g. EditBox / SDL3 text input)
         if(getFocused() instanceof Fragment<?> focusedItem)
         {
             focusedItem.unfocus(guiReplacing);
         }
     }
     ```
  2. In `ElementTextField.java`, ensure `widget.setFocused(false)` is called in `init()` before replacing `widget` (around line 157) and override `onClose()`:
     ```java
     // In ElementTextField.init() before `widget = new FilteredEditBox(...)`:
     if(widget != null && widget.isFocused())
     {
         widget.setFocused(false);
     }
     ```
     ```java
     @Override
     public void onClose()
     {
         super.onClose();
         if(widget != null && widget.isFocused())
         {
             widget.setFocused(false);
         }
     }
     ```
  3. In `ConfigEditorClientGameTest.java`, add a check that focuses `bnsDockBorder`, confirms `isTextInputEnabled(mc)` is `true`, and then closes `WorkspaceConfigs` (or clicks a tab button outside the `ElementList`) and asserts `isTextInputEnabled(mc)` becomes `false`.

---

### [MINOR-1] Unused Local Variables Left Over from the Mechanical Input/Pose Pass

- **Severity**: Minor
- **Location**: 18 files under `ichunutil/src/client/java/ichunport/ichunutil/client/gui/bns/` (listed below with exact lines)
- **Evidence**:
  Brief check #6 requires *"no dead code from the mechanical pass"*. Commit `65f8508` mechanically expanded `MouseButtonEvent` / `KeyEvent` parameters into local variables (`mouseX`, `mouseY`, `button`, `keyCode`, `p_keyPressed_2_`) and converted `PoseStack` to `Matrix3x2fStack stack = graphics.pose();` even in methods that merely forward `event` or `graphics` without reading the locals:
  - **Unused `MouseButtonEvent` / `KeyEvent` destructured locals**:
    - `Fragment.java:334` (`mouseReleased`: `mouseX`, `mouseY`, `button` unused; only `event` is passed to `super.mouseReleased(event)`)
    - `Fragment.java:342` (`mouseClicked`: `mouseX`, `mouseY`, `button` unused)
    - `Workspace.java:444` (`mouseReleased`: `mouseX`, `mouseY`, `button` unused)
    - `Workspace.java:451` (`keyReleased`: `keyCode`, `p_keyPressed_2_` unused)
    - `Window.java:229` (`mouseReleased`: `mouseX`, `mouseY`, `button` unused)
    - `Window.java:259` (`keyReleased`: `keyCode`, `p_keyPressed_2_` unused)
    - `WindowDock.java:114, 121, 128` (`mouseClicked`, `mouseReleased`, `keyReleased`: destructured locals unused)
    - `WindowGreyout.java:81, 98, 105` (`mouseClicked`, `keyPressed`, `keyReleased`: destructured locals unused)
    - `Element.java:59` (`mouseClicked`: `mouseX`, `mouseY`, `button` unused)
    - `ElementFertile.java:40` (`mouseReleased`: `mouseX`, `mouseY`, `button` unused)
    - `ElementList.java:266` (`mouseClicked`: `button` unused)
    - `ElementList.java:273` (`mouseReleased`: `mouseX`, `mouseY`, `button` unused)
    - `ElementList.java:770` (`Item.keyPressed`: `p_keyPressed_2_` unused)
    - `ElementNumberInput.java:235` (`mouseClicked`: `button` unused)
    - `ElementPadding.java:31` (`mouseClicked`: `mouseX`, `mouseY`, `button` unused)
    - `ElementScrollBar.java:241` (`mouseClicked`: `button` unused)
    - `ElementScrollBar.java:253, 308` (`mouseReleased`, `keyPressed`: all destructured locals unused)
    - `ElementTextField.java:251` (`keyReleased`: `keyCode`, `p_keyPressed_2_` unused)
    - `ElementTextWrapper.java:175` (`mouseClicked`: `mouseX`, `mouseY`, `button` unused)
  - **Unused `Matrix3x2fStack stack = graphics.pose();` locals (and unused `org.joml.Matrix3x2fStack` imports)**:
    - `Window.java:418`
    - `ElementButtonAbstract.java:40`
    - `ElementButtonTextured.java:40`
    - `ElementCheckbox.java:29`
    - `ElementList.java:182`
    - `ElementProgressBar.java:27`
    - `ElementScrollBar.java:124`
    - `ElementTextField.java:203`
    - `ElementTexture.java:31`
    - `ElementToggleAbstract.java:41`
    - `ElementToggleTextured.java:40`
- **Concrete Fix**:
  Remove the unused destructured local declarations and unused `Matrix3x2fStack stack = graphics.pose();` lines (along with unused `org.joml.Matrix3x2fStack` imports) in the 18 files listed above.

---

### [MINOR-2] Unnecessary, Redundant, or Broad/Uncommented `@SuppressWarnings` Annotations

- **Severity**: Minor
- **Location**: 15 files under `ichunutil/src/client/java/ichunport/ichunutil/client/gui/`
- **Evidence**:
  Brief check #6 states: *"every `@SuppressWarnings` has a reason and is as narrow as possible"*. Auditing all 21 `@SuppressWarnings` annotations in Opus's client code reveals:
  1. **Completely unused `@SuppressWarnings("unchecked")`** (file compiles cleanly with `-Xlint:all -Werror` when removed):
     - `ElementScrollBar.java:19` — class-level `@SuppressWarnings("unchecked")`, but `ElementScrollBar` performs zero unchecked casts.
  2. **Redundant duplicate `@SuppressWarnings("unchecked")`**:
     - `WindowGeneric.java:9` has a class-level `@SuppressWarnings("unchecked")`, while `WindowGeneric.java:22` and `WindowGeneric.java:30` also carry method-level `@SuppressWarnings("unchecked")` on the only two methods (`setCurrentView`, `getCurrentView`) that cast `(V)`. Furthermore, none of the three has a reason comment.
  3. **Class-level `@SuppressWarnings("unchecked")` without reason comments that can be narrowed to the specific self-typed fluent methods (`return (T)this;` / `return (W)this;`)**:
     - `Fragment.java:20` (class-level, no comment; also `Fragment.java:398` has `@SuppressWarnings("rawtypes")` without a comment)
     - `Rectangle.java:23` (`@SuppressWarnings("rawtypes")` without a comment)
     - `Workspace.java:30` (class-level, no comment)
     - `Window.java:27` (class-level, no comment)
     - `WindowContextMenu.java:18` (class-level, no comment; only `ContextMenuObjects.getObject` at line 50 casts)
     - `Element.java:19` (class-level, no comment; only `setId` at line 42 casts `(T)this`)
     - `ElementClickable.java:17` (class-level, no comment; only `setDisabled` at line 35 casts `(T)this`)
     - `ElementList.java:36` (class-level, no comment)
     - `ElementScrollView.java:15` (class-level, no comment)
     - `ElementTextField.java:29` (class-level, no comment)
     - `ElementTextWrapper.java:21` (class-level, no comment)
     - `ElementToggleAbstract.java:13` (class-level, no comment)
  4. **Method-level `@SuppressWarnings("unchecked")` without reason comments**:
     - `ElementButtonRotatable.java:25`
     - `ElementToggleRotatable.java:23`
     - `ViewEditList.java:33` (`@SuppressWarnings({"unchecked", "rawtypes"})` — comment explains `rawtypes` for `Function<List, Boolean>`, but not `unchecked` for `listObj.forEach(...)`).
  *(Note: `Networking.java:46`, `ConfigClient.java:30`, `ViewValues.java:108`, and `ViewValues.java:244` are properly narrowed and documented.)*
- **Concrete Fix**:
  - Delete `@SuppressWarnings("unchecked")` from `ElementScrollBar.java:19` and `WindowGeneric.java:9`.
  - Move the class-level `@SuppressWarnings("unchecked")` annotations on `Fragment`, `Workspace`, `Window`, `WindowContextMenu`, `Element`, `ElementClickable`, `ElementList`, `ElementScrollView`, `ElementTextField`, `ElementTextWrapper`, and `ElementToggleAbstract` down to the specific fluent/generic methods that perform `(T)this` or generic casts, and add a brief `// Self-typed fluent builder cast` (or similar) comment to each.

---

### [MINOR-3] Runtime Log Files Committed Under `ichunutil/logs/` and Missing from `.gitignore`

- **Severity**: Minor
- **Location**:
  - `.gitignore:1-13`
  - `ichunutil/logs/latest.log` and `ichunutil/logs/2026-11-20-{1..7}.log.gz`
- **Evidence**:
  Commits `f48c8ee` and `7c5684c` committed `ichunutil/logs/latest.log` and `ichunutil/logs/2026-11-20-1.log.gz` through `2026-11-20-7.log.gz` into the repository. Because `:ichunutil:runClientGameTest` sets `runDir = "logs"` (`ichunutil/build.gradle:39`), every run of `scripts/client-gametest.sh` modifies tracked files under `ichunutil/logs/`, leaving `git status` dirty after test runs.
- **Concrete Fix**:
  Run `git rm -r --cached ichunutil/logs` and add `logs/` and `*/logs/` (and `*/run/`) to `.gitignore`.

---

### [NIT-1] `ElementList.extractRenderState` Re-renders Focused Item Unconditionally in the Same Stratum

- **Severity**: Nit
- **Location**: `ichunutil/src/client/java/ichunport/ichunutil/client/gui/bns/window/view/element/ElementList.java:199-204`
- **Evidence**:
  ```java
  items.forEach(item -> item.extractRenderState(graphics, mouseX, mouseY, partialTick));
  if(getFocused() instanceof Item)
  {
      ((Item<I>)getFocused()).extractRenderState(graphics, mouseX, mouseY, partialTick);
  }
  ```
  Even when `pos == null` (the item is not being dragged to reorder), the focused `Item` is rendered twice every frame at the exact same coordinates. Moreover, when `pos != null` (dragging an item over sibling items), rendering it in the same stratum without `graphics.nextStratum()` means sibling items' text (drawn in the deferred text pass) can overlap the dragged item's background fill.
- **Concrete Fix**:
  Only re-render the focused `Item` when `isDragging() && pos != null`, or call `graphics.nextStratum()` before rendering the dragged item on top.

---

### [NIT-2] Redundant `byte[] -> String -> byte[] -> String` Round-Trip on Config Sync Receipt

- **Severity**: Nit
- **Location**:
  - `ichunutil/src/client/java/ichunport/ichunutil/client/core/IChunUtilClient.java:27-28`
  - `ichunutil/src/main/java/ichunport/ichunutil/common/config/ConfigHandler.java:326-335`
  - `ichunutil/src/main/java/ichunport/ichunutil/common/config/ConfigBase.java:389-401`
- **Evidence**:
  `ConfigSyncPayload` already carries `byte[] toml`. In `IChunUtilClient.java:27-28`:
  ```java
  String toml = new String(payload.toml(), StandardCharsets.UTF_8);
  ConfigHandler.receiveServerConfig(payload.fileName(), toml);
  ```
  `ConfigHandler.receiveServerConfig(String, String)` immediately converts `tomlString.getBytes(StandardCharsets.UTF_8)` back into a `byte[]` to call `configBase.applySynced(byte[])`, which converts it back via `new String(payload, StandardCharsets.UTF_8)`.
- **Concrete Fix**:
  Overload or change `ConfigHandler.receiveServerConfig(String fileName, byte[] tomlBytes)` to pass `payload.toml()` directly to `configBase.applySynced(tomlBytes)`.

---

### [NIT-3] Scissor Blocks Not Wrapped in `try / finally`

- **Severity**: Nit
- **Location**:
  - `Window.java:108-130`
  - `View.java:46-58`
  - `ElementList.java:196-206`
  - `ElementScrollView.java:148-159`
  - `ElementSharedSpace.java:65-72`
- **Evidence**:
  All 5 `setScissor` / `endScissor` (`resetScissorToParent`) pairs are balanced 1:1 on every normal control path (no early returns between `setScissor` and `endScissor`). Wrapping the child rendering body in `try { ... } finally { endScissor(graphics); }` (or `resetScissorToParent(graphics)`) would additionally guarantee scissor stack balance if a custom child element throws a runtime exception during rendering.
- **Concrete Fix**:
  Wrap the code between `setScissor(graphics)` and `endScissor(graphics)` / `resetScissorToParent(graphics)` in `try / finally`.

---

## Check 1: API Truth Verification (19 Symbols Verified Against 26.3 & Fabric Sources Jars)

All symbols below were verified directly against the decompiled sources jars in:
- `MC_CLIENT_JAR` = `/Users/s3nku/orca/workspaces/minecraft-hats-26.3-fabric-update/p1-scaffold/.gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-clientOnly-1b0498e74c/26.3/minecraft-clientOnly-1b0498e74c-26.3-sources.jar`
- `MC_COMMON_JAR` = `/Users/s3nku/orca/workspaces/minecraft-hats-26.3-fabric-update/p1-scaffold/.gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-common-1b0498e74c/26.3/minecraft-common-1b0498e74c-26.3-sources.jar`
- `FABRIC_CACHE` = `/Users/s3nku/.gradle/caches/modules-2/files-2.1/net.fabricmc.fabric-api/`

| # | Symbol / Signature | Sources Jar `file:line` | Opus Code `file:line` | Verification Notes |
| ---: | --- | --- | --- | --- |
| 1 | `net.minecraft.client.gui.GuiGraphicsExtractor` | `MC_CLIENT_JAR!net/minecraft/client/gui/GuiGraphicsExtractor.java:91` | `Fragment.java:8`, `Workspace.java:11`, `RenderHelper.java:6` | Confirmed class replacing `GuiGraphics` in 26.3; holds `GuiRenderState guiRenderState`, `Matrix3x2fStack pose`, `ScreenRectangleStack scissorStack`, and `CursorType pendingCursor`. |
| 2 | `GuiGraphicsExtractor.enableScissor(int x0, int y0, int x1, int y1)` & `disableScissor()` | `MC_CLIENT_JAR!net/minecraft/client/gui/GuiGraphicsExtractor.java:157, 162` | `RenderHelper.java:128, 136` | Confirmed `enableScissor` transforms `(x0, y0, x1, y1)` by `this.pose` and pushes onto `this.scissorStack`; `disableScissor` pops `this.scissorStack` (throws `"Scissor stack underflow"` if unbalanced). |
| 3 | `GuiGraphicsExtractor.requestCursor(CursorType cursorType)` | `MC_CLIENT_JAR!net/minecraft/client/gui/GuiGraphicsExtractor.java:129` | `Workspace.java:244, 297`, `ElementTextField.java:220` | Confirmed sets `this.pendingCursor = cursorType`, applied by `GameRenderer` at end of frame (`CursorType.DEFAULT` if not called). |
| 4 | `GuiGraphicsExtractor.nextStratum()` | `MC_CLIENT_JAR!net/minecraft/client/gui/GuiGraphicsExtractor.java:149` | `Workspace.java:328` | Confirmed delegates to `this.guiRenderState.up()`, advancing the GUI stratum so overlapping windows draw above lower windows' text. |
| 5 | `GuiGraphicsExtractor.text(Font font, String str, int x, int y, int color, boolean dropShadow)` | `MC_CLIENT_JAR!net/minecraft/client/gui/GuiGraphicsExtractor.java:255, 265-266` | `Fragment.java:203` | Confirmed renamed from `drawString`; lines 265-266 check `if (ARGB.alpha(color) != 0)`, explaining why `Fragment.drawString` ORs `0xFF000000` when alpha bits are zero (`(color & 0xFF000000) == 0 ? (color | 0xFF000000) : color`). |
| 6 | `GuiGraphicsExtractor.setComponentTooltipForNextFrame(Font font, List<Component> lines, int xo, int yo)` | `MC_CLIENT_JAR!net/minecraft/client/gui/GuiGraphicsExtractor.java:1138` | `Workspace.java:402` | Confirmed schedules deferred tooltip rendering on `GuiGraphicsExtractor` for the current frame. |
| 7 | `Renderable.extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)` | `MC_CLIENT_JAR!net/minecraft/client/gui/components/Renderable.java:6` | `Fragment.java:24`, `Workspace.java:258`, `ElementTextField.java:216` | Confirmed functional interface method replacing `render(GuiGraphics, int, int, float)`. |
| 8 | `CursorTypes.{ARROW, IBEAM, CROSSHAIR, POINTING_HAND, RESIZE_EW, RESIZE_NS}` | `MC_CLIENT_JAR!com/mojang/blaze3d/platform/cursor/CursorTypes.java:4-10` | `Workspace.java:6, 51-56`, `CursorHelper.java:3` | Confirmed SDL3 standard cursor constants via `CursorType.createStandardCursor(...)`. |
| 9 | `MouseButtonEvent(double x, double y, MouseButtonInfo buttonInfo)` (`x()`, `y()`, `button()`) | `MC_CLIENT_JAR!net/minecraft/client/input/MouseButtonEvent.java:3` | `Fragment.java:12, 333, 341`, `Window.java:11, 179`, `ElementList.java:17, 265` | Confirmed record implementing `InputWithModifiers`; `GuiEventListener.mouseClicked(MouseButtonEvent, boolean)` and `mouseReleased(MouseButtonEvent)` (`GuiEventListener.java:16, 20`). |
| 10 | `KeyEvent(int key, int scancode, int modifiers)` & `InputWithModifiers.{isSelection, isConfirmation}` | `MC_CLIENT_JAR!net/minecraft/client/input/KeyEvent.java:9`, `InputWithModifiers.java:18, 22` | `ElementClickable.java:14, 108`, `ElementNumberInput.java:13, 210` | Confirmed `isSelection()` checks `key() == KEY_SPACE \|\| isConfirmation()` (`KEY_RETURN` or `KEY_NUMPADENTER`). |
| 11 | `InputConstants.{MOUSE_BUTTON_LEFT, MOUSE_BUTTON_MIDDLE, MOUSE_BUTTON_RIGHT}` | `MC_CLIENT_JAR!com/mojang/blaze3d/platform/InputConstants.java:145-147` | `ElementClickable.java:4, 90`, `ElementContextMenu.java:4, 48`, `BnsClientGameTest.java:5, 297` | Confirmed SDL3 1-indexed mouse button constants: `MOUSE_BUTTON_LEFT = 1`, `MOUSE_BUTTON_MIDDLE = 2`, `MOUSE_BUTTON_RIGHT = 3` (replacing GLFW's 0-indexed constants). |
| 12 | `EditBox.setFocused(boolean)` & `EditBox.addFormatter(BiFunction<String, Integer, FormattedCharSequence>)` | `MC_CLIENT_JAR!net/minecraft/client/gui/components/EditBox.java:87, 531-551` | `ElementTextField.java:184, 240, 268`, `FilteredEditBox.java:37` | Confirmed `EditBox.setFocused(boolean)` calls `Minecraft.getInstance().onTextInputFocusChange(this, focused)` at line 535; `addFormatter` replaced `setFormatter`. |
| 13 | `TextInputManager` (`textInputEnabled`, `onTextInputFocusChange`, `stopTextInput`) | `MC_CLIENT_JAR!com/mojang/blaze3d/platform/TextInputManager.java:11, 58-76` | `BnsClientGameTest.java:361-371` | Confirmed `Minecraft.getTextInputManager()` owns `boolean textInputEnabled` and `Object owner`, starting/stopping SDL3 text input on focus changes. |
| 14 | `ByteBufCodecs.stringUtf8(int maxStringLength)` & `ByteBufCodecs.byteArray(int maxSize)` | `MC_COMMON_JAR!net/minecraft/network/codec/ByteBufCodecs.java:278, 294` | `ConfigSyncPayload.java:22-23` | Confirmed both codecs enforce their size limits *during decoding* (`Utf8String.read(buf, maxStringLength)` and `ByteBufCodecs.readCount(buf, maxSize)` throwing `DecoderException` before allocating oversized buffers). |
| 15 | `MinecraftServer.isSingleplayerOwner(NameAndId nameAndId)` | `MC_COMMON_JAR!net/minecraft/server/MinecraftServer.java:1804` | `ConfigSyncNetworking.java:63` | Confirmed takes `PlayerConfigEntry`/`NameAndId` via `player.nameAndId()`, returning `true` for the integrated single-player host. |
| 16 | `PayloadTypeRegistry.serverboundPlay()` & `PayloadTypeRegistry.clientboundPlay()` | `FABRIC_CACHE/fabric-networking-api-v1/6.4.1+c58129785d/fabric-networking-api-v1-6.4.1+c58129785d-sources.jar!net/fabricmc/fabric/api/networking/v1/PayloadTypeRegistry.java:172, 179` | `Networking.java:43, 55` | Confirmed Fabric Networking API v1 play-phase payload registration methods. |
| 17 | `ServerPlayNetworking.registerGlobalReceiver` & `ClientPlayNetworking.registerGlobalReceiver` | `FABRIC_CACHE/fabric-networking-api-v1/.../ServerPlayNetworking.java:78`, `ClientPlayNetworking.java:72` | `Networking.java:48`, `ClientNetworking.java:27` | Confirmed `PlayPayloadHandler` runs on the network thread (`Networking.java:49` hops to server thread via `context.server().execute(...)`; `ClientNetworking.java:28` hops to client render thread via `context.client().execute(...)`). |
| 18 | `FabricClientGameTest.runTest(ClientGameTestContext)` & `TestInput.pressMouse(int button)` | `FABRIC_CACHE/fabric-client-gametest-api-v1/6.0.12+131f8d475d/fabric-client-gametest-api-v1-6.0.12+131f8d475d-sources.jar!net/fabricmc/fabric/api/client/gametest/v1/FabricClientGameTest.java:28`, `TestInput.java:257` | `IChunUtilClientGameTest.java:16`, `BnsClientGameTest.java:297` | Confirmed client gametest entrypoint and `TestInput` mouse press API. |
| 19 | `KeyMappingHelper.registerKeyMapping(KeyMapping)` | `FABRIC_CACHE/fabric-key-mapping-api-v1/2.0.8+3434d6d95d/fabric-key-mapping-api-v1-2.0.8+3434d6d95d-sources.jar!net/fabricmc/fabric/api/client/keymapping/v1/KeyMappingHelper.java:50` | `KeyBind.java:36` | Confirmed replaces the deprecated `KeyBindingHelper` in Fabric API for 26.3. |

---

## Check 2: SDL3 Rules Compliance

1. **Zero GLFW references**:
   - `grep -rn "GLFW" ichunutil/src` returned **0 matches**.
   - `CursorHelper.java` is documented as a deprecated stub with all `glfwCreateStandardCursor` / `glfwDestroyCursor` / `glfwSetCursor` lifecycle logic removed in favor of `GuiGraphicsExtractor.requestCursor(CursorType)` and `CursorTypes.*` (`Workspace.java:49-56, 244, 297`).
2. **Zero raw mouse-button or key numbers**:
   - `grep -rnE "button == [0-9]|keyCode == [0-9]" ichunutil/src` returned **0 matches**.
   - Every mouse button check uses `InputConstants.MOUSE_BUTTON_LEFT` (`1`), `InputConstants.MOUSE_BUTTON_RIGHT` (`3`), or `InputConstants.MOUSE_BUTTON_MIDDLE` (`2`):
     - `Workspace.java:427` (`event.button() == InputConstants.MOUSE_BUTTON_LEFT`)
     - `Window.java:186` (`event.button() == InputConstants.MOUSE_BUTTON_LEFT`)
     - `ElementClickable.java:90` (`event.button() == InputConstants.MOUSE_BUTTON_LEFT`)
     - `ElementContextMenu.java:48` (`event.button() == InputConstants.MOUSE_BUTTON_LEFT || event.button() == InputConstants.MOUSE_BUTTON_RIGHT`)
     - `ElementList.java:638` (`event.button() == InputConstants.MOUSE_BUTTON_LEFT`)
     - `ElementNumberInput.java:260` (`event.button() == InputConstants.MOUSE_BUTTON_LEFT`)
     - `ElementTextField.java:234, 240` (`event.button() == InputConstants.MOUSE_BUTTON_RIGHT`, `InputConstants.MOUSE_BUTTON_LEFT`)
   - Every key check uses `InputConstants.KEY_*` or `event.isSelection()` / `event.isConfirmation()` (`ElementClickable.java:108`, `ElementList.java:771-790`, `ElementNumberInput.java:210-228`, `ElementScrollBar.java:309-316`).
3. **Text widget focus reporting (`EditBox.setFocused` / `onTextInputFocusChange`)**:
   - `ElementTextField` delegates directly to `FilteredEditBox extends EditBox`:
     - Clicking into `ElementTextField` (`ElementTextField.java:229-243`) calls `widget.setFocused(true)` -> `EditBox.setFocused(true)` -> `Minecraft.getInstance().onTextInputFocusChange(this, true)`.
     - `ElementTextField.unfocus` (`ElementTextField.java:264-275`) calls `widget.setFocused(false)` -> `EditBox.setFocused(false)` -> `Minecraft.getInstance().onTextInputFocusChange(this, false)`.
     - `Workspace.removed()` (`Workspace.java:231-235`) calls `this.setFocused(null)` so top-level focused elements unfocus on screen close.
   - **Defect found**: As detailed in **[MAJOR-1]**, when an `ElementTextField` or `ElementNumberInput` is nested inside an `ElementList.Item` (such as in `ViewValues` and `ViewEditList`), `ElementList.unfocus()` (`ElementList.java:235-238`) is a no-op `{}` and blocks `unfocus` propagation on window/screen close or when clicking outside the list.

---

## Check 3: Scissor Balance Audit

All scissor calls in `ichunutil/src` route through `RenderHelper.startGlScissor(GuiGraphicsExtractor, int, int, int, int)` (`RenderHelper.java:126-131` -> `graphics.enableScissor(x, y, x + width, y + height)`) and `RenderHelper.endGlScissor(GuiGraphicsExtractor)` (`RenderHelper.java:134-137` -> `graphics.disableScissor()`).

Crucially, `RenderHelper.startGlScissor` removed the original 1.21.5 early return `if(width <= 0 || height <= 0) return;`, ensuring `graphics.enableScissor` is **always** called whenever `startGlScissor` is invoked, so the corresponding `endGlScissor` (`graphics.disableScissor()`) never underflows the `GuiGraphicsExtractor.scissorStack`.

Every call site in the BNS hierarchy was traced:

| Class | Enable Call (`file:line`) | Disable Call (`file:line`) | Early Returns / Branch Balance | Status |
| --- | --- | --- | --- | --- |
| `RenderHelper` | `startGlScissor` (`RenderHelper.java:128`) | `endGlScissor` (`RenderHelper.java:136`) | Unconditional 1:1 wrappers around `graphics.enableScissor` / `graphics.disableScissor`. | Balanced |
| `Fragment` | `setScissor` (`Fragment.java:233`) | `endScissor` (`Fragment.java:244`), `resetScissorToParent` (`Fragment.java:238-241` calls `endScissor` then `parent.setScissor`) | Helper definitions only. | Balanced |
| `Window` | `setScissor(graphics)` (`Window.java:108`) | `endScissor(graphics)` (`Window.java:130`) | Executed only inside `if(!isMinimized())` (`Window.java:106-131`). No early returns between lines 108 and 130. | Balanced (see **[NIT-3]** for `try/finally`) |
| `WindowDock` | None (`WindowDock.java:46-52` overrides `extractRenderState`, does not call `setScissor`) | `endScissor` (`WindowDock.java:102`) is a no-op `{}` | `WindowDock` children are `WindowDockHolder` instances that do not call `resetScissorToParent`. | Balanced |
| `View` | `setScissor(graphics)` (`View.java:47`) | `resetScissorToParent(graphics)` (`View.java:58`) | Called inside `Window.extractRenderState` while `Window`'s scissor is active. `View.setScissor` pushes a 2nd scissor; `View.resetScissorToParent` pops `View`'s scissor (`endScissor`) and re-pushes `Window`'s scissor (`parent.setScissor`), which `Window.endScissor` then pops at `Window.java:130`. Net stack delta = 0. | Balanced |
| `ElementList` | `setScissor(graphics)` (`ElementList.java:196`) | `resetScissorToParent(graphics)` (`ElementList.java:206`) | Pushes list scissor inside `View`, renders items, pops list scissor and restores `View` scissor. No early returns between lines 196 and 206. | Balanced |
| `ElementScrollView` | `setScissor(graphics)` (`ElementScrollView.java:148`) | `resetScissorToParent(graphics)` (`ElementScrollView.java:159`) | Pushes scroll view scissor inside `View`, renders items, pops and restores `View` scissor. No early returns between lines 148 and 159. | Balanced |
| `ElementSharedSpace` | `setScissor(graphics)` (`ElementSharedSpace.java:65`) | `resetScissorToParent(graphics)` (`ElementSharedSpace.java:72`) | Pushes shared space scissor, renders children, pops and restores parent scissor. No early returns between lines 65 and 72. | Balanced |

---

## Check 4: Networking Security & Config Sync Audit

### Networking (`Networking`, `ClientNetworking`, `RateLimiter`, `ServerboundHandler`)
1. **Per-player rate limiting**:
   - `RateLimiter.java:18-62` implements a thread-safe per-player sliding-window token bucket (`ConcurrentHashMap<UUID, Bucket>` with `synchronized` per-bucket accounting).
   - `Networking.java:47-62` requires a positive `maxPerSecond` (default `Networking.DEFAULT_MAX_PER_SECOND = 20`) on every `registerServerbound` call and checks `limiter.tryAcquire(player.getUUID())` on the Netty thread **before** scheduling work onto the server executor (`context.server().execute(...)`), preventing a flooding client from overwhelming the main server thread queue.
   - `ServerPlayConnectionEvents.DISCONNECT` (`Networking.java:32-38`) removes disconnected players' UUIDs from all registered `RateLimiter` instances (`Networking.evictPlayer`), preventing memory leaks across long server sessions.
   - Covered by 5 unit tests in `RateLimiterTest.java:15-73`.
2. **Codec size caps applied during decoding**:
   - `ConfigSyncPayload.STREAM_CODEC` (`ConfigSyncPayload.java:21-26`) uses `ByteBufCodecs.stringUtf8(MAX_FILE_NAME_LENGTH)` (`128` chars) and `ByteBufCodecs.byteArray(MAX_TOML_BYTES)` (`65,536` bytes).
   - Verified in `ByteBufCodecs.java:278, 294` that both limits are passed directly into `Utf8String.read(buf, 128)` and `ByteBufCodecs.readCount(buf, 65536)`, rejecting oversized payloads during ByteBuf decoding before allocation.
   - Covered by 6 unit tests in `ConfigSyncPayloadTest.java:21-92`.
3. **Thread safety & client data distrust**:
   - Serverbound payloads hop to the server thread via `context.server().execute(() -> handler.handle(payload, player))` (`Networking.java:58`) and re-verify `!player.hasDisconnected()` (`Networking.java:59`) before running the handler.
   - Clientbound payloads hop to the client render thread via `context.client().execute(() -> handler.accept(payload))` (`ClientNetworking.java:28`).
   - `ConfigSyncPayload` is registered strictly as **clientbound-only** (`Networking.registerClientbound` at `ConfigSyncNetworking.java:41`); the server never accepts config sync packets from clients.

### Config Sync (`ConfigSyncNetworking`, `IChunUtilClient`, `ConfigHandler`, `ConfigBase`)
1. **Only registered `Config.Type.SERVER` file names are applied**:
   - `ConfigHandler.receiveServerConfig` (`ConfigHandler.java:326-335`) looks up `SERVER_CONFIGS_BY_FILE.get(fileName)` (which is populated exclusively for `config.getConfigType() == ConfigBase.Type.SERVER` in `ConfigHandler.java:58-60`). Unknown file names or non-`SERVER` configs are ignored with a `LOGGER.warn("Received server config sync for unknown SERVER config file: {}", fileName)`.
   - `ConfigBase.applySynced` (`ConfigBase.java:389-401`) also checks `if (getConfigType() != Type.SERVER) return false;` and only updates registered `ValueWrapper` keys via `applyParsedValues`, ignoring unknown TOML keys or invalid values without touching disk.
2. **Single-player host is skipped**:
   - `ConfigSyncNetworking.java:63-66` checks `if (server.isSingleplayerOwner(player.nameAndId())) return;` inside `ServerPlayConnectionEvents.JOIN`, so the integrated server host keeps its in-memory config values without a redundant cache/overwrite cycle.
3. **Restore on disconnect**:
   - `IChunUtilClient.java:32-34` registers `ClientPlayConnectionEvents.DISCONNECT` -> `ConfigHandler.onServerDisconnect()`, which calls `config.restoreFromCache()` on every registered `SERVER` config (`ConfigHandler.java:315-320`) and clears `RECEIVED_SERVER_CONFIGS`.
   - Verified end-to-end against a real embedded `DedicatedServer` in `ConfigSyncClientGameTest.java:57-146`.

---

## Check 5: Behaviour Parity with Original 1.21.5 BNS & Config Editor

Diffing `ichunutil/src/client/java/ichunport/ichunutil/client/gui/` against the original 1.21.5 reference (`reference/ichunutil-1.21.5/common/src/main/java/me/ichun/mods/ichunutil/client/gui/`) shows the following behavioural changes:

| Area | Original 1.21.5 Behaviour | 26.3 Port Behaviour | Justified? |
| --- | --- | --- | --- |
| **Rendering Pipeline & Text Alpha** (`Fragment.java:203`, `Workspace.java:258, 328`) | `render(GuiGraphics, ...)` rendered backgrounds and text immediately in submission order; `drawString` passed `0x00RRGGBB` colors (e.g. `0xFFFFFF`) and MC forced alpha to `0xFF`. | `extractRenderState(GuiGraphicsExtractor, ...)` defers text rendering to the top of the current stratum; `Workspace.renderWindows` calls `graphics.nextStratum()` between windows so upper windows occlude lower windows' text; `Fragment.drawString` forces `0xFF000000` when `(color & 0xFF000000) == 0` because 26.3 `GuiGraphicsExtractor.text` skips `ARGB.alpha(color) == 0`. | **Yes** — documented in `docs/PORTING_NOTES.md` and `docs/API_NOTES.md`; required by 26.3's stratum-based `GuiGraphicsExtractor`. |
| **Cursors** (`Workspace.java:49-56, 244, 297`, `CursorHelper.java`) | Created/destroyed GLFW cursors (`GLFW.glfwCreateStandardCursor`, `glfwSetCursor`) and reset the cursor in `Workspace.onClose()`. | Uses `graphics.requestCursor(CursorType)` per frame with `CursorTypes.{ARROW, IBEAM, CROSSHAIR, POINTING_HAND, RESIZE_EW, RESIZE_NS}`; `CursorHelper` is a no-op deprecation stub. | **Yes** — documented in `docs/PORTING_NOTES.md`; 26.3 resets the cursor to `CursorType.DEFAULT` each frame unless requested. |
| **Input Events & Mouse Button Indexing** (`Fragment`, `Workspace`, `Window`, `Element*`) | `mouseClicked(double, double, int)` with GLFW 0-indexed buttons (`0 = left`, `1 = right`, `2 = middle`); `keyPressed(int, int, int)`. | `mouseClicked(MouseButtonEvent, boolean)` and `keyPressed(KeyEvent)` using `InputConstants.MOUSE_BUTTON_LEFT` (`1`), `MOUSE_BUTTON_RIGHT` (`3`), `MOUSE_BUTTON_MIDDLE` (`2`), and `event.isSelection()` / `event.isConfirmation()`. | **Yes** — required by MC 26.3's SDL3 migration. |
| **Tooltip Rendering** (`Workspace.java:371-403`) | Constructed `ClientTooltipComponent` list and called `graphics.renderTooltipInternal(...)` with custom `TooltipRenderUtil` background colors when `renderMinecraftStyle() == 0`. | Always delegates to `graphics.setComponentTooltipForNextFrame(font, lines, x, y)` using vanilla tooltip styling. | **Yes** — documented in `docs/PORTING_NOTES.md` ("Tooltips: `Workspace.renderTooltip` delegates to `graphics.setComponentTooltipForNextFrame`"). |
| **RenderHelper Scissor & Texture Pipeline** (`RenderHelper.java:18-137`) | Used raw `Matrix4f` + `BufferBuilder` + `Tesselator` + `CoreShaders.POSITION_TEX` / `POSITION_COLOR`; `startGlScissor` returned early when `width <= 0 \|\| height <= 0`. | Uses `GuiGraphicsExtractor.blit(RenderPipelines.GUI_TEXTURED, ...)` and `GuiGraphicsExtractor.fill(...)`; `startGlScissor` always calls `graphics.enableScissor(...)` so `disableScissor()` is always balanced. | **Yes** — documented in `docs/PORTING_NOTES.md`; fixes potential scissor stack underflow when a window/element shrinks to 0 width/height. |
| **Config Adapter Layer** (`ConfigBase`, `ValueWrapper`, `ViewValues.java`) | `WorkspaceConfigs` iterated `ConfigBase.categories` (`TreeSet<ConfigBase.Category>`) and `ConfigBase.Category.Entry` reflection fields, calling `config.save()` and `config.onPropertyChanged(...)`. | `ConfigBase` / `ValueWrapper` in `ichunport.ichunutil.common.config` expose an adapter layer (`getCategories()`, `Category.getEntries()`, `Entry.prop`, `save()`, `onConfigLoaded()`) backed by the Phase 2 NightConfig system; `ViewValues.java:118-120` checks `if(!fileToSave.getConfigType().equals("SERVER") \|\| Minecraft.getInstance().getCurrentServer() == null)` before calling `fileToSave.save()`. | **Yes** — cleanly bridges the ported `WorkspaceConfigs` UI with the Phase 2 config core without duplicating config metadata. |
| **KeyBind In-Game Tick Dispatch** (`KeyBind.java`, `IChunUtilClient.java`) | Registered a client tick listener (`ClientTickEvents.END_CLIENT_TICK`) to poll `KeyBind.tick()` for in-game keybinds (`Hats` keybind etc.). | `KeyBind.java` implements `tick()`, `KeyMappingHelper.registerKeyMapping`, and modifier checks, and `ElementKeyBind` hooks into `WorkspaceConfigs`, **but** no `ClientTickEvents.END_CLIENT_TICK` calls `KeyBind.tick()` yet because `KeyBind` has zero callers until Phase 3/4 (`Hats` / `Tabula`). | **Yes** — intentional for Phase 2 (noted for Phase 3/4 when `Hats` registers in-game keybinds). |
| **SDL3 Text Input Focus inside `ElementList`** (`ElementList.java:235-238`) | `ElementList.unfocus` was `{}` in 1.21.5 (where `EditBox` did not control OS-level SDL3 text input state). | Keeping `ElementList.unfocus` as `{}` in 26.3 prevents child `ElementTextField`s inside list items from notifying `TextInputManager` on window close or focus loss outside the list. | **No** — see **[MAJOR-1]**. |

---

## Check 6: Lint & Quality Audit

- **Compiler warnings**: `./scripts/ci.sh` compiles all 8 Java compile tasks (`:tabula-format:compileJava`, `:tabula-format:compileTestJava`, `:ichunutil:compileJava`, `:ichunutil:compileClientJava`, `:ichunutil:compileTestJava`, `:ichunutil:compileGametestJava`, `:tabula:compileJava`, `:tabula:compileClientJava`, `:hats:compileJava`, `:hats:compileClientJava`) with `-Xlint:all -Xlint:-processing -Werror` (`build.gradle:36-40`) and finishes with **zero warnings**.
- **`@SuppressWarnings` audit**: Found 1 unused class-level annotation (`ElementScrollBar.java:19`), 1 redundant class-level annotation (`WindowGeneric.java:9`), and 13 broad/uncommented `@SuppressWarnings` annotations — detailed in **[MINOR-2]**.
- **Mechanical-pass dead code**: Found unused destructured event locals and unused `Matrix3x2fStack stack = graphics.pose();` declarations across 18 BNS files — detailed in **[MINOR-1]**.

---

## Required Command Runs & Output Logs

### 1. `./scripts/ci.sh`

- **Result**: **PASSED** (exit code `0`, zero warnings)
- **Full Output**:
```text
> Task :tabula-format:compileJava UP-TO-DATE
> Task :tabula-format:processResources NO-SOURCE
> Task :tabula-format:classes UP-TO-DATE
> Task :tabula-format:jar UP-TO-DATE
> Task :tabula:exportClasspath UP-TO-DATE
> Task :ichunutil:compileJava UP-TO-DATE
> Task :ichunutil:exportClasspath UP-TO-DATE
> Task :ichunutil:processResources UP-TO-DATE
> Task :ichunutil:classes UP-TO-DATE
> Task :ichunutil:compileClientJava UP-TO-DATE
> Task :ichunutil:processClientResources UP-TO-DATE
> Task :ichunutil:clientClasses UP-TO-DATE
> Task :ichunutil:processIncludeJars UP-TO-DATE
> Task :ichunutil:jar UP-TO-DATE
> Task :hats:exportClasspath UP-TO-DATE
> Task :hats:compileJava UP-TO-DATE
> Task :hats:processResources UP-TO-DATE
> Task :hats:classes UP-TO-DATE
> Task :hats:compileClientJava UP-TO-DATE
> Task :hats:processClientResources NO-SOURCE
> Task :hats:clientClasses UP-TO-DATE
> Task :hats:processIncludeJars UP-TO-DATE
> Task :hats:jar UP-TO-DATE
> Task :hats:validateAccessWidener NO-SOURCE
> Task :hats:check UP-TO-DATE
> Task :ichunutil:compileTestJava UP-TO-DATE
> Task :ichunutil:processTestResources NO-SOURCE
> Task :ichunutil:testClasses UP-TO-DATE
> Task :ichunutil:compileGametestJava UP-TO-DATE
> Task :ichunutil:processGametestResources UP-TO-DATE
> Task :ichunutil:gametestClasses UP-TO-DATE
> Task :ichunutil:test
> Task :ichunutil:validateAccessWidener NO-SOURCE
> Task :ichunutil:check
> Task :tabula:compileJava UP-TO-DATE
> Task :tabula:processResources UP-TO-DATE
> Task :tabula:classes UP-TO-DATE
> Task :tabula:compileClientJava UP-TO-DATE
> Task :tabula:processClientResources UP-TO-DATE
> Task :tabula:clientClasses UP-TO-DATE
> Task :tabula:processIncludeJars UP-TO-DATE
> Task :tabula:jar UP-TO-DATE
> Task :tabula:validateAccessWidener NO-SOURCE
> Task :tabula:check UP-TO-DATE
> Task :tabula-format:assemble UP-TO-DATE
> Task :tabula-format:compileTestJava UP-TO-DATE
> Task :tabula-format:processTestResources NO-SOURCE
> Task :tabula-format:testClasses UP-TO-DATE
> Task :tabula-format:test
> Task :tabula-format:check
> Task :tabula-format:build
> Task :hats:assemble UP-TO-DATE
> Task :hats:build UP-TO-DATE
> Task :ichunutil:assemble UP-TO-DATE
> Task :ichunutil:build
> Task :tabula:assemble UP-TO-DATE
> Task :tabula:build UP-TO-DATE

BUILD SUCCESSFUL in 3s
32 actionable tasks: 2 executed, 30 up-to-date
```

---

### 2. `./scripts/client-gametest.sh`

- **Result**: **PASSED** (exit code `0`, all 3 client gametests passed)
  - `[04:41:07] [Test thread/INFO] (ichunutil_port_gametest) BNS client gametest passed`
  - `[04:41:08] [Test thread/INFO] (ichunutil_port_gametest) Config editor client gametest passed`
  - `[04:41:14] [Test thread/INFO] (ichunutil_port_gametest) Config sync client gametest passed`
- **WARN / ERROR Line Attribution**:

| Timestamp & Thread | Level & Logger | Message | Owner |
| --- | --- | --- | --- |
| `[04:41:03] [Render thread/ERROR]` | `(Minecraft)` | `Illegal option value 0 for Anisotropic Filtering` | **Vanilla Minecraft 26.3 / Fabric Client Gametest** (default options initialization before graphics capabilities are queried). |
| `[04:41:04] [Render thread/WARN]` | `(Minecraft)` | `Device [Apple M5] supports all extensions from FeatureSet [Vulkan Portability Subset], making required` | **Vanilla Minecraft 26.3 / MoltenVK / Metal driver** (macOS Apple Silicon device probe). |
| `[04:41:04] [Render thread/INFO]` | `(Minecraft)` | `WARNING: Output of vertex shader '_interface_variable_0x' not read by fragment shader` (repeated during shader compilation) | **Vanilla Minecraft 26.3 core shaders** on macOS OpenGL/Metal shader compiler. |
| `[04:41:05] [Render thread/WARN]` | `(Minecraft)` | `Requested post effect does not exist: minecraft:end_of_frame` | **Vanilla Minecraft 26.3 renderer** (post-effect lookup during initial frame). |
| `[04:41:09] [Server thread/WARN]` | `(Minecraft)` | `**** SERVER IS RUNNING IN OFFLINE/INSECURE MODE!` (4-line banner) | **Vanilla Minecraft DedicatedServer**, intentionally started with `online-mode=false` by `ConfigSyncClientGameTest` (`ConfigSyncClientGameTest.java:63`) so the dev test client can connect over local loopback without Mojang session auth. |

*(Zero `WARN` or `ERROR` lines were emitted by `ichunutil_port`, `ichunutil_port_gametest`, `tabula_port`, or `hats_port`.)*

- **Full Output**:
```text
> Task :ichunutil:compileJava UP-TO-DATE
> Task :ichunutil:exportClasspath UP-TO-DATE
> Task :ichunutil:processResources UP-TO-DATE
> Task :ichunutil:classes UP-TO-DATE
> Task :ichunutil:compileClientJava UP-TO-DATE
> Task :ichunutil:processClientResources UP-TO-DATE
> Task :ichunutil:clientClasses UP-TO-DATE
> Task :ichunutil:compileGametestJava UP-TO-DATE
> Task :ichunutil:processGametestResources UP-TO-DATE
> Task :ichunutil:gametestClasses UP-TO-DATE
> Task :ichunutil:generateDLIConfig UP-TO-DATE
> Task :ichunutil:generateLog4jConfig UP-TO-DATE
> Task :ichunutil:processIncludeJars UP-TO-DATE
> Task :ichunutil:configureClientLaunch UP-TO-DATE

> Task :ichunutil:runClientGameTest
[04:41:02] [main/INFO] (FabricLoader/GameProvider) Loading Minecraft 26.3 with Fabric Loader 0.20.1
[04:41:02] [main/INFO] (FabricLoader/Mappings) Mappings not present!
[04:41:02] [main/INFO] (FabricLoader) Loading 56 mods:
	- fabric-advancement-api-v1 1.0.1+38c7a2d55d
	- fabric-api 0.166.2+26.3
	- fabric-api-base 2.0.6+fcdff87f5d
	- fabric-api-lookup-api-v1 2.0.24+3434d6d95d
	- fabric-biome-api-v1 20.2.0+423307765d
	- fabric-block-api-v1 3.1.0+0ae6f9115d
	- fabric-block-getter-api-v2 2.0.9+3434d6d95d
	- fabric-block-view-api-v2 2.0.9+3434d6d95d
	- fabric-client-gametest-api-v1 6.0.12+131f8d475d
	- fabric-command-api-v2 3.1.2+fcdff87f5d
	- fabric-content-registries-v0 15.0.7+74ed1ea55d
	- fabric-convention-tags-v2 4.10.5+187b64905d
	- fabric-crash-report-info-v1 1.0.7+fcdff87f5d
	- fabric-creative-tab-api-v1 5.0.22+fcdff87f5d
	- fabric-data-attachment-api-v1 2.2.35+af2d4d095d
	- fabric-data-generation-api-v1 27.4.3+187b64905d
	- fabric-debug-api-v1 1.0.5+5af7744b5d
	- fabric-dimensions-v1 5.1.20+5af7744b5d
	- fabric-entity-events-v1 6.0.4+3434d6d95d
	- fabric-events-interaction-v0 5.3.10+b9b88df45d
	- fabric-game-rule-api-v1 4.0.10+3434d6d95d
	- fabric-gametest-api-v1 4.0.36+3434d6d95d
	- fabric-item-api-v1 14.8.1+8f511c9f5d
	- fabric-item-group-api-v1 6.1.6+fcdff87f5d
	- fabric-key-mapping-api-v1 2.0.8+3434d6d95d
	- fabric-lifecycle-events-v1 4.1.9+ffef5f675d
	- fabric-loot-api-v3 4.0.9+4068fd645d
	- fabric-menu-api-v1 2.0.31+ed66f0a35d
	- fabric-message-api-v1 7.1.0+3e5b46335d
	- fabric-model-loading-api-v1 8.1.3+c9ce15655d
	- fabric-networking-api-v1 6.4.1+c58129785d
	- fabric-object-builder-api-v1 24.1.13+e2f63d3e5d
	- fabric-particles-v1 5.0.28+3434d6d95d
	- fabric-permission-api-v1 1.0.8+fcdff87f5d
	- fabric-recipe-api-v1 10.0.12+b9b88df45d
	- fabric-registry-sync-v0 8.0.5+1ca9f6365d
	- fabric-renderer-api-v1 9.2.6+3434d6d95d
	- fabric-renderer-indigo 6.2.6+5af7744b5d
	- fabric-rendering-fluids-v1 6.0.6+3434d6d95d
	- fabric-rendering-v1 16.5.2+28fc25a95d
	- fabric-resource-conditions-api-v1 6.2.1+fd3b1d565d
	- fabric-resource-loader-v0 3.3.27+4fc5413f5d
	- fabric-resource-loader-v1 3.1.0+5af7744b5d
	- fabric-screen-api-v1 4.1.0+5af7744b5d
	- fabric-screen-handler-api-v1 2.0.22+ed66f0a35d
	- fabric-serialization-api-v1 2.0.8+bb0d41e65d
	- fabric-sound-api-v1 2.0.8+fcdff87f5d
	- fabric-tag-api-v1 2.1.11+fcdff87f5d
	- fabric-transfer-api-v1 8.0.27+c8357e785d
	- fabric-transitive-access-wideners-v1 8.1.17+e2f63d3e5d
	- fabricloader 0.20.1
	- ichunutil_port 1.0.0-alpha.1
	   \-- org_jetbrains_annotations 16.0.2
	- ichunutil_port_gametest 1.0.0-alpha.1
	- java 25
	- minecraft 26.3
	- mixinextras 0.5.5
[04:41:02] [main/INFO] (FabricLoader/Mixin) SpongePowered MIXIN Subsystem Version=0.8.7 Source=file:/Users/s3nku/.gradle/caches/modules-2/files-2.1/net.fabricmc/sponge-mixin/0.17.5+mixin.0.8.7/cef8519a91129d0c21fa03bb9378f0e8ca810e5/sponge-mixin-0.17.5+mixin.0.8.7.jar Service=Knot/Fabric Env=CLIENT
[04:41:02] [main/INFO] (FabricLoader/MixinExtras|Service) Initializing MixinExtras via com.llamalad7.mixinextras.service.MixinExtrasServiceImpl(version=0.5.5).
[04:41:03] [Render thread/INFO] (Minecraft) Compression will use Java, encryption will use Java
[04:41:03] [Render thread/INFO] (Minecraft) Setting user: Player0
[04:41:03] [Render thread/ERROR] (Minecraft) Illegal option value 0 for Anisotropic Filtering
[04:41:04] [Render thread/INFO] (ichunutil_port) Loaded config file ichunutil_port.toml
[04:41:04] [Render thread/INFO] (ichunutil_port) hello from ichunutil_port
[04:41:04] [Render thread/INFO] (ichunutil_port) Loaded config file ichunutil_port_client.toml
[04:41:04] [Render thread/INFO] (Minecraft) Backend library: SDL 3.4.2 (compiled with 3.4.0)
[04:41:04] [Render thread/INFO] (Minecraft) Window subsystem: cocoa
[04:41:04] [Render thread/WARN] (Minecraft) Device [Apple M5] supports all extensions from FeatureSet [Vulkan Portability Subset], making required
[04:41:04] [Render thread/INFO] (Minecraft) Using optional rendering extensions: GL_ARB_buffer_storage, GL_ARB_direct_state_access, GL_ARB_instanced_arrays, GL_ARB_multi_bind, GL_ARB_pixel_buffer_object, GL_ARB_Texture_barrier, GL_ARB_texture_filter_anisotropic, GL_ARB_texture_storage, GL_ARB_uniform_buffer_object, GL_ARB_vertex_array_bgra, GL_ARB_vertex_attrib_binding, GL_EXT_debug_label, GL_EXT_debug_marker, GL_KHR_debug
[04:41:04] [Render thread/INFO] (Minecraft) Reloading ResourceManager: vanilla, fabric-convention-tags-v2, fabric-gametest-api-v1, ichunutil_port
[04:41:04] [Worker-Main-8/INFO] (Minecraft) Found unifont_all_no_pua-17.0.03.hex, loading
[04:41:04] [Worker-Main-1/INFO] (Minecraft) Found unifont_pua-17.0.03.hex, loading
[04:41:04] [Worker-Main-4/INFO] (Minecraft) Found unifont_jp_patch-17.0.03.hex, loading
[04:41:05] [Render thread/INFO] (Minecraft) OpenAL initialized on device MacBook Proのスピーカー
[04:41:05] [Render thread/INFO] (Minecraft) Sound engine started
[04:41:05] [Render thread/INFO] (Minecraft) Created: 1024x512x4 minecraft:textures/atlas/blocks.png-atlas
[04:41:05] [Render thread/INFO] (Minecraft) Created: 256x256x4 minecraft:textures/atlas/Items.png-atlas
[04:41:05] [Render thread/INFO] (Minecraft) Created: 1024x512x0 minecraft:textures/atlas/shield_patterns.png-atlas
[04:41:05] [Render thread/INFO] (Minecraft) Created: 1024x512x0 minecraft:textures/atlas/banner_patterns.png-atlas
[04:41:05] [Render thread/INFO] (Minecraft) Created: 2048x1024x0 minecraft:textures/atlas/armor_trims.png-atlas
[04:41:05] [Render thread/INFO] (Minecraft) Created: 128x64x0 minecraft:textures/atlas/decorated_pot.png-atlas
[04:41:05] [Render thread/INFO] (Minecraft) Created: 512x256x0 minecraft:textures/atlas/chest.png-atlas
[04:41:05] [Render thread/INFO] (Minecraft) Created: 512x256x0 minecraft:textures/atlas/beds.png-atlas
[04:41:05] [Render thread/INFO] (Minecraft) Created: 512x256x0 minecraft:textures/atlas/shulker_boxes.png-atlas
[04:41:05] [Render thread/INFO] (Minecraft) Created: 256x256x0 minecraft:textures/atlas/signs.png-atlas
[04:41:05] [Render thread/INFO] (Minecraft) Created: 512x256x0 minecraft:textures/atlas/celestials.png-atlas
[04:41:05] [Render thread/INFO] (Minecraft) Created: 512x256x0 minecraft:textures/atlas/paintings.png-atlas
[04:41:05] [Render thread/INFO] (Minecraft) Created: 512x512x0 minecraft:textures/atlas/particles.png-atlas
[04:41:05] [Render thread/INFO] (Minecraft) Created: 128x128x0 minecraft:textures/atlas/map_decorations.png-atlas
[04:41:05] [Render thread/INFO] (Minecraft) Created: 1024x512x0 minecraft:textures/atlas/gui.png-atlas
[04:41:05] [Render thread/WARN] (Minecraft) Requested post effect does not exist: minecraft:end_of_frame
[04:41:05] [Test thread/INFO] (ichunutil_port_gametest) Saved screenshot to /Users/s3nku/orca/workspaces/minecraft-hats-26.3-fabric-update/p2-review/ichunutil/logs/screenshots/bns_workspace.png
[04:41:07] [Test thread/INFO] (ichunutil_port_gametest) Saved screenshot to /Users/s3nku/orca/workspaces/minecraft-hats-26.3-fabric-update/p2-review/ichunutil/logs/screenshots/bns_workspace_interacted.png
[04:41:07] [Test thread/INFO] (ichunutil_port_gametest) BNS client gametest passed
[04:41:07] [Test thread/INFO] (ichunutil_port_gametest) Saved screenshot to /Users/s3nku/orca/workspaces/minecraft-hats-26.3-fabric-update/p2-review/ichunutil/logs/screenshots/config_editor.png
[04:41:08] [Test thread/INFO] (ichunutil_port) Saved config file ichunutil_port_client.toml
[04:41:08] [Test thread/INFO] (ichunutil_port_gametest) Saved screenshot to /Users/s3nku/orca/workspaces/minecraft-hats-26.3-fabric-update/p2-review/ichunutil/logs/screenshots/config_editor_interacted.png
[04:41:08] [Test thread/INFO] (ichunutil_port) Saved config file ichunutil_port_client.toml
[04:41:08] [Test thread/INFO] (ichunutil_port_gametest) Config editor client gametest passed
[04:41:08] [Test thread/INFO] (ichunutil_port) Created default config file ichunutil_sync_gametest.toml
[04:41:09] [Worker-Main-1/INFO] (Minecraft) No existing world data, creating new world
[04:41:09] [Worker-Main-1/INFO] (Minecraft) Loaded 1866 advancements
[04:41:09] [Test thread/INFO] (BiomeModificationImpl) Applied 0 biome modifications to 0 of 67 new biomes in 299.0 μs
[04:41:09] [Server thread/INFO] (Minecraft) Starting minecraft server version 26.3
[04:41:09] [Server thread/INFO] (Minecraft) Loading properties
[04:41:09] [Server thread/INFO] (Minecraft) Default game type: CREATIVE
[04:41:09] [Server thread/INFO] (Minecraft) Generating keypair
[04:41:09] [Server thread/INFO] (Minecraft) Starting Minecraft server on 127.0.0.1:0
[04:41:09] [Server thread/INFO] (Minecraft) Using default channel type
[04:41:09] [Server thread/WARN] (Minecraft) **** SERVER IS RUNNING IN OFFLINE/INSECURE MODE!
[04:41:09] [Server thread/WARN] (Minecraft) The server will make no attempt to authenticate usernames. Beware.
[04:41:09] [Server thread/WARN] (Minecraft) While this makes the game possible to play without internet access, it also opens up the ability for hackers to connect with any username they choose.
[04:41:09] [Server thread/WARN] (Minecraft) To change this, set "online-mode" to "true" in the server.properties file.
[04:41:09] [Server thread/INFO] (Minecraft) Preparing level "world"
[04:41:10] [Server thread/INFO] (Minecraft) Selecting global world spawn...
[04:41:10] [Server thread/INFO] (Minecraft) Loading 0 persistent chunks...
[04:41:10] [Server thread/INFO] (Minecraft) Preparing spawn area: 100%
[04:41:10] [Server thread/INFO] (Minecraft) Time elapsed: 190 ms
[04:41:10] [Server thread/INFO] (Minecraft) Done (0.289s)! For help, type "help"
[04:41:10] [Test thread/INFO] (ichunutil_port_gametest) Dedicated server started on 127.0.0.1:53015
[04:41:10] [Render thread/INFO] (Minecraft) Connecting to 127.0.0.1, 53015
[04:41:11] [Server thread/INFO] (Minecraft) Player0[/127.0.0.1:53017] logged in with entity id 1 at (6.5, 68.0, -5.5)
[04:41:11] [Server thread/INFO] (Minecraft) Player0 joined the game
[04:41:11] [Render thread/INFO] (ichunutil_port) Applied synced SERVER config for ichunutil_sync_gametest.toml
[04:41:11] [Render thread/INFO] (Minecraft) Loaded 83 advancements
[04:41:14] [Render thread/INFO] (ichunutil_port) Restored 2 SERVER config(s) after disconnect
[04:41:14] [Server thread/INFO] (Minecraft) Player0 lost connection: Disconnected
[04:41:14] [Server thread/INFO] (Minecraft) Player0 left the game
[04:41:14] [Server thread/INFO] (Minecraft) Stopping server
[04:41:14] [Server thread/INFO] (Minecraft) Saving players
[04:41:14] [Server thread/INFO] (Minecraft) Saving worlds
[04:41:14] [Server thread/INFO] (Minecraft) Saving chunks for level 'ServerLevel[world]'/minecraft:overworld
[04:41:14] [Server thread/INFO] (Minecraft) Saving chunks for level 'ServerLevel[world]'/minecraft:the_nether
[04:41:14] [Server thread/INFO] (Minecraft) Saving chunks for level 'ServerLevel[world]'/minecraft:the_end
[04:41:14] [Server thread/INFO] (Minecraft) ThreadedAnvilChunkStorage (world): All chunks are saved
[04:41:14] [Server thread/INFO] (Minecraft) ThreadedAnvilChunkStorage (DIM-1): All chunks are saved
[04:41:14] [Server thread/INFO] (Minecraft) ThreadedAnvilChunkStorage (DIM1): All chunks are saved
[04:41:14] [Server thread/INFO] (Minecraft) ThreadedAnvilChunkStorage: All dimensions are saved
[04:41:14] [Test thread/INFO] (ichunutil_port_gametest) Config sync client gametest passed
[04:41:15] [Render thread/INFO] (Minecraft) Stopping!

BUILD SUCCESSFUL in 19s
12 actionable tasks: 1 executed, 11 up-to-date
```

---

### 3. `./gradlew :hats:runServer`

- **Result**: **PASSED** (reached `Done (1.085s)! For help, type "help"`, accepted `stop`, and exited cleanly with code `0`; zero client-class loading errors on dedicated server)
- **WARN / ERROR Line Attribution**:

| Timestamp & Thread | Level & Logger | Message | Owner |
| --- | --- | --- | --- |
| `[04:43:02] [main/ERROR]` | `(Minecraft)` | `Failed to load properties from file: server.properties` (`java.nio.file.NoSuchFileException: server.properties`) | **Vanilla Minecraft DedicatedServer** (normal first-boot behaviour in a fresh `hats/run/` directory before `server.properties` is generated). |
| `[04:43:07] [Server thread/WARN]` | `(Minecraft)` | `Can't keep up! Is the server overloaded? Running 2447ms or 48 ticks behind` | **Vanilla Minecraft DedicatedServer** (initial world creation & chunk save spike immediately after first boot). |

*(Zero `WARN` or `ERROR` lines were emitted by `ichunutil_port`, `tabula_port`, or `hats_port`.)*

- **Full Output**:
```text
> Configure project :ichunutil
Fabric Loom: 1.19.4

> Configure project :tabula
Fabric Loom: 1.19.4

> Configure project :hats
Fabric Loom: 1.19.4

> Task :tabula:exportClasspath UP-TO-DATE
> Task :hats:processResources UP-TO-DATE
> Task :tabula:processResources UP-TO-DATE
> Task :tabula:processClientResources UP-TO-DATE
> Task :tabula-format:compileJava UP-TO-DATE
> Task :tabula-format:processResources NO-SOURCE
> Task :tabula-format:classes UP-TO-DATE
> Task :hats:generateLog4jConfig
> Task :tabula-format:jar UP-TO-DATE
> Task :tabula:processIncludeJars UP-TO-DATE
> Task :ichunutil:compileJava UP-TO-DATE
> Task :ichunutil:exportClasspath UP-TO-DATE
> Task :ichunutil:processResources UP-TO-DATE
> Task :ichunutil:classes UP-TO-DATE
> Task :tabula:compileJava UP-TO-DATE
> Task :tabula:classes UP-TO-DATE
> Task :hats:compileJava UP-TO-DATE
> Task :hats:classes UP-TO-DATE
> Task :ichunutil:compileClientJava UP-TO-DATE
> Task :ichunutil:processClientResources UP-TO-DATE
> Task :tabula:compileClientJava UP-TO-DATE
> Task :ichunutil:processIncludeJars UP-TO-DATE
> Task :ichunutil:jar UP-TO-DATE
> Task :tabula:jar UP-TO-DATE
> Task :hats:generateDLIConfig
> Task :hats:configureLaunch

> Task :hats:runServer
[04:43:00] [main/INFO] (FabricLoader/GameProvider) Loading Minecraft 26.3 with Fabric Loader 0.20.1
[04:43:00] [main/INFO] (FabricLoader/Mappings) Mappings not present!
[04:43:00] [main/INFO] (FabricLoader) Loading 47 mods:
	- fabric-advancement-api-v1 1.0.1+38c7a2d55d
	- fabric-api 0.166.2+26.3
	- fabric-api-base 2.0.6+fcdff87f5d
	- fabric-api-lookup-api-v1 2.0.24+3434d6d95d
	- fabric-biome-api-v1 20.2.0+423307765d
	- fabric-block-api-v1 3.1.0+0ae6f9115d
	- fabric-block-getter-api-v2 2.0.9+3434d6d95d
	- fabric-command-api-v2 3.1.2+fcdff87f5d
	- fabric-content-registries-v0 15.0.7+74ed1ea55d
	- fabric-convention-tags-v2 4.10.5+187b64905d
	- fabric-crash-report-info-v1 1.0.7+fcdff87f5d
	- fabric-creative-tab-api-v1 5.0.22+fcdff87f5d
	- fabric-data-attachment-api-v1 2.2.35+af2d4d095d
	- fabric-data-generation-api-v1 27.4.3+187b64905d
	- fabric-debug-api-v1 1.0.5+5af7744b5d
	- fabric-dimensions-v1 5.1.20+5af7744b5d
	- fabric-entity-events-v1 6.0.4+3434d6d95d
	- fabric-events-interaction-v0 5.3.10+b9b88df45d
	- fabric-game-rule-api-v1 4.0.10+3434d6d95d
	- fabric-gametest-api-v1 4.0.36+3434d6d95d
	- fabric-item-api-v1 14.8.1+8f511c9f5d
	- fabric-lifecycle-events-v1 4.1.9+ffef5f675d
	- fabric-loot-api-v3 4.0.9+4068fd645d
	- fabric-menu-api-v1 2.0.31+ed66f0a35d
	- fabric-message-api-v1 7.1.0+3e5b46335d
	- fabric-networking-api-v1 6.4.1+c58129785d
	- fabric-object-builder-api-v1 24.1.13+e2f63d3e5d
	- fabric-particles-v1 5.0.28+3434d6d95d
	- fabric-permission-api-v1 1.0.8+fcdff87f5d
	- fabric-recipe-api-v1 10.0.12+b9b88df45d
	- fabric-registry-sync-v0 8.0.5+1ca9f6365d
	- fabric-rendering-fluids-v1 6.0.6+3434d6d95d
	- fabric-resource-conditions-api-v1 6.2.1+fd3b1d565d
	- fabric-resource-loader-v0 3.3.27+4fc5413f5d
	- fabric-resource-loader-v1 3.1.0+5af7744b5d
	- fabric-serialization-api-v1 2.0.8+bb0d41e65d
	- fabric-tag-api-v1 2.1.11+fcdff87f5d
	- fabric-transfer-api-v1 8.0.27+c8357e785d
	- fabric-transitive-access-wideners-v1 8.1.17+e2f63d3e5d
	- fabricloader 0.20.1
	- hats_port 1.0.0-alpha.1
	- ichunutil_port 1.0.0-alpha.1
	- java 25
	- minecraft 26.3
	- mixinextras 0.5.5
	- tabula_port 1.0.0-alpha.1
	   \-- ichunport_tabula-format 1.0.0-alpha.1
[04:43:00] [main/INFO] (FabricLoader/Mixin) SpongePowered MIXIN Subsystem Version=0.8.7 Source=file:/Users/s3nku/.gradle/caches/modules-2/files-2.1/net.fabricmc/sponge-mixin/0.17.5+mixin.0.8.7/cef8519a91129d0c21fa03bb9378f0e8ca810e5/sponge-mixin-0.17.5+mixin.0.8.7.jar Service=Knot/Fabric Env=SERVER
[04:43:00] [main/INFO] (FabricLoader/MixinExtras|Service) Initializing MixinExtras via com.llamalad7.mixinextras.service.MixinExtrasServiceImpl(version=0.5.5).
[04:43:02] [main/INFO] (tabula_port) hello from tabula_port
[04:43:02] [main/INFO] (hats_port) hello from hats_port
[04:43:02] [main/INFO] (ichunutil_port) Created default config file hats_port.toml
[04:43:02] [main/INFO] (ichunutil_port) hello from ichunutil_port
[04:43:02] [main/ERROR] (Minecraft) Failed to load properties from file: server.properties

java.nio.file.NoSuchFileException: server.properties
	at java.base/sun.nio.fs.UnixException.translateToIOException(UnixException.java:92)
	at java.base/sun.nio.fs.UnixException.rethrowAsIOException(UnixException.java:106)
	at java.base/sun.nio.fs.UnixException.rethrowAsIOException(UnixException.java:111)
	at java.base/sun.nio.fs.UnixFileSystemProvider.newFileChannel(UnixFileSystemProvider.java:213)
	at java.base/sun.nio.fs.UnixFileSystemProvider.newByteChannel(UnixFileSystemProvider.java:244)
	at java.base/java.nio.file.Files.newByteChannel(Files.java:357)
	at java.base/java.nio.file.Files.newByteChannel(Files.java:399)
	at java.base/java.nio.file.spi.FileSystemProvider.newInputStream(FileSystemProvider.java:371)
	at java.base/java.nio.file.Files.newInputStream(Files.java:154)
	at knot//net.minecraft.server.dedicated.Settings.loadFromFile(Settings.java:62)
	at knot//net.minecraft.server.dedicated.DedicatedServerProperties.fromFile(DedicatedServerProperties.java:156)
	at knot//net.minecraft.server.dedicated.DedicatedServerSettings.<init>(DedicatedServerSettings.java:12)
	at knot//net.minecraft.server.Main.main(Main.java:117)
	at net.fabricmc.loader.impl.game.minecraft.MinecraftGameProvider.launch(MinecraftGameProvider.java:517)
	at net.fabricmc.loader.impl.launch.knot.Knot.launch(Knot.java:72)
	at net.fabricmc.loader.impl.launch.knot.KnotServer.main(KnotServer.java:23)
	at net.fabricmc.devlaunchinjector.Main.main(Main.java:86)
[04:43:03] [main/INFO] (Minecraft) Environment: Environment[discoveryUrl=https://discovery.minecraftservices.com/minecraft/client, name=PROD]
[04:43:03] [Worker-Main-4/INFO] (Minecraft) No existing world data, creating new world
[04:43:03] [Worker-Main-4/INFO] (Minecraft) Loaded 1866 advancements
[04:43:03] [main/INFO] (BiomeModificationImpl) Applied 0 biome modifications to 0 of 67 new biomes in 434.5 μs
[04:43:03] [Server thread/INFO] (Minecraft) Starting minecraft server version 26.3
[04:43:03] [Server thread/INFO] (Minecraft) Loading properties
[04:43:03] [Server thread/INFO] (Minecraft) Default game type: SURVIVAL
[04:43:03] [Server thread/INFO] (Minecraft) Generating keypair
[04:43:03] [Server thread/INFO] (Minecraft) Starting Minecraft server on *:25565
[04:43:03] [Server thread/INFO] (Minecraft) Preparing level "world"
[04:43:03] [Server thread/INFO] (Minecraft) Selecting global world spawn...
[04:43:04] [Server thread/INFO] (Minecraft) Loading 0 persistent chunks...
[04:43:04] [Server thread/INFO] (Minecraft) Preparing spawn area: 100%
[04:43:04] [Server thread/INFO] (Minecraft) Time elapsed: 984 ms
[04:43:04] [Server thread/INFO] (Minecraft) Done (1.085s)! For help, type "help"
[04:43:04] [Server thread/INFO] (Minecraft) Saving chunks for level 'ServerLevel[world]'/minecraft:overworld
[04:43:04] [Server thread/INFO] (Minecraft) Saving chunks for level 'ServerLevel[world]'/minecraft:the_nether
[04:43:04] [Server thread/INFO] (Minecraft) Saving chunks for level 'ServerLevel[world]'/minecraft:the_end
[04:43:07] [Server thread/WARN] (Minecraft) Can't keep up! Is the server overloaded? Running 2447ms or 48 ticks behind
stop
[04:43:36] [Server thread/INFO] (Minecraft) System chat: Stopping the server
[04:43:36] [Server thread/INFO] (Minecraft) Stopping server
[04:43:36] [Server thread/INFO] (Minecraft) Saving players
[04:43:36] [Server thread/INFO] (Minecraft) Saving worlds
[04:43:36] [Server thread/INFO] (Minecraft) Saving chunks for level 'ServerLevel[world]'/minecraft:overworld
[04:43:36] [Server thread/INFO] (Minecraft) Saving chunks for level 'ServerLevel[world]'/minecraft:the_nether
[04:43:36] [Server thread/INFO] (Minecraft) Saving chunks for level 'ServerLevel[world]'/minecraft:the_end

BUILD SUCCESSFUL in 37s
21 actionable tasks: 3 executed, 18 up-to-date
```
