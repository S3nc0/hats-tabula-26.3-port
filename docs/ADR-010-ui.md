# ADR-010: Modern UI for Hats and Tabula

> **Look superseded by [ADR-011](ADR-011-cobble-m3.md) (Cobble M3).** Structure, components, accessibility and
> tests below still apply; colours, shapes and widget drawing follow ADR-011.

Status: **Accepted** (2026-11-21). Supersedes ADR-002 for every *new* screen. BNS stays for the iChunUtil config editor and
until each old screen is replaced.

## Decision
Build a small UI kit in iChunUtil, package `ichunport.ichunutil.client.gui.ui`, on **vanilla 26.3 widgets**, and rebuild
the Hats menu and the Tabula editor on it.

- Every control extends `AbstractWidget` (or `AbstractContainerWidget` / `AbstractScrollArea` for containers). Focus,
  hover, tab order (`TabOrderedElement`, `FocusNavigationEvent`), narration (`updateWidgetNarration`) and tooltips
  (`Tooltip`, `WidgetTooltipHolder`) come from vanilla and work the same way as in vanilla screens.
- Screens extend `Screen`, place widgets with vanilla layouts (`LinearLayout`, `GridLayout`, `FrameLayout`) plus our
  `UiLayout` helpers for sidebars/panels, and recompute layout in `init()`/`repositionElements()` on every resize.
- Drawing uses only `GuiGraphicsExtractor` (`fill`, `outline`, `text`, `blitSprite` with a tint colour, `enableScissor`,
  `nextStratum`, `setTooltipForNextFrame`) and, for 3D, `PictureInPictureRenderer` (already used by `HatPreview` and the
  Tabula viewport).
- No 1.16 GUI code or ideas are imported. BNS classes are not used by the new screens.

### Why not keep BNS
BNS draws its own focus, tab order and tooltips, has no narration, and its look is the 1.16 one. Vanilla widgets give
keyboard navigation, narration and SDL3 text input (via `EditBox`) for free and match how 26.3 screens behave.

## Design tokens
Stored as JSON in iChunUtil's theme folder: `ichunutil/src/client/resources/ichunutil_port/themes/ui/dark.json` (default)
and `light.json`, loaded into an immutable `UiTokens` record by `UiTheme`. Screens and components read colours only from
`UiTheme.tokens()`; a hex literal in a screen is a review blocker. Users can drop more themes into
`config/ichunutil/themes/ui/`. The active theme is an iChunUtil client config option (`uiTheme`, default `dark`).

### Spacing (GUI px, multiples of 4)
`xs 4` · `sm 8` · `md 12` · `lg 16` · `xl 24` · `xxl 32`. Inside a control (text ↔ border) the padding is `xs`. Between
controls it is `sm`, between panels `sm`, and the screen margin is `sm`.

### Corner radius
`0` (flush panels docked to an edge), `2` (controls, chips, cards), `3` (panels, modals). Corners are pixel steps drawn
from white **nine-slice GUI sprites** (`assets/ichunutil_port/textures/gui/sprites/ui/*.png` + `.mcmeta`
`nine_slice`) tinted with the token colour through `blitSprite(..., color)`. Fills are not anti-aliased: this is a
pixel-art UI.

### Colours (ARGB)
| Token | Dark | Light | Use |
|---|---|---|---|
| `background` | `FF141519` | `FFE9EBEF` | screen behind panels (drawn over the blurred world/panorama) |
| `surface` | `FF1E2026` | `FFF7F8FA` | panels, sidebars |
| `surfaceRaised` | `FF272A31` | `FFFFFFFF` | cards, inputs, menus, modals |
| `surfaceHover` | `FF31353E` | `FFEEF1F6` | hovered card/row/button |
| `surfacePressed` | `FF3A3F4A` | `FFE1E6EE` | pressed / selected row |
| `border` | `FF363A44` | `FFD3D8E0` | 1px separators, card edges |
| `textPrimary` | `FFF2F3F5` | `FF1B1D22` | titles, values |
| `textSecondary` | `FFB4B9C4` | `FF4F5663` | labels, descriptions |
| `textMuted` | `FF7C8290` | `FF808897` | hints, placeholders |
| `accent` | `FF5B9CFF` | `FF2F6FE0` | primary buttons, sliders, selection, links |
| `accentText` | `FF0D1420` | `FFFFFFFF` | text on `accent` |
| `focusRing` | `FFFFD45B` | `FFC27C00` | keyboard focus outline (only shown after keyboard navigation, as vanilla does) |
| `danger` | `FFFF6B6B` | `FFD13B3B` | delete, errors |
| `success` | `FF5BD68A` | `FF1E9E55` | saved, owned |
| `disabledFill` | `FF23252B` | `FFE4E7EC` | disabled control fill |
| `disabledText` | `FF5A5F6B` | `FFA9AFBA` | disabled text |
| `scrim` | `B0000000` | `80000000` | behind modals |

