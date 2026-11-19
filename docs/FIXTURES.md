# Tabula `.tbl` Fixtures and Container Format Specification

This document details the test fixtures installed in `tabula-format/src/test/resources/fixtures/` and provides a complete architectural specification of the Tabula `.tbl` container format, its JSON schemas across format versions, and its hat-pack metadata conventions.

---

## 1. Test Fixtures Catalog

A total of 26 representative `.tbl` files have been curated and placed under `tabula-format/src/test/resources/fixtures/`. These include:
- **3 loose `.tbl` files** from original mod resources (`HatTemplate.tbl`, `ModelHatLauncher.tbl`, `PlayerGhost.tbl`).
- **23 `.tbl` files sampled from `hats.zip`**, covering edge cases (0 cubes, 1 cube, 69 cubes, 2048x1024 HD texture on 64x32 UV space), accessory hierarchies (single-level, multi-level parentage, part hiding, layer assignments), contributor hats with UUIDs, rarity pools, and anomalous metadata.

| Relative Path | Origin | Format Version | Parts / Cubes | Boxes | Texture Present & Resolution | Hat-Pack / Model Metadata Paths & Notes | File Size (Bytes) |
|---|---|:---:|:---:|:---:|:---:|---|:---:|
| `HatTemplate.tbl` | Loose (`hats-1.16/resources`) | 5 | 1 | 1 | Yes (64x32) | None (Default base template by iChun) | 1,714 |
| `ModelHatLauncher.tbl` | Loose (`hats-1.16/assets`) | 5 | 10 | 10 | Yes (64x32) | None (Gun model for Hat Launcher item) | 5,990 |
| `PlayerGhost.tbl` | Loose (`tabula-1.16/resources`) | 5 | 6 | 6 | Yes (64x64) | `suspected-origin-entity:net.minecraft.entity.player.PlayerEntity` | 3,185 |
| `The Lever/No Lever Here.tbl` | `hats.zip` | 5 | 0 | 0 | Yes (64x32) | `hats-accessory:The Lever`<br>`hats-accessory-hide-parent-part:Top Lever Base`<br>`hats-accessory-hide-parent-part:Top Lever`<br>`hats-accessory-layer:top` | 1,099 |
| `Brain/Brain.tbl` | `hats.zip` | 5 | 1 | 1 | Yes (64x32) | None (Minimal single-cube base hat) | 1,401 |
| `Bowler Hat/Cake Hat.tbl` | `hats.zip` | 5 | 1 | 1 | Yes (64x32) | `hats-accessory:Bowler Hat` | 1,480 |
| `Bowler Hat/Bowler Hat.tbl` | `hats.zip` | 5 | 2 | 2 | Yes (64x32) | None (Base hat for `Cake Hat`) | 1,545 |
| `PetRock/PetRock.tbl` | `hats.zip` | 5 | 1 | 1 | Yes (64x32) | None (Base hat for multi-accessory family) | 1,838 |
| `PetRock/Creeper.tbl` | `hats.zip` | 5 | 6 | 6 | Yes (64x32) | `hats-accessory:PetRock`<br>`hats-accessory-layer:top` | 2,280 |
| `PetRock/Santa Hat.tbl` | `hats.zip` | 5 | 7 | 7 | Yes (64x32) | `hats-accessory:PetRock`<br>`hats-accessory-layer:top` | 1,964 |
| `Contributors/(C) creeperdude12321.tbl` | `hats.zip` | 5 | 1 | 1 | Yes (64x32) | `hats-contributor-uuid:b1478e23-3b73-442e-90fb-998245f895ae`<br>`hats-rarity:legendary`<br>`hats-pool:contributors` | 2,135 |
| `Pistontop/Top Hat.tbl` | `hats.zip` | 5 | 2 | 2 | Yes (128x64 PNG / 64x32 UV) | `hats-accessory:Pistontop`<br>`hats-accessory-parent:Extended Piston` | 2,721 |
| `Portal Hat/Looping Portals/Dropping Companion Cube.tbl` | `hats.zip` | 5 | 1 | 1 | Yes (128x64) | `hats-accessory:Portal Hat`<br>`hats-accessory-parent:Looping Portals` | 1,734 |
| `Abraham Lincoln Hat/Abraham Lincoln Hat.tbl` | `hats.zip` | 5 | 22 | 22 | Yes (64x32) | None (Base hat) | 2,012 |
| `Abraham Lincoln Hat/Beard.tbl` | `hats.zip` | 5 | 9 | 9 | Yes (64x32) | `hats-accessory:Abraham Lincoln Hat` | 1,355 |
| `Pickaxe in Head/Pickaxe in Head.tbl` | `hats.zip` | 5 | 19 | 19 | Yes (64x32) | None (Base hat) | 2,727 |
| `Pickaxe in Head/Blood Splatter.tbl` | `hats.zip` | 5 | 11 | 11 | Yes (64x32) | `hats-accessory:Pickaxe in Head` | 2,365 |
| `Blame The Community.tbl` | `hats.zip` | 5 | 11 | 11 | Yes (64x32) | `Hats:{"isMiniMe":true}` (Anomalous legacy JSON-in-note) | 2,093 |
| `Crown.tbl` | `hats.zip` | 5 | 17 | 17 | Yes (64x32) | None (Classic multi-part base hat) | 1,504 |
| `Sombrero.tbl` | `hats.zip` | 5 | 19 | 19 | Yes (64x32) | None (Wide brim geometry) | 2,075 |
| `Ushanka.tbl` | `hats.zip` | 5 | 16 | 16 | Yes (64x32) | None (Ear flap geometry) | 2,654 |
| `Contributors/(C) TheMattaBase.tbl` | `hats.zip` | 5 | 31 | 31 | Yes (512x256 PNG / 256x128 UV) | `hats-contributor-uuid:44ba40ef-fd8a-446f-834b-5aea42119c92`<br>`hats-contributor-mini-me:true`<br>`hats-rarity:legendary`<br>`hats-pool:contributors` | 19,382 |
| `Googly Eyes.tbl` | `hats.zip` | 5 | 36 | 36 | Yes (64x32) | None (Complex eye geometry) | 2,303 |
| `Contributors/(C) Blkdragon112.tbl` | `hats.zip` | 5 | 49 | 49 | Yes (128x128) | `hats-contributor-uuid:b6e45827-c8eb-4c01-8b70-6cc3fe36d642`<br>`hats-rarity:legendary`<br>`hats-pool:contributors` | 10,201 |
| `Lego Hat.tbl` | `hats.zip` | 5 | 69 | 69 | Yes (64x32) | None (Extreme part count: 69 cubes) | 3,895 |
| `PlumBob.tbl` | `hats.zip` | 5 | 12 | 12 | Yes (2048x1024 PNG / 64x32 UV) | None (HD texture example: 32x integer scale over 64x32 UV space, plus `dimZ: 0.0` planar boxes) | 17,812 |

