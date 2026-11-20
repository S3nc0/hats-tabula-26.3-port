# Hat & Model Audit — Tiers, Spawning, Worth, `.tbl` Constraints, & Full Hat Inventory

Audit of the Hats data model, rarity/spawn/worth math, `.tbl` rendering constraints, bundled corpus statistics, and all 488 existing `.tbl` entries in `hats/src/main/resources/hats.zip` (213 base hats + 275 accessories).

> **Verification basis**: Programmatic inspection of all 488 `.tbl` entries in [`hats/src/main/resources/hats.zip`](../hats/src/main/resources/hats.zip) and [`tabula/src/main/resources/tabula_port/HatTemplate.tbl`](../tabula/src/main/resources/tabula_port/HatTemplate.tbl) using `TblReader` + `HatNotes` (`tabula-format`) via two scratch utilities (`HatAuditScanner` and `Quantiles`, run with `java -cp tabula-format/build/libs/tabula-format-1.0.0-alpha.2.jar:...`), paired with direct source review across `hats` and `tabula-format`.

---

## 1. Rarity Tiers, Spawning, Worth, & Pools

### 1.1 Actual Rarity Tiers in Code
- **Count & Enum**: **5** tiers defined in [`EnumRarity.java:12-19`](../hats/src/main/java/ichunport/hats/common/hats/EnumRarity.java#L12-L19) (mirroring [`HatNotes.Rarity`](../tabula-format/src/main/java/ichunport/tabula/format/HatNotes.java#L48-L54)):

| Index | Enum | Text Colour (`ChatFormatting`) | Default Weight (`rarityWeight`) | Default Share | Cumulative `rarityMeasure` | Default `rarityCost` | Accessory Cost (`1.5x`) |
|---:|---|---|---:|---:|---:|---:|---:|
| 0 | `COMMON` | `WHITE` (`§f`) | 21 | 42.0% | 0.42 | 10 | 15 |
| 1 | `UNCOMMON` | `GREEN` (`§a`) | 13 | 26.0% | 0.68 | 20 | 30 |
| 2 | `RARE` | `BLUE` (`§9`) | 8 | 16.0% | 0.84 | 40 | 60 |
| 3 | `EPIC` | `LIGHT_PURPLE` (`§d`) | 5 | 10.0% | 0.94 | 70 | 105 |
| 4 | `LEGENDARY` | `GOLD` (`§6`) | 3 | 6.0% | 1.00 | 110 | 165 |

- **Contributor display override**: In the Hats UI/name formatter, any hat with `hats-contributor-uuid:` renders its name in **aqua** (`"§b"`) instead of its rarity colour (`GOLD`), even though its underlying `EnumRarity` is `LEGENDARY` ([`WorkspaceHats.java:298-301`](../hats/src/client/java/ichunport/hats/client/gui/WorkspaceHats.java#L298-L301)).
- **Fallback guard**: If `rarityWeight` parses to an all-zero array, [`ConfigServer.rarityWeights()`](../hats/src/main/java/ichunport/hats/common/config/ConfigServer.java#L79-L92) forces `COMMON` weight to `1`.

### 1.2 Forced vs. Seeded Rarity Assignment & Pools
- **Pool formation** ([`HatPools.java:46-80`](../hats/src/main/java/ichunport/hats/common/hats/HatPools.java#L46-L80)):
  - Base hats sharing a `hats-pool:<poolName>` note are grouped into one pool; base hats without `hats-pool:` form a single-hat pool keyed by `hat.name()` (`HatPools.java:51`).
  - If **any** hat in a pool sets `hats-rarity:<tier>`, that forced rarity applies to the **entire pool** (`HatPools.java:53-69`).
  - Otherwise, the pool's rarity is deterministically **seeded** from the server config's `randSeed` (auto-generated 20-char alphanumeric string on first load, [`ConfigServer.java:27,63-76`](../hats/src/main/java/ichunport/hats/common/config/ConfigServer.java#L27)) + `poolName`:
    `random.setSeed(Math.abs((seed + poolName).hashCode()) * 154041013L)` -> `rarityForChance(random.nextDouble())` ([`HatPools.java:67-68`](../hats/src/main/java/ichunport/hats/common/hats/HatPools.java#L67-L68)).
- **Accessory rarity** ([`HatPools.java:82-96`](../hats/src/main/java/ichunport/hats/common/hats/HatPools.java#L82-L96)):
  - Uses the accessory's own `hats-rarity:` if present; otherwise rolls deterministically with `Math.abs((seed + accessory.fullName()).hashCode()) * 154041013L`, where `fullName()` is `<accessoryFor>:[<accessoryParent>|]<name>` ([`HatInfo.java:67-79`](../hats/src/main/java/ichunport/hats/common/hats/HatInfo.java#L67-L79)).
- **Actual pools & forced tiers in `hats.zip`**:
  - **Named pools**: Exactly **1** named pool exists — **`contributors`**, containing **68 hats** (all 68 `(C) <name>` contributor hats). All 68 explicitly declare `hats-pool:contributors`, `hats-rarity:legendary`, and `hats-contributor-uuid:...`.
  - **Single-hat pools**: All other **145 base hats** have no `hats-pool:` and no `hats-rarity:`, so each forms its own 1-hat pool with **seeded** rarity.
  - **Accessories**: All **275 accessories** have no `hats-rarity:` and roll **seeded** rarity.

### 1.3 Mob Spawn Chance & Roll Math
- **Eligibility** ([`HatHandler.java:61-65`](../hats/src/main/java/ichunport/hats/common/hats/HatHandler.java#L61-L65)): Entity must have a `HeadInfo` entry with `!noTopInfo()` and must not appear in `ConfigServer.disabledMobs` ([`ConfigServer.java:35,149-159`](../hats/src/main/java/ichunport/hats/common/config/ConfigServer.java#L35)).
- **Hat spawn chance** ([`HatHandler.java:67-80`](../hats/src/main/java/ichunport/hats/common/hats/HatHandler.java#L67-L80), [`ConfigServer.java:29-48,132-147`](../hats/src/main/java/ichunport/hats/common/config/ConfigServer.java#L29-L48)):
  - If `entityOverrideChance` contains `<entity_id>,<0-100>`, that percentage overrides base + boss bonus (`ConfigServer.java:132-147`, `HatHandler.java:69-73`).
  - Otherwise, base `hatChance = 0.1D` (10%), plus `bossHatChanceBonus = 0.1D` (+10% -> **20% total**) when `head.isBoss()` is true (`HatHandler.java:74-79`).
- **Base hat selection on spawn** ([`HatHandler.java:108-135`](../hats/src/main/java/ichunport/hats/common/hats/HatHandler.java#L108-L135)):
  - Triggered once per mob in `onMobLoaded` via `ent.getRandom().nextDouble() < getHatChance(ent)` (`HatHandler.java:83-105`).
  - Rarity & pool roll is seeded per mob UUID: `new Random(Math.abs((config().randSeed + ent.getUUID()).hashCode()) * 425480085L)` (`HatHandler.java:111`).
  - Bosses add `bossRarityBonus = 0.2D` (`ConfigServer.java:47`) to `chance` before calling `pools.rarityForChance(chance)` (`HatHandler.java:115-119`).
  - If the chosen rarity tier has no pools, `HatHandler` steps down one tier at a time until a non-empty tier is found (`HatHandler.java:121-124`), then picks a random pool in that tier and a random hat within that pool (`HatHandler.java:129-130`). Initial `count` equals `head.headCount()` (`HatHandler.java:132-134`).
- **Accessory spawn roll** ([`HatHandler.java:138-176`](../hats/src/main/java/ichunport/hats/common/hats/HatHandler.java#L138-L176)):
  - Each direct child accessory rolls independently against `config.rarityIndividual(pools.rarity(accessory))` (`weights[r] / sumWeights`, [`ConfigServer.java:114-123`](../hats/src/main/java/ichunport/hats/common/config/ConfigServer.java#L114-L123)) + `bossRarityBonus` if boss, seeded by `Math.abs((config().randSeed + ent.getUUID() + accessory.fullName()).hashCode()) * 53579997854L` (`HatHandler.java:145-151`).
  - If multiple rolled accessories share any `hats-accessory-layer:` string, conflicts are resolved by dropping random contenders via `ent.getRandom()` until at most one per layer remains (`HatHandler.java:160-169`). Surviving accessories recursively roll their own sub-accessories (`HatHandler.java:171-174`).

### 1.4 Worth (`hats-worth:`) & Where It Is Used
- **Formula** ([`HatPools.java:142-155`](../hats/src/main/java/ichunport/hats/common/hats/HatPools.java#L142-L155)):
  - If `hats-worth:<int>` is set and `>= 0`, `worth()` returns that integer directly (`HatPools.java:144-148`).
  - Otherwise, it takes `ConfigServer.rarityCost(rarity)` (`[10, 20, 40, 70, 110]`, [`ConfigServer.java:41,125-128`](../hats/src/main/java/ichunport/hats/common/config/ConfigServer.java#L41)) and, if `hat.isAccessory()`, returns `(int) Math.ceil(accessoryCostMultiplier * value)` (`1.5x` default -> `15, 30, 60, 105, 165`, `HatPools.java:149-154`).
- **Bundled corpus usage**: **0** of the 488 `.tbl` files in `hats.zip` set `hats-worth:`.
- **Runtime usage**: **`worth()` is NOT used for any gameplay economy yet** — its sole caller is the hat tile tooltip in [`ElementHatRender.java:371-374`](../hats/src/client/java/ichunport/hats/client/gui/element/ElementHatRender.java#L371-L374) (`"Worth %s Humorously Acronymed Token(s)"` when `ClientHatHandler.serverHasMod()`, [`en_us.json:101`](../hats/src/main/resources/assets/hats_port/lang/en_us.json#L101)). Hat Token items, shops, recycling/scrapping, and trading are **NOT IN CODE**.

---

## 2. `.tbl` Format Constraints & Bundled Corpus Measurements

### 2.1 Hardening Reader & Resource Loader Limits
Enforced by [`TblLimits.DEFAULT`](../tabula-format/src/main/java/ichunport/tabula/format/TblLimits.java#L14-L39) and [`HatResourceHandler.java:47-51,237-260`](../hats/src/main/java/ichunport/hats/common/hats/HatResourceHandler.java#L47-L51):
- **Single `.tbl` archive size**: `MAX_TBL_FILE_BYTES = 20 MB` (`HatResourceHandler.java:51`; largest bundled file is `Tardis.tbl` at **88,108 bytes**).
- **ZIP limits inside `.tbl`**: `maxEntryBytes = 5 MB`, `maxTotalBytes = 20 MB`, `maxEntries = 100` (`TblLimits.java:23-25`).
- **Geometry tree limits**: `maxPartsAndBoxes = 500`, `maxDepth = 10` (`TblLimits.java:26-27`; bundled max part depth is **4**, in `5G for Everyone`).
- **Texture limits**:
  - Must include an embedded PNG (`project.texture() == null` is rejected at [`HatResourceHandler.java:256-260`](../hats/src/main/java/ichunport/hats/common/hats/HatResourceHandler.java#L256-L260)).
  - JSON UV dimensions (`texWidth` / `texHeight`): `maxTextureDimension = 1024` (`TblLimits.java:28`).
  - PNG IHDR pixel dimensions: `maxTexturePixels = 2048` (`TblLimits.java:29`). Note: **`PlumBob.tbl` hits the exact 2048 px ceiling** (`texWidth=64, texHeight=32`, PNG IHDR `2048x1024`).

### 2.2 Texture Dimensions in `hats.zip` & Renderer Behaviour
- **Baking & UV normalization** ([`HatModelCache.java:208-229`](../hats/src/client/java/ichunport/hats/client/model/HatModelCache.java#L208-L229)):
  - Each `TblPart` uses `project.texWidth()/texHeight()` when `matchProject == true` (469+ hats; only **19** `TblPart`s in the corpus set `matchProject = false` and supply per-part `texWidth/texHeight`).
  - `ModelPart.Cube` normalizes UVs by `texW` and `texH`, not PNG pixel dimensions — allowing higher-res HD PNGs (`128x64`, `256x128`, `512x256`, `2048x1024`) to map cleanly onto `64x32` or `128x64` UV layouts (**76** bundled models have PNG resolutions larger than their JSON UV dimensions).
  - Texture cache keys HSB-shifted `DynamicTexture` copies by `contentHash/h/s/b`, capped at `MAX_HSB_TEXTURES = 256` LRU entries ([`HatModelCache.java:45,122-142`](../hats/src/client/java/ichunport/hats/client/model/HatModelCache.java#L45)).
  - Render type is `RenderTypes.entityTranslucentCull(texture)` (`LayerHat.java:127`), with optional `RenderTypes.trimmedArmorGlint()` pass (`LayerHat.java:128-131`).
- **Project scale is ignored**: Unlike Tabula's preview space, `HatModelCache.bakePart` **does not read `project.scaleX/Y/Z`** (`HatModelCache.java:208-229`). All **488** bundled `.tbl` files have `scale = (1.0, 1.0, 1.0)` and `projVersion = 5`.
- **Observed dimension distribution across all 488 `.tbl` files**:
  - **JSON `texWidth x texHeight`**: `64x32` (**444**, 91.0%), `128x64` (**25**), `256x128` (**7**), `64x64` (**5**), `128x128` (**3**), `32x16` (1), `32x32` (1), `105x32` (1), `457x379` (1).
  - **PNG IHDR pixel sizes**: `64x32` (**375**, 76.8%), `128x64` (**70**), `256x128` (**25**), `512x256` (**5**), `64x64` (**5**), `128x128` (**3**), `2048x1024` (1 — `PlumBob`), `32x16` (1), `32x32` (1), `105x32` (1), `457x379` (1).

### 2.3 Head Anchor, Origin, Units, & Coordinate Axes
- **Coordinate system** ([`HeadInfo.java:17,27-33`](../hats/src/main/java/ichunport/hats/common/head/HeadInfo.java#L17), [`LayerHat.java:78-99`](../hats/src/client/java/ichunport/hats/client/layer/LayerHat.java#L78-L99), [`minecraft.json:652`](../hats/src/main/resources/hats_port/head_info/minecraft.json#L652)):
  - `.tbl` part/box units are **Minecraft model pixels (`16 px = 1 block`)** (`HeadInfo.java:17`; `ModelPart.Cube` compiles vertex positions as `px / 16.0F`).
  - **Axes** follow standard Minecraft `ModelPart` / Tabula space:
    - **`-Y` is UP** (above the head); **`+Y` is DOWN** (towards the chin/neck).
    - **`-Z` is FORWARD** (where the player faces); **`+Z` is BACK**.
    - **`+X` is player's LEFT**; **`-X` is player's RIGHT**.
  - **Anchor point**: `player` in `minecraft.json:652` is `{}` (inherits [`HeadInfo.DEFAULT`](../hats/src/main/java/ichunport/hats/common/head/HeadInfo.java#L32-L33)): `modelPath = ["head"]`, `headTopCenter = [0.0F, 0.5F, 0.0F]` blocks, `headScale = 1.0F`.
  - In [`LayerHat.submit`](../hats/src/client/java/ichunport/hats/client/layer/LayerHat.java#L78-L99):
    1. Walks `head.modelPath()` (`root -> head`) calling `translateAndRotate(poseStack)`.
    2. Translates by `(-top[0], -top[1] - 0.00225F, -top[2])` = **`(0, -8.036 px, 0)`** on a player — placing `.tbl` origin **`(0, 0, 0)` directly on the top-center surface of the `8x8x8` player head** (shifted up `0.036 px` to avoid Z-fighting).
    3. If wearing head armor (`data.headArmor()`), translates by `-headArmorOffset` (default `[0, -1 px, 0]` upward) and scales by `headArmorScale` (default `1.27x`).
    4. Applies `hatTiltYaw` (around `Y`) and `hatTiltPitch` (around `X`), then scales by `head.headScale() * 1.005F`.
  - **Verified against [`HatTemplate.tbl`](../tabula/src/main/resources/tabula_port/HatTemplate.tbl)**: The starter template shipped in Tabula contains 1 part `bipedHead` at `rotP=(0, 0, 0)` with 1 box `pos=(-4, 0, -4), dim=(8, 8, 8)` (`tex=64x32`). That reference cube occupies `X ∈ [-4, +4]`, `Y ∈ [0, +8]`, `Z ∈ [-4, +4]` — confirming **`Y = 0` is the crown/top of the head** and `Y = 0..+8` is the head interior (`mask` territory).

### 2.4 Measured Bounding Box & Cube Count Stats (`hats.zip`)
Measured across all 488 `.tbl` files (`0` read failures, `0` hidden parts in corpus) by transforming every `TblBox` corner through its ancestor `TblPart` pivots and ZYX Euler rotations (`HatAuditScanner` & `Quantiles`):

- **Cube (`TblBox`) counts**:
  - **Base hats (`213`)**: **min = 1** (`Brain`), **median = 7.0**, **max = 69** (`Lego Hat`). (`TblPart` counts: min = 1, median = 7.0, max = 69.)
  - **Accessories (`275`)**: **min = 0** (`No Lever Here`, which only hides parent parts), **median = 4.0**, **max = 38** (`Furry Ears`).
  - **Combined (`488`)**: **min = 0**, **median = 5.0**, **max = 69**.

- **Global bounding-box extrema (model px, all visible parts, `expand` applied)**:
  - **Base hats (`213`)**:
    - `X`: **`[-20.349, +20.349]` px** (`(C) Blkdragon112/Shape1/Box`)
    - `Y`: **`[-34.000, +13.047]` px** (`5G for Everyone/5G Amplifier01/Box` top; `1980s is Calling/Phone Bottom/Box` bottom)
    - `Z`: **`[-16.000, +18.641]` px** (`Pig Hat/nose/Box` front; `Aerwhale Hat/right/Box` back)
    - *(Note: unexpanded raw box corners in `Portal Hat/left/portal` reach `Y = +20.0`, which `expandY = -12.0` contracts back to `+8.0`.)*
  - **All 488 hats + accessories**:
    - `X`: **`[-20.349, +20.349]` px**
    - `Y`: **`[-34.000, +13.047]` px**
    - `Z`: **`[-20.781, +19.333]` px** (`Fish/Fish/Box` front; `Extended Antenna/Antenna_top/Box` back)

- **Typical base-hat footprint quantiles (`p5 / median p50 / p95`, `n = 213`, with `expand` applied)**:
  - `minX`: **`-8.49 / -4.50 / -1.50` px** &nbsp;|&nbsp; `maxX`: **`+2.00 / +4.50 / +9.00` px**
  - `minY`: **`-19.27 / -7.00 / 0.00` px** &nbsp;|&nbsp; `maxY`: **`0.00 / +1.00 / +9.00` px**
  - `minZ`: **`-10.00 / -5.00 / -1.50` px** &nbsp;|&nbsp; `maxZ`: **`+1.10 / +4.50 / +10.00` px**
  - *Takeaway for new hats*: Typical hats span **`9x8x9.5 px`** around `[-4.5..+4.5, -7..+1, -5..+4.5]`, sitting cleanly on or hugging the `8x8x8` head (`X/Z ∈ [-4, +4]`, `Y ∈ [0, +8]`). Masks typically wrap `[−4.5..+4.5, −0.5..+8.5, −4.5..+4.5]` using `expand`.

### 2.5 Accessories, Layers, Part Hiding, & Project Notes Keys
- **Tree attachment & rendering** ([`HatInfo.java:126-144`](../hats/src/main/java/ichunport/hats/common/hats/HatInfo.java#L126-L144), [`HatResourceHandler.java:184-205`](../hats/src/main/java/ichunport/hats/common/hats/HatResourceHandler.java#L184-L205), [`LayerHat.java:105-145`](../hats/src/client/java/ichunport/hats/client/layer/LayerHat.java#L105-L145)):
  - An accessory `.tbl` declares `hats-accessory:<baseHatName>`. If `hats-accessory-parent:<parentAccName>` is unset (or equals the base hat), it attaches directly under the base hat; otherwise it nests under the named accessory (`HatInfo.accessorise`, `HatInfo.java:126-144`).
  - `hats.zip` contains **275** accessories (**26** nested via `hats-accessory-parent:`, **0** orphans).
  - Accessories share their root/parent's origin & pose (`LayerHat.java:141` passes the same `PoseStack` downward without extra translation), while direct children that are `showing` contribute their `hats-accessory-hide-parent-part:` names to hide matching `TblPart.name()` nodes (and their subtrees) on the parent (`LayerHat.java:110-121`, [`HatModelCache.java:227`](../hats/src/client/java/ichunport/hats/client/model/HatModelCache.java#L227)). **122** accessories in `hats.zip` hide parent parts (mostly mob masks swapping `Mask`/`Nose`, levers swapping `Top Lever`, or `Pig Hat` hiding legs).
  - `hats-accessory-layer:<layer>` declares mutually exclusive conflict groups; **20** distinct layer names exist in `hats.zip` (`Mask`, `Profession`, `Type`, `top`, `base`, `front`, `back`, `left`, `right`, `sideL`, `sideR`, `hat`, `main1`, `main2`, `portal`, `openhat`, `flower1`–`flower4`). Both mob spawning (`HatHandler.java:154-169`) and the GUI (`WindowSetAccessory`) enforce one active accessory per layer.

- **Complete `HatNotes` key inventory** ([`HatNotes.java:34-43`](../tabula-format/src/main/java/ichunport/tabula/format/HatNotes.java#L34-L43)):

| Exact Note Prefix | Meaning & Reader Behaviour | Usage in `hats.zip` | Runtime Status in 26.3 Port |
|---|---|---|---|
| `hats-rarity:` | Forces `COMMON` / `UNCOMMON` / `RARE` / `EPIC` / `LEGENDARY` (`HatNotes.java:100-106`) | **68** (all `LEGENDARY` on `(C)` hats) | Read by `HatPools` |
| `hats-pool:` | Groups base hats into one shared pool (`HatNotes.java:107-108`) | **68** (`contributors` only) | Read by `HatPools` |
| `hats-worth:` | Overrides integer token worth (`HatNotes.java:109-115`) | **0** | Read by `HatPools.worth()` for tooltip only |
| `hats-contributor-uuid:` | Contributor player UUID (`HatNotes.java:116-122`) | **68** | Forces `"§b"` aqua display name (`WorkspaceHats.java:298`) |
| `hats-contributor-mini-me:` | Boolean flag; defaults UUID to `deadbeef-dead-beef-dead-deadbeefd00d` if unset (`HatNotes.java:123-128`) | **43** `true` (of 68) | Parsed only; mini-me spawning **NOT IN CODE** |
| `hats-accessory:` | Marks `.tbl` as accessory of `<baseHat>` (`HatNotes.java:129-130`) | **275** | Links tree in `HatResourceHandler` / `HatInfo` |
| `hats-accessory-layer:` | Repeatable conflict-layer tag (`HatNotes.java:131-132`) | **20** unique layer names | Enforced in `HatHandler` & `WindowSetAccessory` |
| `hats-accessory-parent:` | Nests accessory under `<parentAcc>` (`HatNotes.java:133-134`) | **26** | Nested tree link in `HatInfo.accessorise` |
| `hats-accessory-hide-parent-part:` | Repeatable parent `TblPart` name to hide (`HatNotes.java:135-136`) | **122** accessories | Hides `ModelPart.visible` in `LayerHat` / `HatModelCache` |
| `hats-description:` | Optional tooltip flavour text (`HatNotes.java:137-138`) | **0** | Rendered in `ElementHatRender.tooltip()` (`ElementHatRender.java:367`) |
| *(legacy unknown)* `Hats:` | Non-`hats-*` note on `Blame The Community`: `Hats:{"isMiniMe":true}` | **1** | Ignored into `unknownNotes` (`HatNotes.java:140`) |

---

## 3. Concepts Already Taken (Summary of Existing 213 Base Hats)

To avoid duplicating existing silhouettes or jokes when creating the 100 new hats, the 213 bundled base hats already cover:

- **Classic & Cultural Headwear (28)**: `Top Hat`, `Abraham Lincoln Hat`, `Bowler Hat`, `Fez`, `Crown`, `The Crown of the Ice King`, `Sombrero`, `Straw Hat`, `Ushanka`, `Panda Ushanka`, `Winter Cap`, `Cap`, `Flat Hat`, `Upside Down Hat`, `Towering Pillar Of Hats`, `Pillar Hat`, `Ghastly Gibus`, `Party Hat`, `Jester`, `Leprechaun Hat`, `Wizard Hat`, `Viking Hat`, `Skyrim Hat`, `Coonskin Cap`, `Furry Hat`, `Bright Hat` (propeller beanie), `Fro Hat`, `Shrek Beanie`.
- **Vanilla Mob & Animal Masks (21 base hubs + accessories)**: `Steve Mask` (48 mob/skin mask accessories), `Sheep Mask`, `Sheep Mask (Old)` (Bat, Guardian, Elder Guardian, Shulker, Wither Side), `Bee Mask`, `Black Cat Mask`, `Black Cat Mask (Old)` (cat coats & Ocelot), `Black Rabbit Mask`, `Black Rabbit Mask (Old)` (rabbit coats incl. Caerbannog & Toast), `Chicken Mask`, `Chicken Mask (Old)` (Cluckshroom), `Llama Mask`, `White Llama Mask`, `Polar Bear Mask`, `PolarBear Mask (Old)`, `Squid Mask`, `Squid Mask (Old)`, `Villager Mask`, `Villager Mask (Old)`, `Wolf Mask`, `Wolf Mask (Old)`, `Zombie Villager Mask` (professions, biomes, Illagers, Witch, Iron Golem, Ravager, Wandering Trader).
- **Animals & Creatures on the Head (17)**: `Baby Turtle`, `Cute Ocelot Hat`, `Cute Walrus`, `Frog Hat`, `Mooshroom Hat`, `Pig Ears`, `Pig Hat`, `Slime Hat`, `Small Dog`, `Squid`, `T-Rex`, `Turkey Hat`, `Twilight Squirrel`, `WitherBoss`, `Aerwhale Hat`, `Clip on Rabbit Ears`, `Jeremy` (spider/arachnid plush).
- **Headgear, Glasses, Masks & Flags (13)**: `Glasses`, `Googly Eyes`, `Hair Bow`, `Ponytail`, `Headphones`, `Headset`, `Safe N' Sound`, `Hard Hat`, `Miner Hat`, `Welding Helmet`, `Bane Mask`, `Mr.Hazard's Mask`, `Norwegian Flag`.
- **Blocks, Tech, Furniture & Contraptions (35)**: `1980s is Calling` (brick phone), `5G for Everyone` (cell tower), `Anvilhead`, `Australian Minecart`, `Brain`, `BSOD`, `Cage Hat`, `Chest` (+ Ender Chest), `Cloudy Overhead`, `Computer`, `Foam Finger`, `GlassHat`, `Glove World`, `Inhaler`, `Lego Hat`, `Mini Rail`, `Moviemaker's Beginner Setup`, `PahiHat`, `PetRock`, `Pistontop`, `PlatformHead`, `Plunger Hat`, `Pool Toy Hat`, `Poolhat`, `Portable Jukebox`, `Present Hat`, `Redstoner's Hat`, `Skycrane`, `Solar Helmet`, `Stainless Pot`, `The Lever` (interactive lever matrix), `The Prick` (cactus), `Treehat`, `Universe Pumpkin`, `Woodhat`.
- **Food & Drink (5)**: `AppleHat`, `Bread`, `CheeseHat`, `Hot Dogger`, `Shady Baguette`.
- **Gags, Body Props & Pop Culture (26)**: `Arrow Head`, `Axehead`, `Pickaxe in Head`, `Clip-On Halo`, `Encouragement`, `Frankenstein`, `Hatpants`, `Haunted Hat`, `HUD Hat`, `Overdose`, `This Is My Happy Face`, `Trail Mix Mascot`, `Blame The Community`, `Boy of Silence Hat`, `Cat in the Hat`, `Dalek Hat`, `Facehugger`, `Headcrab`, `I'm Different` (Portal turret), `Italian Plumber` (Mario/Luigi), `Mr. T`, `Nyan Hat`, `PlumBob` (Sims), `Portal Hat` (and companion/weighted cube accessories), `Tardis`, `TentaCool`.
- **Contributor Hats (68)**: `(C) <name>` custom player/avatar hats in the `contributors` pool (see rows 1–68 below).

---

## 4. Full Inventory Table (All 488 Entries)

*(To be appended in the next commit.)*