Rarity colours, one per real tier in `EnumRarity`, close to the vanilla `ChatFormatting` colours the tiers already use.
They are per theme: the bright dark-theme set only reaches 1.5–3.0:1 on the light surfaces, so the light theme uses darker
shades of the same hues (found by `UiTokensTest`, 2026-11-21):

| Tier | Dark | Light |
|---|---|---|
| `rarityCommon` | `FFC8CCD4` | `FF5E6573` |
| `rarityUncommon` | `FF55D16E` | `FF1F8A3B` |
| `rarityRare` | `FF4F8DFF` | `FF2462D6` |
| `rarityEpic` | `FFC86BFF` | `FF9A3FD1` |
| `rarityLegendary` | `FFFFB23F` | `FFB06A00` |
A tier chip is the rarity colour at 25 % alpha as fill, a 1px rarity-colour border and the tier name in the rarity colour.

**States:** hover = `surfaceHover`; pressed = `surfacePressed`; disabled = `disabledFill` + `disabledText` and no hover;
focus = a 1px `focusRing` outline 1px outside the control, drawn above everything in that control.

**Contrast:** `textPrimary` and `textSecondary` on `surface`/`surfaceRaised` must be ≥ 4.5:1 in both themes, and the
rarity colours ≥ 3:1. `UiTokensTest` checks this.

## Typography
Vanilla font only (`Minecraft.font`, 9 px line, 8 px glyphs). Every string is a lang key (`Component.translatable`); a
literal user-facing string is a review blocker (hat names come from hat data and are the only exception).

| Role | Size | Weight | Colour | Shadow |
|---|---|---|---|---|
| `title` (screen/panel header) | 1× | bold (`Style.withBold`) | `textPrimary` | no |
| `heading` (detail panel hat name) | 1.5× via `pose().scale` on the text only, snapped to whole pixels | bold | rarity or `textPrimary` | no |
| `body` | 1× | regular | `textPrimary` | no |
| `label` | 1× | regular | `textSecondary` | no |
| `caption` / hint | 1× | regular | `textMuted` | no |
| text over a 3D preview or image | 1× | regular | `textPrimary` | yes (vanilla drop shadow) |

Line height 9, gap between lines 2. Text never draws outside its box: single-line text truncates with "…"
(`Font.plainSubstrByWidth` + ellipsis) and the full text goes in a tooltip; multi-line text wraps with `Font.split` and
the container grows or scrolls.

## Components
All in `ichunport.ichunutil.client.gui.ui.widget` unless noted. Each one: reads tokens only, has hover/press/disabled/focus
states, narrates its role + label + value, works with mouse and keyboard, and has a JUnit or gametest check.