> [!NOTE] Complete Hat Pack Survey (All 488 Models in `hats.zip`)
> A full programmatic scan of all 488 `.tbl` models in `hats.zip` verified:
> - **100% of models are `projVersion: 5`**: Every entry adheres to the modern schema and parses cleanly with zero corrupt files.
> - **Complexity Metrics**: Maximum part count is **69** (`Lego Hat.tbl`), maximum nesting hierarchy depth is **4 levels**, maximum JSON UV `texWidth`/`texHeight` dimension is **457 pixels** (confirming that texture dimensions in the wild are **not always powers of two**), and maximum PNG `IHDR` pixel resolution is **2048x1024** (`PlumBob.tbl`, a 32x HD texture mapped onto a 64x32 UV space).
> - **No Legacy v1–v4 Fixtures in Pack**: Because all distributed assets are already version 5, no legacy format models exist in the official hat pack. Consequently, `TAB-08` (Legacy Project Importer) currently has no historical test fixtures; synthetic or external v1–v4 models must be sourced if legacy import is ported.
> - **Phase 3 Test Recommendation**: During Phase 3 (`tabula-format`), the test suite should round-trip **all 488 `.tbl` models directly from `hats.zip` in-memory** (read → write → verify exact model equivalence), rather than testing only the 26 isolated fixture files.

