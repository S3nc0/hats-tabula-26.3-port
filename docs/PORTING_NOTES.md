# Porting notes

## GUI: 1.21.5 → 26.3 (verified against decompiled 26.3 sources by Opus, 2026-11-20)

| 1.21.5 | 26.3 | Where verified |
|---|---|---|
| `GuiGraphics` | **`GuiGraphicsExtractor`** (`net.minecraft.client.gui`). GUI drawing *records* render state; `GuiRenderer` draws it later. | `GuiGraphicsExtractor.java`, `gui/render/GuiRenderer.java` |
| `Renderable.render(GuiGraphics, int, int, float)` | `Renderable.extractRenderState(GuiGraphicsExtractor, int mouseX, int mouseY, float a)` | `Renderable.java:6`, `Screen.java:121` |
| `AbstractWidget.renderWidget` | `extractWidgetRenderState(GuiGraphicsExtractor, int, int, float)` (`extractRenderState` is final) | `AbstractWidget.java:56,90` |
| `graphics.drawString(font, s, x, y, col[, shadow])` | `graphics.text(font, s, x, y, col[, dropShadow])`; `centeredText(...)`; `textWithWordWrap(...)` | `GuiGraphicsExtractor.java:251-296` |
| `graphics.pose()` → `PoseStack` | `pose()` → **`org.joml.Matrix3x2fStack`** (2D only: `pushMatrix/popMatrix/translate(x,y)/scale(x,y)/rotate(rad)`) | `:145` |
| `RenderSystem.enableScissor/disableScissor` | `graphics.enableScissor(x0,y0,x1,y1)` / `disableScissor()` (a stack, GUI coordinates) | `:157-162` |
| `RenderSystem.setShaderColor(r,g,b,a)` | **gone.** Pass ARGB colours to each call (`fill`, `blit(..., int color)`, `text`). Alpha 0 means invisible: always set alpha. | |
| `fill`, `fillGradient`, `hLine`/`vLine` | `fill(x0,y0,x1,y1,col)`, `fillGradient(...)`, `horizontalLine(x0,x1,y,col)`, `verticalLine(x,y0,y1,col)`, `outline(x,y,w,h,col)` | `:170-218` |
| `blit(RenderType::guiTextured, ...)` | `blit(RenderPipeline, Identifier, ...)` overloads and `blitSprite(RenderPipeline, Identifier, x,y,w,h)`. Pipelines: `RenderPipelines.GUI_TEXTURED` etc. | `:315-486` |
| `renderTooltip` | `setTooltipForNextFrame(font, component, x, y)` and overloads | `:1068+` |
| GLFW cursors (`glfwCreateStandardCursor`/`glfwSetCursor`) | `graphics.requestCursor(CursorType)` with `com.mojang.blaze3d.platform.cursor.CursorTypes.{ARROW,IBEAM,CROSSHAIR,POINTING_HAND,RESIZE_NS,RESIZE_EW,RESIZE_ALL}` | `:129`, `CursorTypes.java` |
| `mouseClicked(double,double,int)` | `mouseClicked(MouseButtonEvent event, boolean doubleClick)`; `event.x()/y()/button()/modifiers()` | `GuiEventListener.java:18`, `input/MouseButtonEvent.java` |
| `mouseReleased(double,double,int)` | `mouseReleased(MouseButtonEvent)` | `:22` |
| `mouseDragged(double,double,int,double,double)` | `mouseDragged(MouseButtonEvent, double dx, double dy)` | `:26` |
| `mouseScrolled(double,double,double,double)` | unchanged signature | `:30` |
| `keyPressed(int,int,int)` / `keyReleased` | `keyPressed(KeyEvent)` / `keyReleased(KeyEvent)`; `KeyEvent(int key, int keycode, int modifiers)` | `:34-38`, `input/KeyEvent.java` |
| `charTyped(char,int)` | `charTyped(CharacterEvent)`; `codepoint()`, `codepointAsString()` | `:42` |
| `GLFW_KEY_ENTER`, arrows, ESC… | **Use `InputWithModifiers` helpers**: `isConfirmation()` (Enter/keypad Enter), `isSelection()`, `isEscape()`, `isUp/Down/Left/Right()`, `isCycleFocus()`. Otherwise `InputConstants.KEY_*` (SDL3 scancodes; e.g. `KEY_A = 4`). | `input/InputWithModifiers.java` |
| `GLFW_MOUSE_BUTTON_LEFT/RIGHT/MIDDLE` (0/1/2) | `InputConstants.MOUSE_BUTTON_LEFT/MIDDLE/RIGHT` = **1/2/3**. Never write the numbers. | `InputConstants.java:145-147` |
| `MultiBufferSource`, `RenderType` | **gone** from `net.minecraft.client.renderer`. World rendering uses the submit/extract model; see the render notes when written (Phase 4). | compile errors 2026-11-20 |

### Text focus (SDL3), the vanilla pattern to copy
`EditBox.setFocused(boolean)` calls `Minecraft.getInstance().onTextInputFocusChange(this, focused)` when editable, and `setEditable` re-reports it while focused (`EditBox.java:530-551`). BNS `ElementTextField` wraps a vanilla `EditBox`, so it inherits this, **as long as every way of losing focus reaches `EditBox.setFocused(false)`**, including the window closing, the workspace being removed (`Screen.removed()`), and focus moving to another element.