| Component | Built on | Notes |
|---|---|---|
| `Panel` | `AbstractContainerWidget` | surface + optional title bar; radius 3 (0 when docked) |
| `Card` | `AbstractWidget` | selectable tile; Enter/Space activates; used by the hat grid |
| `TextButton` | `AbstractButton` | variants `primary` (accent), `secondary` (surfaceRaised + border), `ghost`, `danger` |
| `IconButton` | `AbstractButton` | 16×16 GUI sprite icon, required tooltip + narration label |
| `Toggle` | `AbstractButton` | switch look; narrates on/off |
| `Slider` | `AbstractSliderButton` | arrow keys step, Shift = ×10, Home/End |
| `TextField` | `EditBox` | **the only text input**. Uses `EditBox` so SDL3 text input/IME follows focus the vanilla way; styled by tokens; placeholder hint; `onCommit` for Enter / focus loss. Number variant `NumberField` parses math (`2*8`, `-4+1.5`) and supports drag-to-scrub on its label |
| `SearchBox` | `TextField` | search icon, clear button, live `onChange` with 100 ms debounce |
| `Dropdown` | `AbstractButton` + popup `ScrollList` | arrows/Enter/Esc; popup drawn on a higher stratum |
| `Tabs` | `AbstractContainerWidget` | arrows switch tabs, like vanilla `TabNavigationBar` |
| `ScrollList` | `AbstractContainerWidget` | scissor clip, smooth scroll (lerp ≤ 150 ms), token scrollbar, **virtualised rows**: only visible rows are created/updated and drawn |
| `Grid` | `ScrollList` | virtualised cells, arrow-key cell navigation, Page Up/Down, Home/End |
| `Tooltip` | vanilla `Tooltip` | delay 400 ms; used for truncation and icon buttons |
| `Toast` | vanilla `Toast` via `ToastManager` | token-styled, 3 s |
| `Modal` / `ConfirmDialog` | `Screen` drawn over the parent | scrim, focus trapped, Esc = cancel, Enter = default action |
| `ColorPicker` | `AbstractContainerWidget` | HSB square + hue strip + alpha strip + hex `TextField`; every part keyboard-adjustable |
| `ModelPreview` | `AbstractWidget` + `PictureInPictureRenderer` | 3D viewport: drag to rotate, wheel to zoom, auto-rotate toggle, arrow keys rotate when focused; renders an entity (the player's own model) or a raw model |

## Motion
`UiAnim` (one helper): hover/press fades, panel slide-in, scroll easing, toast slide. Duration ≤ 150 ms, ease-out cubic,
driven by `Util.getMillis()` so it is frame-rate independent. Config `uiAnimations` (iChunUtil client, default on): when off
every animation jumps to its end value. Nothing important is shown only through motion.

## Accessibility and robustness
- Keyboard: Tab/Shift-Tab through every control in reading order (tab order groups per panel), arrows inside grids, lists,
  tabs, sliders and the outliner, Enter/Space to activate, Esc closes the top modal, then the screen. The focus ring is
  always visible on the keyboard-focused control.
- Narration: every control narrates role, label, value and state (selected, disabled, n of m in grids).
- Sizes: works at GUI scale 1–4 and in an 854×480 window. Note: Minecraft caps the scale so the screen is at least 320×240
  GUI px (`Window.calculateScale`), so 854×480 allows at most scale 2; scales 3 and 4 are tested in a 1920×1080 window
  (640×360 and 480×270 GUI px). **The layouts must fit 320×240 GUI px**: below ~420 px wide the side panels collapse into
  tabs/drawers.
- Long text truncates with "…" and a tooltip; nothing overlaps or clips. Reviewers check every gate screenshot for this.

## Text input (SDL3) rule
Only `TextField` (an `EditBox`) accepts typed text. The UI gate checks, for every text field: typing works after a click
and after reaching it with Tab, and editor shortcuts don't fire while it is focused.

## 3D previews and performance
- `ModelPreview` uses one PIP state per visible preview. The hat grid shows only visible cards (virtualised). Baked hat
  geometry and textures come from `HatModelCache` (already bounded and leak-tested).
- Gate: 500+ hats in the grid, scroll top to bottom: median frame time with the grid open ≤ 2× the median with the
  old screen closed, no frame over 50 ms after warm-up (measured by a gametest like `HardeningClientGameTest`). If many
  PIPs per frame are too slow, cards fall back to cached thumbnail textures rendered once per hat (decided by Opus from
  the measurement, recorded here).

## Server authority
The UI never changes inventories locally. Every action sends the existing validated packets
(`ClientHatHandler` requests) and the screen updates from the synced state.

## Files and tests
- Kit: `ichunutil/src/client/java/ichunport/ichunutil/client/gui/ui/**`; tokens JSON as above; sprites under
  `ichunutil/src/client/resources/assets/ichunutil_port/textures/gui/sprites/ui/`.
- `UiTokensTest` (JUnit): both theme files load, every token present, contrast rules hold.
- `UiKitClientGameTest` (iChunUtil gametest): a demo screen with every component; keyboard walk, text input after click
  and after Tab, scales 1–4, 854×480, dark and light screenshots into `docs/screenshots/ui-kit/`.
- Every 26.3 symbol the kit uses goes into `docs/API_NOTES.md` with its source line.

## As built (Opus, 2026-11-21)
The kit is in `ichunutil/src/client/java/ichunport/ichunutil/client/gui/ui/`. Differences from the plan above, and why:

- **Corners are stepped with `fill`, not nine-slice sprites.** `UiDraw.rect/border/box` step the corners pixel by pixel
  (radius 2 or 3). Same pixel-art result, no textures, and any token colour works with no tinting.
- **Icons are `UiIcon` 8×8 bitmaps drawn with `fill`**, so they follow the theme colours.
- **`Panel` is a `Renderable` (decoration), not a container.** Its controls stay ordinary screen children, so focus
  and Tab order are pure vanilla. `Panel.content()` gives the padded rectangle for layout.
- **`Grid` and `ScrollList` are one class, `VirtualGrid<T>`** (`grid(...)` / `list(...)`). Items are data drawn by a
  `CellRenderer`, not widgets, so only the visible rows cost anything. `Card` is that renderer's look
  (`Card.draw`); the grid owns selection, Enter/Space and narration.
- **`Modal` is `OverlayScreen`** (the vanilla `FriendsOverlayScreen` pattern). `ConfirmDialog` and the `Dropdown`
  popup extend it.
- **`UiScreen`** is the base for kit screens. It draws the `background` token and clears focus on a click on empty
  space; vanilla keeps the text field focused, which would leave SDL3 text input on and block shortcuts.
- **Light theme rarity colours** are darker shades (see the colour table): the shared set failed 3:1 on light surfaces.
- **`NumberField` scrubbing** is on a separate `ScrubLabel`, which is not a Tab stop. Keyboard users press Up/Down in
  the field (Shift: ×10).

Gate (`UiKitClientGameTest`, passed 2026-11-21):
- Tab reaches all 17 controls on the Controls page in reading order.
- SDL3 text input starts after a click and after Tab, and ends on an empty click.
- `2*8` commits 16.
- End on the 500-item grid draws one screenful.
- Esc closes the dialog.
- No widget leaves the screen at GUI scale 1–4 (1920×1080) or at 854×480, in dark and light.
- Screenshots: `docs/screenshots/ui-kit/`.
