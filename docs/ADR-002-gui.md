# ADR-002: GUI framework

Status: **Accepted** (2026-11-20)

## Decision
Port iChunUtil **1.21.5's BNS GUI** (`client/gui/bns/**`: windows, views, elements, constraints, context menus) to 26.3, and build both the Hats GUI and the Tabula editor on it.

## Why
- Tabula's whole editor (docked windows, trees, numeric fields, colour pickers) is written against BNS. Rewriting it on vanilla screens would be a redesign, not a port.
- The 1.21.5 branch already moved BNS to `GuiGraphics` and modern rendering, so the 1.21.5 → 26.3 jump is small.

## Rules for the port
1. **One text-input base class.** Every BNS text field (`ElementTextField` and subclasses: number fields, search boxes) goes through one base class that calls the 26.3 text-input focus hook on every focus gain/loss, including when focus moves because a window closes or a click lands elsewhere. A unit-level check: grep for any text widget that doesn't extend it is a review blocker.
2. **No GLFW.** Keys and buttons come only from `InputConstants` / vanilla key-event objects. No numeric literals for keys or buttons.
3. Rendering inside BNS uses only `GuiGraphicsExtractor` (26.3’s replacement for GuiGraphics; see PORTING_NOTES.md) calls that vanilla screens also use. No `RenderSystem` state juggling.
4. Scissor/clipping goes through the `GuiGraphics` scissor stack only.
5. The layout must work at GUI scales 1–4 and in an 854×480 window (Gate 5).
