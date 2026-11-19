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