### Build note
`-Xlint:all -Werror` fails as soon as code touches JOML (`[classfile] RuntimeVisibleTypeAnnotations ... ignored in version 46.0 class files`). That is a third-party jar artefact, so disable just that lint: `-Xlint:all,-classfile`.

### Runtime findings from the BNS client gametest (2026-11-20)
These compiled cleanly and only failed in-game. Check for them in every GUI port (Hats, Tabula).
- **Raw mouse-button numbers.** `button == 0` (left) / `button == 1` (right) compile but are wrong under SDL3 (left = 1, right = 3), so every BNS left click was ignored. Fixed in `Window`, `ElementClickable`, `ElementList`. Grep for `button == [0-9]` after each mechanical pass.
- **Text with no alpha byte is skipped.** `GuiGraphicsExtractor.text` returns early when `ARGB.alpha(color) == 0` (`GuiGraphicsExtractor.java:266`). The original passed plain RGB (`0xffffff`, `Theme.getAsHex`), so all BNS labels were invisible. Use `RenderHelper.textColour(rgb)` (adds 0xFF alpha only when the alpha byte is 0).

### In-game GUI test
`scripts/client-gametest.sh` runs Fabric client gametests (`fabric-client-gametest-api-v1`; Loom `fabricApi.configureTests`, source set `ichunutil/src/gametest`). `BnsClientGameTest` opens `WorkspaceBnsDemo` and drives it with simulated SDL input: click, type, backspace, validator, checkbox, wheel scroll, list selection, popup, Escape, plus SDL text-input start/stop checks. Screenshots: `ichunutil/build/run/clientGameTest/screenshots/`. It needs a display, so it is not in `ci.sh`.
- **Config editor (WorkspaceConfigs) verified in-game** by `ConfigEditorClientGameTest`: open, edit a number, pick a theme from the dropdown, close; the TOML file, the config fields and `BnsSettings` all update. 22/22 checks across both gametests, no WARN/ERROR from our mods.
- **Original bug fixed:** choosing a theme in the config editor never reached the file (`ViewValues#save` only writes when a text/number/toggle control changed). `ConfigClient`'s theme override now calls `save()`.
- `ResourceHelper` (client) is ported for themes only. Bundled themes are copied from a fixed list, not unzipped by entry name (the original `themes.zip` extraction had no zip-slip check). Theme names from config are rejected if they contain `/`, `\` or `..`. Malformed theme JSON is a WARN, and the current theme stays.
- The config editor has no menu entry yet (the original used ModMenu). Wiring it to an entry point is Phase 5 (HAT-15).

## Hats: texture lifetime and hardening (Phase 7, 2026-11-20)

- `HatModelCache` owns every hat texture it registers (`hats_port:dynamic/...`): base textures per baked hat and HSB
  variants (LRU). All releases go through one helper that keeps `liveTextures()`, so tests can count them.
- 1.16 dropped its hat cache on world unload. Fabric's `ClientPlayConnectionEvents.DISCONNECT` fires on the render thread
  while `Minecraft.level` is still set, so a clear there ran at once and the next frame baked the visible hats again,
  keeping their textures alive on the title screen. The cache now clears on `ClientTickEvents.END_CLIENT_TICK` once
  `client.level` is null.
- F3+T does not touch our `DynamicTexture`s (TextureManager only reloads `ReloadableTexture`s), so a resource reload
  keeps the cache; a hat reload (`/hats reload`) bumps the snapshot generation and the cache rebuilds.
- `HardeningClientGameTest` (one run on this Mac, 854x480, 100 zombies, 20 different hats):
  median frame 3.5 ms without hats, 6.9 ms with; max 17-18 ms in both, i.e. no spike caused by hats. Five F3+T + hat
  reloads: 20 textures every time, TextureManager count equal; 0 after leaving the world. Numbers vary per machine; the
  test only fails on gross regressions (3x median, 6x-median spikes).

## Tabula editor (Phase 6, 2026-11-20)

- **Viewport is orthographic** (screen = centre + pan + zoom · R · (model − target), R = pitch then yaw). 1.16 used a
  perspective camera. 26.3 draws GUI 3D through `PictureInPictureRenderer`, which sets an orthographic projection; an
  orthographic view also keeps picking exact (one ray per pixel, nearer = smaller t). Orbit, pan and zoom behave as in 1.16.
- **Added a move gizmo** (X/Y/Z handles, ¼-pixel snapping) for the selected part or box. 1.16 moved things only through
  number fields; those still work.
- The viewport is not a BNS window: it is drawn as the workspace background, and panels are normal docked windows, so
  the viewport never steals clicks from panels or the toolbar.
- Every change goes through `EditorSession.edit` into an immutable project with snapshot undo (limit 1000); drags and
  typing in one field merge into one step.
- Files go through an in-game browser over `tabula/projects/` and `tabula/textures/` (no native dialogs; SDL3 and macOS
  make TinyFD/AWT unreliable). Saves write a temp file and move it into place.
- Export to Hats: Tabula does not depend on Hats. It writes `config/hats/<name>.tbl` and runs every
  `tabula_port:hats_exported` entrypoint (`Runnable`); Hats registers `TabulaExportListener`, which reloads hats and clears
  its model cache.
- Not ported (FEATURES "Later"): UV dragging on the texture sheet, vanilla model import, Techne/legacy import, Java/JSON
  export, head/hand info exporter, the in-world display block, multiplayer sessions.
