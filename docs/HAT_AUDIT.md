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

Generated programmatically from `hats/src/main/resources/hats.zip` via `TblReader` + `HatNotes` (`HatAuditScanner` scratch utility reading every `.tbl` archive entry).
Counts: **488** entries total (**213** base hats, rows 1–213; **275** accessories, rows 214–488).

| # | Name | Type | Forced Tier | Pool | Accessory Of |
|---:|---|---|---|---|---|
| 1 | (C) Blkdragon112 | Hat | LEGENDARY | contributors | — |
| 2 | (C) bludde | Hat | LEGENDARY | contributors | — |
| 3 | (C) BlueTears__ | Hat | LEGENDARY | contributors | — |
| 4 | (C) Chakorii | Hat | LEGENDARY | contributors | — |
| 5 | (C) CherryJimbo | Hat | LEGENDARY | contributors | — |
| 6 | (C) ChipUK | Hat | LEGENDARY | contributors | — |
| 7 | (C) Cieronph | Hat | LEGENDARY | contributors | — |
| 8 | (C) claycorp | Hat | LEGENDARY | contributors | — |
| 9 | (C) Cloudhunter | Hat | LEGENDARY | contributors | — |
| 10 | (C) credstick | Hat | LEGENDARY | contributors | — |
| 11 | (C) creeperdude12321 | Hat | LEGENDARY | contributors | — |
| 12 | (C) Cronoo | Hat | LEGENDARY | contributors | — |
| 13 | (C) Datagne | Hat | LEGENDARY | contributors | — |
| 14 | (C) daveydee3 | Hat | LEGENDARY | contributors | — |
| 15 | (C) Deadman775 | Hat | LEGENDARY | contributors | — |
| 16 | (C) DeCMK | Hat | LEGENDARY | contributors | — |
| 17 | (C) DigiplayW8 | Hat | LEGENDARY | contributors | — |
| 18 | (C) DigiplayW8 (2) | Hat | LEGENDARY | contributors | — |
| 19 | (C) dimaleyko | Hat | LEGENDARY | contributors | — |
| 20 | (C) Direwolf20 | Hat | LEGENDARY | contributors | — |
| 21 | (C) DJFLuFFy_vs_joe | Hat | LEGENDARY | contributors | — |
| 22 | (C) E.V.A. | Hat | LEGENDARY | contributors | — |
| 23 | (C) failprone22 | Hat | LEGENDARY | contributors | — |
| 24 | (C) FireBall1725 | Hat | LEGENDARY | contributors | — |
| 25 | (C) Fridgeboy | Hat | LEGENDARY | contributors | — |
| 26 | (C) Grumpie | Hat | LEGENDARY | contributors | — |
| 27 | (C) gtakingiscool | Hat | LEGENDARY | contributors | — |
| 28 | (C) HaloBoy12321 | Hat | LEGENDARY | contributors | — |
| 29 | (C) Hanse00 | Hat | LEGENDARY | contributors | — |
| 30 | (C) iChun | Hat | LEGENDARY | contributors | — |
| 31 | (C) IvyKirax | Hat | LEGENDARY | contributors | — |
| 32 | (C) Jahdoh | Hat | LEGENDARY | contributors | — |
| 33 | (C) Jakja22 | Hat | LEGENDARY | contributors | — |
| 34 | (C) jmanpenilla | Hat | LEGENDARY | contributors | — |
| 35 | (C) kacifox | Hat | LEGENDARY | contributors | — |
| 36 | (C) KaywinnitBeej | Hat | LEGENDARY | contributors | — |
| 37 | (C) Kihira | Hat | LEGENDARY | contributors | — |
| 38 | (C) kirby1502 | Hat | LEGENDARY | contributors | — |
| 39 | (C) Lambert2191 | Hat | LEGENDARY | contributors | — |
| 40 | (C) megatronp | Hat | LEGENDARY | contributors | — |
| 41 | (C) MidriffCryo | Hat | LEGENDARY | contributors | — |
| 42 | (C) Morvelaira | Hat | LEGENDARY | contributors | — |
| 43 | (C) Mr. Haz | Hat | LEGENDARY | contributors | — |
| 44 | (C) mrgreaper | Hat | LEGENDARY | contributors | — |
| 45 | (C) MrMallenby | Hat | LEGENDARY | contributors | — |
| 46 | (C) mroberts6 | Hat | LEGENDARY | contributors | — |
| 47 | (C) odedex | Hat | LEGENDARY | contributors | — |
| 48 | (C) restoredhalo901 | Hat | LEGENDARY | contributors | — |
| 49 | (C) RoyalAngelzor | Hat | LEGENDARY | contributors | — |
| 50 | (C) rxiv | Hat | LEGENDARY | contributors | — |
| 51 | (C) rxiv (2) | Hat | LEGENDARY | contributors | — |
| 52 | (C) scarletr0se | Hat | LEGENDARY | contributors | — |
| 53 | (C) SitDownCreepa | Hat | LEGENDARY | contributors | — |
| 54 | (C) sivina | Hat | LEGENDARY | contributors | — |
| 55 | (C) skeledron | Hat | LEGENDARY | contributors | — |
| 56 | (C) Soaryn | Hat | LEGENDARY | contributors | — |
| 57 | (C) stonislandmodz | Hat | LEGENDARY | contributors | — |
| 58 | (C) stramp_ | Hat | LEGENDARY | contributors | — |
| 59 | (C) Swisstobi | Hat | LEGENDARY | contributors | — |
| 60 | (C) TheForensicDuck | Hat | LEGENDARY | contributors | — |
| 61 | (C) TheMattaBase | Hat | LEGENDARY | contributors | — |
| 62 | (C) TheMusicalBoy93 | Hat | LEGENDARY | contributors | — |
| 63 | (C) tiena63 | Hat | LEGENDARY | contributors | — |
| 64 | (C) Tigereye10 | Hat | LEGENDARY | contributors | — |
| 65 | (C) Toby1066 | Hat | LEGENDARY | contributors | — |
| 66 | (C) Umbra | Hat | LEGENDARY | contributors | — |
| 67 | (C) vincemuhs | Hat | LEGENDARY | contributors | — |
| 68 | (C) wyld | Hat | LEGENDARY | contributors | — |
| 69 | 1980s is Calling | Hat | seeded | — | — |
| 70 | 5G for Everyone | Hat | seeded | — | — |
| 71 | Abraham Lincoln Hat | Hat | seeded | — | — |
| 72 | Aerwhale Hat | Hat | seeded | — | — |
| 73 | Anvilhead | Hat | seeded | — | — |
| 74 | AppleHat | Hat | seeded | — | — |
| 75 | Arrow Head | Hat | seeded | — | — |
| 76 | Australian Minecart | Hat | seeded | — | — |
| 77 | Axehead | Hat | seeded | — | — |
| 78 | Baby Turtle | Hat | seeded | — | — |
| 79 | Bane Mask | Hat | seeded | — | — |
| 80 | Bee Mask | Hat | seeded | — | — |
| 81 | Black Cat Mask | Hat | seeded | — | — |
| 82 | Black Cat Mask (Old) | Hat | seeded | — | — |
| 83 | Black Rabbit Mask | Hat | seeded | — | — |
| 84 | Black Rabbit Mask (Old) | Hat | seeded | — | — |
| 85 | Blame The Community | Hat | seeded | — | — |
| 86 | Bowler Hat | Hat | seeded | — | — |
| 87 | Boy of Silence Hat | Hat | seeded | — | — |
| 88 | Brain | Hat | seeded | — | — |
| 89 | Bread | Hat | seeded | — | — |
| 90 | Bright Hat | Hat | seeded | — | — |
| 91 | BSOD | Hat | seeded | — | — |
| 92 | Cage Hat | Hat | seeded | — | — |
| 93 | Cap | Hat | seeded | — | — |
| 94 | Cat in the Hat | Hat | seeded | — | — |
| 95 | CheeseHat | Hat | seeded | — | — |
| 96 | Chest | Hat | seeded | — | — |
| 97 | Chicken Mask | Hat | seeded | — | — |
| 98 | Chicken Mask (Old) | Hat | seeded | — | — |
| 99 | Clip on Rabbit Ears | Hat | seeded | — | — |
| 100 | Clip-On Halo | Hat | seeded | — | — |
| 101 | Cloudy Overhead | Hat | seeded | — | — |
| 102 | Computer | Hat | seeded | — | — |
| 103 | Coonskin Cap | Hat | seeded | — | — |
| 104 | Crown | Hat | seeded | — | — |
| 105 | Cute Ocelot Hat | Hat | seeded | — | — |
| 106 | Cute Walrus | Hat | seeded | — | — |
| 107 | Dalek Hat | Hat | seeded | — | — |
| 108 | Encouragement | Hat | seeded | — | — |
| 109 | Facehugger | Hat | seeded | — | — |
| 110 | Fez | Hat | seeded | — | — |
| 111 | Flat Hat | Hat | seeded | — | — |
| 112 | Foam Finger | Hat | seeded | — | — |
| 113 | Frankenstein | Hat | seeded | — | — |
| 114 | Fro Hat | Hat | seeded | — | — |
| 115 | Frog Hat | Hat | seeded | — | — |
| 116 | Furry Hat | Hat | seeded | — | — |
| 117 | Ghastly Gibus | Hat | seeded | — | — |
| 118 | Glasses | Hat | seeded | — | — |
| 119 | GlassHat | Hat | seeded | — | — |
| 120 | Glove World | Hat | seeded | — | — |
| 121 | Googly Eyes | Hat | seeded | — | — |
| 122 | Hair Bow | Hat | seeded | — | — |
| 123 | Hard Hat | Hat | seeded | — | — |
| 124 | Hatpants | Hat | seeded | — | — |
| 125 | Haunted Hat | Hat | seeded | — | — |
| 126 | Headcrab | Hat | seeded | — | — |
| 127 | Headphones | Hat | seeded | — | — |
| 128 | Headset | Hat | seeded | — | — |
| 129 | Hot Dogger | Hat | seeded | — | — |
| 130 | HUD Hat | Hat | seeded | — | — |
| 131 | I'm Different | Hat | seeded | — | — |
| 132 | Inhaler | Hat | seeded | — | — |
| 133 | Italian Plumber | Hat | seeded | — | — |
| 134 | Jeremy | Hat | seeded | — | — |
| 135 | Jester | Hat | seeded | — | — |
| 136 | Lego Hat | Hat | seeded | — | — |
| 137 | Leprechaun Hat | Hat | seeded | — | — |
| 138 | Llama Mask | Hat | seeded | — | — |
| 139 | Miner Hat | Hat | seeded | — | — |
| 140 | Mini Rail | Hat | seeded | — | — |
| 141 | Mooshroom Hat | Hat | seeded | — | — |
| 142 | Moviemaker's Beginner Setup | Hat | seeded | — | — |
| 143 | Mr. T | Hat | seeded | — | — |
| 144 | Mr.Hazard's Mask | Hat | seeded | — | — |
| 145 | Norwegian Flag | Hat | seeded | — | — |
| 146 | Nyan Hat | Hat | seeded | — | — |
| 147 | Overdose | Hat | seeded | — | — |
| 148 | PahiHat | Hat | seeded | — | — |
| 149 | Panda Ushanka | Hat | seeded | — | — |
| 150 | Party Hat | Hat | seeded | — | — |
| 151 | PetRock | Hat | seeded | — | — |
| 152 | Pickaxe in Head | Hat | seeded | — | — |
| 153 | Pig Ears | Hat | seeded | — | — |
| 154 | Pig Hat | Hat | seeded | — | — |
| 155 | Pillar Hat | Hat | seeded | — | — |
| 156 | Pistontop | Hat | seeded | — | — |
| 157 | PlatformHead | Hat | seeded | — | — |
| 158 | PlumBob | Hat | seeded | — | — |
| 159 | Plunger Hat | Hat | seeded | — | — |
| 160 | Polar Bear Mask | Hat | seeded | — | — |
| 161 | PolarBear Mask (Old) | Hat | seeded | — | — |
| 162 | Ponytail | Hat | seeded | — | — |
| 163 | Pool Toy Hat | Hat | seeded | — | — |
| 164 | Poolhat | Hat | seeded | — | — |
| 165 | Portable Jukebox | Hat | seeded | — | — |
| 166 | Portal Hat | Hat | seeded | — | — |
| 167 | Present Hat | Hat | seeded | — | — |
| 168 | Redstoner's Hat | Hat | seeded | — | — |
| 169 | Safe N' Sound | Hat | seeded | — | — |
| 170 | Shady Baguette | Hat | seeded | — | — |
| 171 | Sheep Mask | Hat | seeded | — | — |
| 172 | Sheep Mask (Old) | Hat | seeded | — | — |
| 173 | Shrek Beanie | Hat | seeded | — | — |
| 174 | Skycrane | Hat | seeded | — | — |
| 175 | Skyrim Hat | Hat | seeded | — | — |
| 176 | Slime Hat | Hat | seeded | — | — |
| 177 | Small Dog | Hat | seeded | — | — |
| 178 | Solar Helmet | Hat | seeded | — | — |
| 179 | Sombrero | Hat | seeded | — | — |
| 180 | Squid | Hat | seeded | — | — |
| 181 | Squid Mask | Hat | seeded | — | — |
| 182 | Squid Mask (Old) | Hat | seeded | — | — |
| 183 | Stainless Pot | Hat | seeded | — | — |
| 184 | Steve Mask | Hat | seeded | — | — |
| 185 | Straw Hat | Hat | seeded | — | — |
| 186 | T-Rex | Hat | seeded | — | — |
| 187 | Tardis | Hat | seeded | — | — |
| 188 | TentaCool | Hat | seeded | — | — |
| 189 | The Crown of the Ice King | Hat | seeded | — | — |
| 190 | The Lever | Hat | seeded | — | — |
| 191 | The Prick | Hat | seeded | — | — |
| 192 | This Is My Happy Face | Hat | seeded | — | — |
| 193 | Top Hat | Hat | seeded | — | — |
| 194 | Towering Pillar Of Hats | Hat | seeded | — | — |
| 195 | Trail Mix Mascot | Hat | seeded | — | — |
| 196 | Treehat | Hat | seeded | — | — |
| 197 | Turkey Hat | Hat | seeded | — | — |
| 198 | Twilight Squirrel | Hat | seeded | — | — |
| 199 | Universe Pumpkin | Hat | seeded | — | — |
| 200 | Upside Down Hat | Hat | seeded | — | — |
| 201 | Ushanka | Hat | seeded | — | — |
| 202 | Viking Hat | Hat | seeded | — | — |
| 203 | Villager Mask | Hat | seeded | — | — |
| 204 | Villager Mask (Old) | Hat | seeded | — | — |
| 205 | Welding Helmet | Hat | seeded | — | — |
| 206 | White Llama Mask | Hat | seeded | — | — |
| 207 | Winter Cap | Hat | seeded | — | — |
| 208 | WitherBoss | Hat | seeded | — | — |
| 209 | Wizard Hat | Hat | seeded | — | — |
| 210 | Wolf Mask | Hat | seeded | — | — |
| 211 | Wolf Mask (Old) | Hat | seeded | — | — |
| 212 | Woodhat | Hat | seeded | — | — |
| 213 | Zombie Villager Mask | Hat | seeded | — | — |
| 214 | (P) Butcher | Accessory | seeded | — | Villager Mask |
| 215 | (P) Butcher Zombie | Accessory | seeded | — | Zombie Villager Mask |
| 216 | (P) Cartographer | Accessory | seeded | — | Villager Mask |
| 217 | (P) Cartographer Zombie | Accessory | seeded | — | Zombie Villager Mask |
| 218 | (P) Farmer | Accessory | seeded | — | Villager Mask |
| 219 | (P) Fisherman | Accessory | seeded | — | Villager Mask |
| 220 | (P) Fisherman Zombie | Accessory | seeded | — | Zombie Villager Mask |
| 221 | (P) Fletcher | Accessory | seeded | — | Villager Mask |
| 222 | (P) Fletcher Zombie | Accessory | seeded | — | Zombie Villager Mask |
| 223 | (P) Librarian | Accessory | seeded | — | Villager Mask |
| 224 | (P) Librarian Zombie | Accessory | seeded | — | Zombie Villager Mask |
| 225 | (P) Shepherd | Accessory | seeded | — | Villager Mask |
| 226 | (P) Shepherd Zombie | Accessory | seeded | — | Zombie Villager Mask |
| 227 | (P) Weaponsmith | Accessory | seeded | — | Villager Mask |
| 228 | (P) Weaponsmith Zombie | Accessory | seeded | — | Zombie Villager Mask |
| 229 | (T) Deser | Accessory | seeded | — | Villager Mask |
| 230 | (T) Desert Zombie | Accessory | seeded | — | Zombie Villager Mask |
| 231 | (T) Savanna | Accessory | seeded | — | Villager Mask |
| 232 | (T) Savanna Zombie | Accessory | seeded | — | Zombie Villager Mask |
| 233 | (T) Snow | Accessory | seeded | — | Villager Mask |
| 234 | (T) Snow Zombie | Accessory | seeded | — | Zombie Villager Mask |
| 235 | (T) Swamp | Accessory | seeded | — | Villager Mask |
| 236 | (T) Swamp Zombie | Accessory | seeded | — | Zombie Villager Mask |
| 237 | (TP) Armorer | Accessory | seeded | — | Villager Mask |
| 238 | (TP) Armorer Zombie | Accessory | seeded | — | Zombie Villager Mask |
| 239 | Alex Mask | Accessory | seeded | — | Steve Mask |
| 240 | All Black Cat Mask | Accessory | seeded | — | Black Cat Mask |
| 241 | Angry Bee Mask | Accessory | seeded | — | Bee Mask |
| 242 | Angry Bee Mask (Nectar) | Accessory | seeded | — | Bee Mask |
| 243 | Angry Wolf Mask | Accessory | seeded | — | Wolf Mask |
| 244 | Angry Wolf Mask (Old) | Accessory | seeded | — | Wolf Mask (Old) |
| 245 | Arrowed Top Hat | Accessory | seeded | — | Top Hat |
| 246 | Axe | Accessory | seeded | — | Woodhat |
| 247 | Back Prick | Accessory | seeded | — | The Prick |
| 248 | Bat Mask | Accessory | seeded | — | Sheep Mask |
| 249 | Bat Mask (Old) | Accessory | seeded | — | Sheep Mask (Old) |
| 250 | Beard | Accessory | seeded | — | Abraham Lincoln Hat |
| 251 | Bee Mask (Nectar) | Accessory | seeded | — | Bee Mask |
| 252 | Blaze Mask | Accessory | seeded | — | Steve Mask |
| 253 | Blaze Mask (Old) | Accessory | seeded | — | Steve Mask |
| 254 | Blood Splatter | Accessory | seeded | — | Pickaxe in Head |
| 255 | Bowl Hat Top | Accessory | seeded | — | Flat Hat |
| 256 | Breadfish | Accessory | seeded | — | Bread |
| 257 | British Shorthair Cat Mask | Accessory | seeded | — | Black Cat Mask |
| 258 | Brown Llama Mask | Accessory | seeded | — | White Llama Mask |
| 259 | Brown Llama Mask (Masked) | Accessory | seeded | — | White Llama Mask |
| 260 | Brown Llama Mask (Masked) (Old) | Accessory | seeded | — | Llama Mask |
| 261 | Brown Llama Mask (Old) | Accessory | seeded | — | Llama Mask |
| 262 | Brown Mooshroom Mask | Accessory | seeded | — | Steve Mask |
| 263 | Brown Rabbit Mask | Accessory | seeded | — | Black Rabbit Mask |
| 264 | Brown Rabbit Mask (Old) | Accessory | seeded | — | Black Rabbit Mask (Old) |
| 265 | Caerbannog Rabbit Mask | Accessory | seeded | — | Black Rabbit Mask |
| 266 | Caerbannog Rabbit Mask (Old) | Accessory | seeded | — | Black Rabbit Mask (Old) |
| 267 | Cake | Accessory | seeded | — | PetRock |
| 268 | Cake Hat | Accessory | seeded | — | Bowler Hat |
| 269 | Calico Cat Mask | Accessory | seeded | — | Black Cat Mask |
| 270 | Cave Spider Mask | Accessory | seeded | — | Steve Mask |
| 271 | Cave Spider Mask (Old) | Accessory | seeded | — | Steve Mask |
| 272 | Charged Vex Mask | Accessory | seeded | — | Steve Mask |
| 273 | Charged Vex Mask (Old) | Accessory | seeded | — | Steve Mask |
| 274 | Classic Rock | Accessory | seeded | — | Portable Jukebox |
| 275 | Cluckshroom Mask | Accessory | seeded | — | Chicken Mask |
| 276 | Comb | Accessory | seeded | — | Fro Hat |
| 277 | Cow Mask | Accessory | seeded | — | Steve Mask |
| 278 | Cow Mask (Old) | Accessory | seeded | — | Steve Mask |
| 279 | Cracks | Accessory | seeded | — | Anvilhead |
| 280 | Creamy Llama Mask | Accessory | seeded | — | White Llama Mask |
| 281 | Creamy Llama Mask (Masked) | Accessory | seeded | — | White Llama Mask |
| 282 | Creamy Llama Mask (Masked) (Old) | Accessory | seeded | — | Llama Mask |
| 283 | Creamy Llama Mask (Old) | Accessory | seeded | — | Llama Mask |
| 284 | Creeper | Accessory | seeded | — | PetRock |
| 285 | Creeper Mask | Accessory | seeded | — | Steve Mask |
| 286 | Curious Ear | Accessory | seeded | — | Clip on Rabbit Ears |
| 287 | Drinking Straw | Accessory | seeded | — | Top Hat → Soda Top |
| 288 | Dropping Companion Cube | Accessory | seeded | — | Portal Hat → Looping Portals |
| 289 | Dropping Weighted Cube | Accessory | seeded | — | Portal Hat → Looping Portals |
| 290 | Drowned Mask | Accessory | seeded | — | Steve Mask |
| 291 | Elder Guardian Mask | Accessory | seeded | — | Sheep Mask |
| 292 | Elder Guardian Mask (Old) | Accessory | seeded | — | Sheep Mask (Old) |
| 293 | Ender Chest | Accessory | seeded | — | Chest |
| 294 | Enderman Mask | Accessory | seeded | — | Steve Mask |
| 295 | Extended Antenna | Accessory | seeded | — | 1980s is Calling |
| 296 | Extended Piston | Accessory | seeded | — | Pistontop |
| 297 | Faith Plate | Accessory | seeded | — | Portal Hat |
| 298 | Faithful Companion Cube | Accessory | seeded | — | Portal Hat → Faith Plate |
| 299 | Fez Sideways | Accessory | seeded | — | Fez |
| 300 | First Finger | Accessory | seeded | — | Glove World |
| 301 | First Hat Stack | Accessory | seeded | — | Towering Pillar Of Hats |
| 302 | Fish | Accessory | seeded | — | Cute Ocelot Hat |
| 303 | Flower 1 | Accessory | seeded | — | Upside Down Hat |
| 304 | Flower 2 | Accessory | seeded | — | Upside Down Hat |
| 305 | Flower 3 | Accessory | seeded | — | Upside Down Hat |
| 306 | Flower 4 | Accessory | seeded | — | Upside Down Hat |
| 307 | Flying Companion Cube | Accessory | seeded | — | Portal Hat → Top Portal Hat |
| 308 | Flying Pig Hat | Accessory | seeded | — | Pig Hat |
| 309 | Flying Weighted Cube | Accessory | seeded | — | Portal Hat → Top Portal Hat |
| 310 | Front Prick | Accessory | seeded | — | The Prick |
| 311 | Furry Ears | Accessory | seeded | — | Furry Hat |
| 312 | Ghast Mask | Accessory | seeded | — | Steve Mask |
| 313 | Ghast Mask (Old) | Accessory | seeded | — | Steve Mask |
| 314 | Goggles | Accessory | seeded | — | PahiHat |
| 315 | Gold Rabbit Mask | Accessory | seeded | — | Black Rabbit Mask |
| 316 | Gold Rabbit Mask (Old) | Accessory | seeded | — | Black Rabbit Mask (Old) |
| 317 | Gray Llama Mask | Accessory | seeded | — | White Llama Mask |
| 318 | Gray Llama Mask (Masked) | Accessory | seeded | — | White Llama Mask |
| 319 | Gray Llama Mask (Masked) (Old) | Accessory | seeded | — | Llama Mask |
| 320 | Gray Llama Mask (Old) | Accessory | seeded | — | Llama Mask |
| 321 | Gray Tabby Cat Mask | Accessory | seeded | — | Black Cat Mask |
| 322 | Guardian Mask | Accessory | seeded | — | Sheep Mask |
| 323 | Guardian Mask (Old) | Accessory | seeded | — | Sheep Mask (Old) |
| 324 | Handle | Accessory | seeded | — | Stainless Pot |
| 325 | Head Lamp | Accessory | seeded | — | Miner Hat |
| 326 | Helicopter Hat | Accessory | seeded | — | Bright Hat |
| 327 | Hissing Hat | Accessory | seeded | — | PlatformHead |
| 328 | Hotdog Hotdog | Accessory | seeded | — | Hot Dogger |
| 329 | Husk Mask | Accessory | seeded | — | Steve Mask |
| 330 | Husk Mask (Old) | Accessory | seeded | — | Steve Mask |
| 331 | Illager Mask | Accessory | seeded | — | Villager Mask |
| 332 | Illager Mask (Old) | Accessory | seeded | — | Villager Mask (Old) |
| 333 | Illusioner Mask | Accessory | seeded | — | Villager Mask |
| 334 | Illusioner Mask (Old) | Accessory | seeded | — | Villager Mask (Old) |
| 335 | Iron Golem Mask | Accessory | seeded | — | Villager Mask |
| 336 | Iron Golem Mask (Old) | Accessory | seeded | — | Villager Mask (Old) |
| 337 | Italian Plumber's Sibling | Accessory | seeded | — | Italian Plumber |
| 338 | Jar o' Brain | Accessory | seeded | — | Brain |
| 339 | Jellie Cat Mask | Accessory | seeded | — | Black Cat Mask |
| 340 | King Of The Levers | Accessory | seeded | — | The Lever |
| 341 | Left Gas Filter | Accessory | seeded | — | Mr.Hazard's Mask |
| 342 | Left Head | Accessory | seeded | — | WitherBoss |
| 343 | Left Horn | Accessory | seeded | — | Skyrim Hat |
| 344 | Left Horn | Accessory | seeded | — | Viking Hat |
| 345 | Left Prick | Accessory | seeded | — | The Prick |
| 346 | Lever-Gasm | Accessory | seeded | — | The Lever → The Back Lever |
| 347 | Lever-Splosion Left | Accessory | seeded | — | The Lever → The Left Lever |
| 348 | Lever-Splosion Right | Accessory | seeded | — | The Lever → The Right Lever |
| 349 | Literal Cat in the Hat | Accessory | seeded | — | Cat in the Hat |
| 350 | Llama Mask (Masked) | Accessory | seeded | — | Llama Mask |
| 351 | Looping Portals | Accessory | seeded | — | Portal Hat |
| 352 | Magma Cube Mask | Accessory | seeded | — | Steve Mask |
| 353 | Magma Cube Mask (Old) | Accessory | seeded | — | Steve Mask |
| 354 | Marx Glasses | Accessory | seeded | — | Glasses |
| 355 | Mini Minecart | Accessory | seeded | — | Mini Rail |
| 356 | Minigun | Accessory | seeded | — | Top Hat → One Man Army |
| 357 | Missed Arrow | Accessory | seeded | — | AppleHat |
| 358 | Missile Launcher | Accessory | seeded | — | Top Hat → One Man Army |
| 359 | ModJam Hat | Accessory | seeded | — | Top Hat |
| 360 | Moobloom Mask | Accessory | seeded | — | Steve Mask |
| 361 | Moviemaker's Heavy Duty Light Rig | Accessory | seeded | — | Moviemaker's Beginner Setup |
| 362 | Moviemaker's Lightweight Portable Boom Mic | Accessory | seeded | — | Moviemaker's Beginner Setup |
| 363 | Mr. Bubbles | Accessory | seeded | — | Squid |
| 364 | Muddy Pig Mask | Accessory | seeded | — | Steve Mask |
| 365 | No Lever Here | Accessory | seeded | — | The Lever |
| 366 | Noteblock Attachment | Accessory | seeded | — | Redstoner's Hat |
| 367 | Nyan Ears | Accessory | seeded | — | Nyan Hat |
| 368 | Ocelot Mask | Accessory | seeded | — | Black Cat Mask |
| 369 | Ocelot Mask (Old) | Accessory | seeded | — | Black Cat Mask (Old) |
| 370 | One Man Army | Accessory | seeded | — | Top Hat |
| 371 | Open Top Hat | Accessory | seeded | — | Top Hat |
| 372 | Party Blower | Accessory | seeded | — | Party Hat |
| 373 | Persian Cat Mask | Accessory | seeded | — | Black Cat Mask |
| 374 | Pig Mask | Accessory | seeded | — | Steve Mask |
| 375 | Pig Mask (Old) | Accessory | seeded | — | Steve Mask |
| 376 | Pig Nose | Accessory | seeded | — | Pig Ears |
| 377 | Pool Giraffe | Accessory | seeded | — | Pool Toy Hat |
| 378 | Pufferfish Mask | Accessory | seeded | — | Steve Mask |
| 379 | Purple Cat Mask | Accessory | seeded | — | Black Cat Mask |
| 380 | Pyro's Top Hat | Accessory | seeded | — | Top Hat → Open Top Hat |
| 381 | Rabbit in a Hat | Accessory | seeded | — | Upside Down Hat |
| 382 | Raccoonhat | Accessory | seeded | — | Coonskin Cap |
| 383 | Ragdoll Cat Mask | Accessory | seeded | — | Black Cat Mask |
| 384 | Ravager Mask | Accessory | seeded | — | Villager Mask |
| 385 | Red Cat Mask | Accessory | seeded | — | Black Cat Mask (Old) |
| 386 | Red Mooshroom Mask | Accessory | seeded | — | Steve Mask |
| 387 | Red Mooshroom Mask (Old) | Accessory | seeded | — | Steve Mask |
| 388 | Redstone Torch Attachment | Accessory | seeded | — | Redstoner's Hat |
| 389 | Right Gas Filter | Accessory | seeded | — | Mr.Hazard's Mask |
| 390 | Right Head | Accessory | seeded | — | WitherBoss |
| 391 | Right Horn | Accessory | seeded | — | Skyrim Hat |
| 392 | Right Horn | Accessory | seeded | — | Viking Hat |
| 393 | Right Prick | Accessory | seeded | — | The Prick |
| 394 | Salt Rabbit Mask | Accessory | seeded | — | Black Rabbit Mask |
| 395 | Salt Rabbit Mask (Old) | Accessory | seeded | — | Black Rabbit Mask (Old) |
| 396 | Santa Hat | Accessory | seeded | — | PetRock |
| 397 | Scumbag Stevehaler | Accessory | seeded | — | Inhaler |
| 398 | Second Finger | Accessory | seeded | — | Glove World |
| 399 | Second Hat Stack | Accessory | seeded | — | Towering Pillar Of Hats → First Hat Stack |
| 400 | Second Soda | Accessory | seeded | — | Top Hat → Soda Top |
| 401 | Shooting Ghast Mask | Accessory | seeded | — | Steve Mask |
| 402 | Shooting Ghast Mask (Old) | Accessory | seeded | — | Steve Mask |
| 403 | Shulker Mask | Accessory | seeded | — | Sheep Mask |
| 404 | Siamese Cat Mask | Accessory | seeded | — | Black Cat Mask |
| 405 | Siamese Cat Mask (Old) | Accessory | seeded | — | Black Cat Mask (Old) |
| 406 | Skeleton Mask | Accessory | seeded | — | Steve Mask |
| 407 | Skeleton Mask (Old) | Accessory | seeded | — | Steve Mask |
| 408 | Slime Mask | Accessory | seeded | — | Steve Mask |
| 409 | Slime Mask (Old) | Accessory | seeded | — | Steve Mask |
| 410 | Slowpoke101 | Accessory | seeded | — | PetRock |
| 411 | Smooth Jazz | Accessory | seeded | — | Portable Jukebox |
| 412 | Snow Golem Mask | Accessory | seeded | — | Steve Mask |
| 413 | Snow Golem Mask (Old) | Accessory | seeded | — | Steve Mask |
| 414 | Soda Top | Accessory | seeded | — | Top Hat |
| 415 | Spider Mask | Accessory | seeded | — | Steve Mask |
| 416 | Spider Mask (Old) | Accessory | seeded | — | Steve Mask |
| 417 | Steve Mask (Old) | Accessory | seeded | — | Steve Mask |
| 418 | Stray Mask | Accessory | seeded | — | Steve Mask |
| 419 | Stray Mask (Old) | Accessory | seeded | — | Steve Mask |
| 420 | Sunglasses | Accessory | seeded | — | Glasses |
| 421 | SuperPig | Accessory | seeded | — | Pig Hat |
| 422 | Suspicious Hat | Accessory | seeded | — | Top Hat |
| 423 | Swag | Accessory | seeded | — | Cap |
| 424 | Tabby Cat Mask | Accessory | seeded | — | Black Cat Mask |
| 425 | Tall Hat | Accessory | seeded | — | Trail Mix Mascot |
| 426 | Tamed Wolf Mask | Accessory | seeded | — | Wolf Mask |
| 427 | Tamed Wolf Mask (Old) | Accessory | seeded | — | Wolf Mask (Old) |
| 428 | The Activated Lever | Accessory | seeded | — | The Lever |
| 429 | The Back Activated Lever | Accessory | seeded | — | The Lever → The Back Lever |
| 430 | The Back Horizontal Activated Lever | Accessory | seeded | — | The Lever → The Back Horizontal Lever |
| 431 | The Back Horizontal Lever | Accessory | seeded | — | The Lever → The Back Lever |
| 432 | The Back Lever | Accessory | seeded | — | The Lever |
| 433 | The Clapper | Accessory | seeded | — | Shrek Beanie |
| 434 | The Left Activated Lever | Accessory | seeded | — | The Lever → The Left Lever |
| 435 | The Left Lever | Accessory | seeded | — | The Lever |
| 436 | The Left Vertical Activated Lever | Accessory | seeded | — | The Lever → The Left Vertical Lever |
| 437 | The Left Vertical Lever | Accessory | seeded | — | The Lever → The Left Lever |
| 438 | The Right Activated Lever | Accessory | seeded | — | The Lever → The Right Lever |
| 439 | The Right Lever | Accessory | seeded | — | The Lever |
| 440 | The Right Vertical Activated Lever | Accessory | seeded | — | The Lever → The Right Vertical Lever |
| 441 | The Right Vertical Lever | Accessory | seeded | — | The Lever → The Right Lever |
| 442 | The Sideways Activated Lever | Accessory | seeded | — | The Lever → The Sideways Lever |
| 443 | The Sideways Lever | Accessory | seeded | — | The Lever |
| 444 | Third Finger | Accessory | seeded | — | Glove World |
| 445 | This Is My Not-So-Happy Face | Accessory | seeded | — | This Is My Happy Face |
| 446 | Thumb | Accessory | seeded | — | Glove World |
| 447 | Toast Rabbit Mask | Accessory | seeded | — | Black Rabbit Mask |
| 448 | Toast Rabbit Mask (Old) | Accessory | seeded | — | Black Rabbit Mask (Old) |
| 449 | Top Hat | Accessory | seeded | — | Pistontop → Extended Piston |
| 450 | Top Hat | Accessory | seeded | — | Squid |
| 451 | Top Portal Hat | Accessory | seeded | — | Portal Hat |
| 452 | Turtle's Hideout | Accessory | seeded | — | Top Hat → Open Top Hat |
| 453 | Tusks | Accessory | seeded | — | Cute Walrus |
| 454 | Vex Mask | Accessory | seeded | — | Steve Mask |
| 455 | Vex Mask (Old) | Accessory | seeded | — | Steve Mask |
| 456 | Wandering Trader Mask | Accessory | seeded | — | Villager Mask |
| 457 | Wannabe DJ | Accessory | seeded | — | Portable Jukebox |
| 458 | We Hat Liftoff! | Accessory | seeded | — | Skycrane |
| 459 | Weighted Cube | Accessory | seeded | — | Portal Hat |
| 460 | White Cat Mask | Accessory | seeded | — | Black Cat Mask |
| 461 | White Llama Mask (Masked) | Accessory | seeded | — | White Llama Mask |
| 462 | White Llama Mask (Masked) (Old) | Accessory | seeded | — | Llama Mask |
| 463 | White Llama Mask (Old) | Accessory | seeded | — | Llama Mask |
| 464 | White Rabbit Mask | Accessory | seeded | — | Black Rabbit Mask |
| 465 | White Rabbit Mask (Old) | Accessory | seeded | — | Black Rabbit Mask (Old) |
| 466 | White Splotched Rabbit Mask | Accessory | seeded | — | Black Rabbit Mask |
| 467 | White Splotched Rabbit Mask (Old) | Accessory | seeded | — | Black Rabbit Mask (Old) |
| 468 | Witch Mask | Accessory | seeded | — | Villager Mask |
| 469 | Witch Mask (Old) | Accessory | seeded | — | Villager Mask (Old) |
| 470 | With A Chance Of Rain | Accessory | seeded | — | Cloudy Overhead |
| 471 | With Actual Hotdog | Accessory | seeded | — | Hot Dogger |
| 472 | Wither Middle Mask | Accessory | seeded | — | Steve Mask |
| 473 | Wither Middle Mask (Invulnerable) | Accessory | seeded | — | Steve Mask |
| 474 | Wither Side Mask | Accessory | seeded | — | Sheep Mask |
| 475 | Wither Side Mask (Invulnerable) | Accessory | seeded | — | Sheep Mask |
| 476 | Wither Skeleton Mask | Accessory | seeded | — | Steve Mask |
| 477 | Wither Skeleton Mask (Old) | Accessory | seeded | — | Steve Mask |
| 478 | Zombie Butcher Villager Mask (Old) | Accessory | seeded | — | Villager Mask (Old) |
| 479 | Zombie Farmer Villager Mask (Old) | Accessory | seeded | — | Villager Mask (Old) |
| 480 | Zombie Librarian Villager Mask (Old) | Accessory | seeded | — | Villager Mask (Old) |
| 481 | Zombie Mask | Accessory | seeded | — | Steve Mask |
| 482 | Zombie Mask (Old) | Accessory | seeded | — | Steve Mask |
| 483 | Zombie Pigman Mask | Accessory | seeded | — | Steve Mask |
| 484 | Zombie Pigman Mask (Old) | Accessory | seeded | — | Steve Mask |
| 485 | Zombie Priest Villager Mask (Old) | Accessory | seeded | — | Villager Mask (Old) |
| 486 | Zombie Smith Villager Mask (Old) | Accessory | seeded | — | Villager Mask (Old) |
| 487 | Zombie Villager Mask (Old) 1 | Accessory | seeded | — | Villager Mask (Old) |
| 488 | Zombie Villager Mask (Old) 2 | Accessory | seeded | — | Villager Mask (Old) |
