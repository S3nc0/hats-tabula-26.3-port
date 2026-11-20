# ADR-011: Cobble M3 look for the UI kit

Status: accepted (2026-11-21). Amends ADR-010 (structure, components, accessibility and tests stay; the look changes).

## Context
The human chose their design system **Cobble M3** (a claude.ai design-system artifact) for the redesigned Hats and
Tabula menus. Its rule is "vanilla first, M3 second": M3 decides what a thing is and how important it is, vanilla decides
how it looks. ADR-010's flat, rounded dark/light look does not fit, so the kit is re-themed without changing its API.

## Decision
- **Themes:** `classic` (vanilla container gray `#C6C6C6`, title gray `#404040`; the new default) and `dark`. `light`
  stays as an alias of `classic` so existing configs keep working. Role tokens switch per theme; widget colours
  (buttons, fields, tooltips, toasts, xp, the 16 chat colours) are fixed in `Cobble` and never change.
- **Shape and depth:** no rounded corners (the `radius` arguments are ignored); panels are raised (1px outline with the
  corner notched, light top-left and dark bottom-right bevel); slots, previews and wells are sunken.
- **Widgets draw with vanilla sprites** so resource packs restyle them: `widget/button*` (stone button), the slider,
  text field, tab and scroller sprites. The green primary and red danger buttons are our own 9-slice sprites
  (`ichunutil_port:widget/button_primary*`, `button_danger*`), recoloured from vanilla's button.
- **States:** hover and keyboard focus are one state (white border, label `#FFFFA0`); press has no visual (vanilla
  plays the click); disabled is the vanilla disabled sprite with a `#A0A0A0` label and no shadow.
- **Mapping of ADR-010 components:** TextButton PRIMARY/SECONDARY/DANGER/GHOST = filled / stone / danger / text link
  (one PRIMARY per screen, DANGER only on confirm screens); Toggle = CycleButton ("Option: ON"); Slider = vanilla
  slider; Dropdown = stone "Option: Value" button with a list popup; Tabs = vanilla tab bar; Card / grid cells = item
  slots; list rows = vanilla world list rows; ConfirmDialog = a full screen over the dimmed background (confirm left,
  Cancel right); UiToast = vanilla toast colours; new `Progress` = the experience bar.
- **Controls are 20 px tall** (`CONTROL_HEIGHT`, Cobble `size-button-h`), up from 18.
- **Motion:** animations are off by default (`uiAnimations=false`); vanilla screens change on the next frame.
- **Background:** UiScreen draws only vanilla's own background (blurred, dimmed world or panorama), which is what
  Cobble's `backdrop` stands for; text drawn straight on it is white with the drop shadow.

## Deviations from Cobble M3 (deliberate)
- Classic `textSecondary`/`textMuted` are `#484848`, not `#525252`: the kit also draws secondary text on
  `surfaceRaised` (`#B8B8B8`), where `#525252` is 3.9:1; `#484848` passes 4.5:1 on both grays.
- Rarity colours: vanilla's (common white, uncommon yellow, rare aqua, epic light purple) plus legendary gold in Dark;
  in Classic they are darkened to pass 4.5:1 on the panel gray (`#404040`, `#5C5300`, `#005757`, `#7D1D7D`,
  `#8A4000`). Uncommon and legendary are close in lightness there, so tier chips always carry the tier name too.
- The focus ring contrast rule is measured on the stone button face and the slot fill (white on `#6F6F6F` is 5.0:1,
  on `#8B8B8B` 3.4:1), not on the panel gray, because Cobble puts the white border on those controls.

## Verification
`UiTokensTest` (both themes' contrast rules, the alias, old theme files parse), and `UiKitClientGameTest` re-run on
Classic and Dark at GUI scale 1-4 and 854x480; screenshots in `docs/screenshots/ui-kit/`.