---

## 2. The `.tbl` Container Format

### 2.1 File Container Structure
A `.tbl` file is a standard ZIP archive (PKZip 2.0 format, magic bytes `PK\x03\x04`).

Entries inside the archive:
1. `model.json` (Required): UTF-8 encoded JSON text containing model metadata, texture dimensions, scale, and the part/cube hierarchy.
2. `texture.png` (Optional in Tabula editor, but present in 100% of standard hat pack models): Standard 8-bit PNG image texture referenced by UV coordinates.
3. Legacy Techne / Tabula variants: In legacy archives (Tabula v1–v4 or converted Techne archives), `model.xml` or Techne JSON may be present instead of or alongside `model.json`.

Round-trip (`TblReader` → `TblWriter`) is lossless for `model.json` and `texture.png` only; any other unexpected ZIP entries are dropped with a warning.

---

## 3. JSON Schema Specification

Based on the original source implementation in `me.ichun.mods.ichunutil.common.module.tabula.project.Project` and `ImporterTabula.java`:

### 3.1 Modern Tabula Format (`projVersion: 5`)

#### Root Object (`Project`)
| Field | Type | Description |
|---|---|---|
| `projVersion` | `int` | Must be `5`. Identifies modern Tabula schema. |
| `name` | `string` | Display name of the model. |
| `author` | `string` | Name of model creator / author. |
| `identifier` | `string` | Unique random string identifier (20 alphanumeric chars). |
| `notes` | `array<string>` | Freeform metadata string lines (used extensively by Hats for configuration). |
| `scaleX`, `scaleY`, `scaleZ` | `float` | Global model scale multiplier (default `1.0F`). |
| `texWidth`, `texHeight` | `int` | Texture map dimensions in pixels (typically 64x32, 64x64, 128x128, etc.). |
| `textureFile` | `string` | Filename of texture in project (usually `"texture.png"`). |
| `textureFileMd5` | `string` | Optional MD5 checksum of the bundled texture file. |
| `partCountProjectLife`| `int` | Lifetime counter of parts added during editing. |
| `parts` | `array<Part>` | Tree of model parts (cubes/groups). |

#### `Part` Object
Represents a transform group / pivot point with associated visual boxes.
| Field | Type | Description |
|---|---|---|
| `name` | `string` | User-assigned part name (e.g. `"Brim"`, `"Top"`). Used by `hideParent` rules. |
| `identifier` | `string` | Unique part identifier (20 characters). |
| `rotPX`, `rotPY`, `rotPZ` | `float` | Pivot point position in model coordinates (X, Y, Z). |
| `rotAX`, `rotAY`, `rotAZ` | `float` | Rotation angles in degrees around X, Y, Z axes. |
| `texOffX`, `texOffY` | `int` | Texture UV coordinate offset on the texture sheet. |
| `mirror` | `boolean` | Whether texture mapping is mirrored (`true` flips texture mapping). |
| `showModel` | `boolean` | Visibility flag (`true` to render, `false` to hide). |
| `notes` | `array<string>` | Per-part metadata notes. |
| `boxes` | `array<Box>` | Geometric cuboids attached to this part's pivot frame. |
| `children` | `array<Part>` | Child parts inheriting this part's translation and rotation. |

#### `Box` Object
Represents an individual 3D cuboid within a part.
| Field | Type | Description |
|---|---|---|
| `dimX`, `dimY`, `dimZ` | `int` | Width, height, depth dimensions in Minecraft model units (voxels). |
| `posX`, `posY`, `posZ` | `float` | Offset position relative to the part's pivot point. |
| `expandX`, `expandY`, `expandZ` | `float` | Dilation / expansion value (`mcScale`) added to all faces. |

---

### 3.2 Legacy Tabula Formats (`projVersion: 1` to `4`)

In `me.ichun.mods.ichunutil.common.module.tabula.legacy.project.ProjectInfo` and `ImportTabulaLegacy.java`:
- **Root Fields**: `modelName` (`string`), `authorName` (`string`), `projVersion` (`int`), `metadata` (`array<string>`), `textureWidth` / `textureHeight` (`int`), `scale` (`double[3]`), `cubeGroups` (`array<CubeGroup>`), `cubes` (`array<CubeInfo>`), `anims` (`array<Animation>`), `cubeCount` (`int`).
- **`CubeInfo`**: Combined part + box representation:
  - `dimensions`: `int[3]` (size)
  - `position`: `double[3]` (pivot point)
  - `offset`: `double[3]` (cube offset from pivot)
  - `rotation`: `double[3]` (rotation angles)
  - `scale`: `double[3]` (scale factor)
  - `txOffset`: `int[2]`
  - `txMirror`: `boolean`
  - `mcScale`: `double` (dilation)
  - `opacity`: `double` (0.0 – 100.0)
  - `hidden`: `boolean`
  - `metadata`: `array<string>`
  - `children`: `array<CubeInfo>`
- **Version Evolution**:
  - `projVersion 1`: Initial schema. No metadata fields. Scale defaulted to `[1, 1, 1]`, opacity defaulted to `100.0`.
  - `projVersion 2`: Added root-level `metadata` list.
  - `projVersion 3`: Added per-cube and per-group `metadata` lists.
  - `projVersion 4`: Standardized legacy format (Minecraft 1.7.10 – 1.12.2).
  - `projVersion 5`: Overhaul in Tabula 1.16: split `CubeInfo` into `Part` (pivot/rotation/hierarchy) and `Box` (mesh dimensions/offsets). Dropped Tabula animation system.

---

## 4. Hat-Pack Metadata Specification

Hats uses the `notes` string array inside `model.json` to store rich configuration and gameplay attributes. During hat loading, `HatInfo.java` scans each line in `project.notes`:

### 4.1 Metadata Keys and Syntax
1. **Rarity**:
   - Syntax: `hats-rarity:<COMMON|UNCOMMON|RARE|EPIC|LEGENDARY>`
   - Overrides seeded pseudo-random rarity calculation.
   - Example: `hats-rarity:legendary`
2. **Pool**:
   - Syntax: `hats-pool:<pool_name>`
   - Groups hat into specific drop/spawn pools (e.g. `contributors`, `halloween`, `christmas`).
   - Example: `hats-pool:contributors`
3. **Worth**:
   - Syntax: `hats-worth:<integer>`
   - Forced token purchase cost in trading / shop GUI.
   - Example: `hats-worth:150`
4. **Contributor Association**:
   - Syntax: `hats-contributor-uuid:<UUID>`
   - Assigns hat to a specific Patreon / community contributor player UUID. Renders in aqua text in the GUI.
   - Example: `hats-contributor-uuid:b1478e23-3b73-442e-90fb-998245f895ae`
5. **Mini-Me Contributor Flag**:
   - Syntax: `hats-contributor-mini-me:true`
   - Designates that this hat is a miniature player avatar model.
6. **Accessory Hierarchy**:
   - Syntax: `hats-accessory:<Base Hat Name>`
   - Declares that this model is an accessory for the specified base hat.
   - Example: `hats-accessory:Abraham Lincoln Hat`
7. **Accessory Layer**:
   - Syntax: `hats-accessory-layer:<layer_name>`
   - Categorizes accessory slot/layer (e.g. `top`, `face`, `back`, `left`, `right`).
   - Example: `hats-accessory-layer:top`
8. **Multi-level Accessory Parent**:
   - Syntax: `hats-accessory-parent:<Parent Accessory Name>`
   - Links this accessory to another accessory rather than directly to the root hat.
   - Example: `hats-accessory-parent:Looping Portals`
9. **Part Hiding Rule**:
   - Syntax: `hats-accessory-hide-parent-part:<part_name>`
   - When this accessory is equipped, hides the named part on the parent model (useful for hats that replace tops, brims, or hair).
   - Example: `hats-accessory-hide-parent-part:Top Lever Base`
10. **Description**:
    - Syntax: `hats-description:<text>`
    - Optional tooltip / lore text displayed in the management GUI.
11. **Anomalous Legacy Notes**:
    - `Hats:{"isMiniMe":true}`: Embedded JSON note found in `Blame The Community.tbl`. Parser should tolerate or gracefully ignore unknown `hats` prefix entries without crashing.

---

## 5. Security and Hardening Requirements for Phase 3 (`tabula-format`)

The pure-Java `tabula-format` library must implement strict defensive parsing to protect against untrusted user-supplied `.tbl` files. The limits below were verified against the real-world survey of all 488 hat pack models (which peaked at 69 parts, depth 4, and texture dimension 457) and provide generous operational headroom while preventing denial-of-service exploits:

1. **Zip-Slip Directory Traversal Protection**:
   - When extracting or inspecting entries in a `.tbl` ZIP stream, verify that every entry name resolves strictly within the intended root. Reject or sanitize any entry containing `..`, absolute paths (`/`), or Windows drive letters (`C:`).
2. **Decompression Bomb Protection (Zip Bomb Defense)**:
   - Cap uncompressed entry size to **5 MB** per entry (maximum allowable `model.json` or `texture.png`).
   - Cap total uncompressed archive size to **20 MB**.
   - Cap total archive entry count to **100 entries**.
3. **Complexity and Depth Limits (Validated with Headroom)**:
   - Maximum total parts + boxes (`maxPartsAndBoxes`): **500** (survey observed max 69 parts + 69 boxes = 138; 500 allows ~3.6x headroom).
   - Maximum hierarchy nesting depth (`maxDepth`): **10 levels** (survey observed max depth 4; 10 allows 2.5x headroom).
   - Maximum JSON UV texture map dimension (`maxTextureDimension`): **1024x1024** per side for `texWidth` / `texHeight` in `model.json` (survey observed max UV dimension 457).
   - Maximum PNG `IHDR` pixel resolution (`maxTexturePixels`): **2048x2048** pixels per side for `texture.png` (survey observed max PNG resolution `2048x1024` in `PlumBob.tbl`, which maps a 32x HD texture onto a `64x32` UV coordinate space; the 5 MB entry size cap still applies on top).
   - **Aspect Ratio & Integer Multiple Check**: When `texture.png` dimensions do not share the aspect ratio of `texWidth:texHeight` or are not an integer multiple of the UV dimensions, the reader succeeds (`Ok`) and records a warning. (`PlumBob.tbl` is `2048x1024` vs `64x32` = 32x integer scale, same 2:1 aspect, so it loads with zero warnings.)
   - **Texture Dimensions**: Texture widths and heights **must NOT be required to be powers of two** (e.g. 16, 32, 64, 128); real-world models in the pack feature non-power-of-two texture dimensions (e.g. 457).
4. **Floating Point and Coordinate Validation**:
   - Reject `NaN` and `Infinite` values in positions, rotations, dimensions, expansions, and scales with the offending field path.
   - Require non-negative box dimensions (`dimX >= 0`, `dimY >= 0`, `dimZ >= 0`; note that `dimX`, `dimY`, `dimZ` are `float` in `Project.Part.Box` and real-world hats use fractional values such as `7.3` or `0.0`).
5. **Fail-Safe Loading**:
   - The parser must **never throw unhandled exceptions or errors** (including `StackOverflowError` from deeply nested JSON) out to Minecraft. Any parsing failure, corrupt ZIP, invalid JSON, or out-of-bounds parameter must return `TblReadResult.Failed(reason)`.
