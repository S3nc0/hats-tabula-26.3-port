# Q3 Pipeline Review: `:hats-data` & `TblWriter` Fixed-Timestamp Change

- **Reviewer**: HYDROGEN
- **Author**: OPUS
- **Reviewed Scope**: `hats-data/**` (`HatSpec`, `SpecSpace`, `HatBuilder`, `HatLimits`, `HatValidator`, `HatPreview`, `HatsData`, `build.gradle`) and `tabula-format` commit `c090e9f` (`TblWriter.java`)
- **Ground Truth Checked**: `reference/hats-tabula-modern-ui-100-hats-prompt.md` (§4.1), `docs/HAT_PLAN.md`, `docs/HAT_AUDIT.md` (§2), `reference/decompiled/mc/net/minecraft/client/model/geom/ModelPart.java`, `hats/src/client/java/ichunport/hats/client/model/HatModelCache.java`, `hats/src/client/java/ichunport/hats/client/layer/LayerHat.java`
- **Build & Tests**: `./gradlew :hats-data:build` passes with 0 warnings (62 tests total: 7 existing + 55 added; 58 passing, 4 `@Disabled` bug reproductions). `./gradlew :tabula-format:test` passes.

---

## Summary of Findings

| ID | Severity | Location | Summary |
|---|---|---|---|
| **BUG-1** | `bug` | `hats-data/src/main/java/ichunport/hats/data/HatBuilder.java:160-175` | `packUvs` infinite-loops when `rowH == 0` and explicit `uv` placements block row `y`. |
| **BUG-2** | `bug` | `hats-data/src/main/java/ichunport/hats/data/HatValidator.java:285`, `HatLimits.java:41` | `HatValidator.checkFaces` uses `String.contains` on space-separated `FILL_TYPES`, accepting substrings such as `"sol"` or `""`. |
| **BUG-3** | `bug` | `hats-data/src/main/java/ichunport/hats/data/HatValidator.java:61,66` | Default-locale `.toLowerCase()` misses duplicate/bundled name collisions (e.g. `"Inhaler"` vs `"inhaler"`) under Turkish locale (`tr-TR`). |
| **BUG-4** | `bug` | `hats-data/src/main/java/ichunport/hats/data/HatPreview.java:63-67,136` | Reference head is drawn first without `LayerHat`'s `1.005F` scale and `z <= depth[i]` drops ties, hiding valid hat cubes flush with the head (`z = 4`, `x = ±4`). |
| **RISK-1** | `risk` | `hats-data/src/main/java/ichunport/hats/data/HatBuilder.java:62,81` | Emits `hats-lang-key:` which `HatNotes.parse` (`tabula-format`) does not yet recognize, causing `HatResourceHandler` to log warnings on load until `HatNotes` is updated. |
| **RISK-2** | `risk` | `hats-data/src/main/java/ichunport/hats/data/HatPreview.java:249-257`, `HatsData.java:178` | `HatPreview.views` renders all accessories together with the base hat without hiding `hideParentParts` cubes. |
| **RISK-3** | `risk` | `hats-data/src/main/java/ichunport/hats/data/HatPreview.java:150-155` | Software rasteriser drops pixels with `alpha < 128` and forces `alpha >= 128` to opaque, diverging from `LayerHat`'s `entityTranslucentCull` blending. |
| **RISK-4** | `risk` | `hats-data/src/main/java/ichunport/hats/data/HatValidator.java:130-139` | Validator checks `TIER_CUBES` and max `TIER_ACCESSORIES`, but does not enforce `HAT_PLAN.md` tier table mins (Epic/Legendary min accessories), palette colour counts, or per-tier fill-type limits. |
| **RISK-5** | `risk` | `hats-data/build.gradle:16,29` | `inputs.dir(specsDir)` lacks `.optional()`, so `:hats-data:validateHats` fails in Gradle before `HatsData` runs whenever `hats-data/specs` does not exist yet. |
| **NIT-1** | `nit` | `hats-data/src/main/java/ichunport/hats/data/HatValidator.java:195,228,247,295-327` | Missing validation for `c.uv()` array length (`!= 2`), `direction`, `period > 0`, `NaN` bounds, and null list elements. |
| **NIT-2** | `nit` | `hats-data/src/main/java/ichunport/hats/data/HatBuilder.java:126,133` | Negating `0.0F` writes `-0.0` for `rotPY`/`rotPZ`/`rotAY`/`rotAZ` in `model.json` when `pivot`/`rotation` are zero or null. |
| **NIT-3** | `nit` | `hats-data/src/main/java/ichunport/hats/data/HatSpec.java:29`, `HatBuilder.java:52` | `HatSpec.pools` is a `List<String>` but `HatBuilder` writes only `poolsOrDefault().getFirst()` because `.tbl` `HatNotes` supports one `hats-pool:`. |

---

## Detailed Findings

### [BUG-1] Infinite loop in `HatBuilder.packUvs` when `rowH == 0` and explicit UVs block row `y`
- **Severity**: `bug`
- **Location**: `hats-data/src/main/java/ichunport/hats/data/HatBuilder.java:160-175`
- **Details**: `packUvs` pre-marks explicit `c.uv()` rectangles in `used`, then shelf-packs the remaining cubes starting at `x = 0, y = 0, rowH = 0`. When no auto-packed cube has been placed on row `y` yet (`rowH == 0`) and explicit UVs prevent the next cube of width `net[0]` from fitting at any `x` in `0 .. texW - net[0]`, the wrap branch `if(x + net[0] > texW)` executes `x = 0; y += rowH; rowH = 0;` — adding `0` to `y` and looping forever.
- **Confirmation**: Confirmed by running `HatPackingAndDeterminismTest.packUvsDoesNotHangWhenExplicitUvBlocksRowWithZeroRowH` (32x32 texture, explicit `[0,0]` net of width 32 + auto-packed cube), which hung past the 1s timeout until cancelled; marked `@Disabled("bug: packUvs infinite-loops when rowH == 0 and explicit UVs block row y")`.

### [BUG-2] `HatValidator.checkFaces` uses `String.contains` on space-delimited `HatLimits.FILL_TYPES`
- **Severity**: `bug`
- **Location**: `hats-data/src/main/java/ichunport/hats/data/HatValidator.java:285`, `hats-data/src/main/java/ichunport/hats/data/HatLimits.java:41`
- **Details**: `HatLimits.FILL_TYPES` is `"solid gradient stripes checker noise pixels"`, and `HatValidator.checkFaces` tests `!HatLimits.FILL_TYPES.contains(rule.type())`. Any substring such as `"sol"`, `"grad"`, `"noise pixels"`, `" "`, or `""` passes `checkFaces`. With 2 colours, `checkFaces` reports zero errors; `"sol"` is only caught later if `roundTrip` runs (`"can't build: unknown fill type sol"`), and if another error is present in the spec, `roundTrip` is skipped (`HatValidator.java:71`) so the bad fill type is never reported.
- **Confirmation**: Confirmed by `HatValidatorRulesTest.substringFillTypeMustFailCheckFaces` (asserting `"unknown fill type 'sol'"` fails with `"can't build: unknown fill type sol"` instead); marked `@Disabled("bug: HatValidator uses String.contains on FILL_TYPES so substrings like 'sol' bypass checkFaces")`.

### [BUG-3] Locale-sensitive `.toLowerCase()` in `HatValidator.validate` misses collisions
- **Severity**: `bug`
- **Location**: `hats-data/src/main/java/ichunport/hats/data/HatValidator.java:61,66`
- **Details**: `HatValidator` normalizes display names with `name.toLowerCase()` (JVM default locale), whereas `HatsData.bundledNames` (`HatsData.java:128`) uses `n.toLowerCase(Locale.ROOT)`. Under Turkish locale (`tr-TR`), `"Inhaler".toLowerCase()` produces `"\u0131nhaler"` (`ınhaler`), which does not match `"inhaler"` in `bundledNames` and does not collide with `"inhaler"` in `names`.
- **Confirmation**: Confirmed by `HatValidatorRulesTest.bundledNameCollisionUnderTurkishLocale`, which passes `Locale.forLanguageTag("tr-TR")` and asserts `"already a bundled hat"` against `Set.of("inhaler")` and receives `[]` (0 errors); marked `@Disabled("bug: HatValidator uses default-locale toLowerCase(), missing collisions like 'Inhaler' under tr-TR")`.

### [BUG-4] `HatPreview` occludes valid hat cubes flush with the reference head (`z = 4` / `x = ±4`)
- **Severity**: `bug`
- **Location**: `hats-data/src/main/java/ichunport/hats/data/HatPreview.java:63-67,136` (vs `LayerHat.java:85,93-94`, `HatValidator.java:253`)
- **Details**: In-game, `LayerHat` lifts hats by `0.00225F` blocks and scales by `1.005F` so cubes touching the head (`x ∈ [-4, 4], y ∈ [-8, 0], z ∈ [-4, 4]`) render cleanly in front of the head. `HatValidator` permits flush cubes on the head surface (because `insideHead` checks strict interior `Math.abs(p[0]) < 4 - 1e-6` etc.). However, `HatPreview.render` draws `head()` first at scale `1.0`, draws hat models afterward at scale `1.0`, and rejects tie depths via `if(z <= depth[i]) continue;`, causing the reference head to hide flush headbands/goggles at `z = 4` or `x = ±4`.
- **Confirmation**: Confirmed by `HatPreviewTest.flushHeadbandAtZ4IsVisibleOverReferenceHead`: a red band at `from = [-4, -3, -4], size = [8, 2, 8]` renders as reference head hair `0xFF48382B` instead of `0xFFCC0000` in `View.FRONT`; marked `@Disabled("bug: HatPreview draws head first without 1.005x scale and drops z <= depth, hiding flush headbands")`.

### [RISK-1] `HatBuilder` emits `hats-lang-key:` before `HatNotes` parses it
- **Severity**: `risk`
- **Location**: `hats-data/src/main/java/ichunport/hats/data/HatBuilder.java:62,81` (vs `HatNotes.java:140-143`, `HatResourceHandler.java:261-265`)
- **Details**: `HatBuilder` writes `"hats-lang-key:" + nameKey` into `TblProject.notes()`. `HatValidator.roundTrip` passes because `TblReader` does not parse `notes`, but `HatNotes.parse` in `tabula-format` currently adds `"Unrecognized hat metadata note: hats-lang-key:..."` to `warnings()`, which `HatResourceHandler.readHat` logs as a `WARN` for every generated hat/accessory until `HatNotes` and the `hats` module are updated for `HAT_PLAN.md` lang-key support.
- **Confirmation**: Source inspection of `HatNotes.java:140-143` and `HatResourceHandler.java:261-265`.

### [RISK-2] `HatPreview.views` ignores `hideParentParts`
- **Severity**: `risk`
- **Location**: `hats-data/src/main/java/ichunport/hats/data/HatPreview.java:249-257`, `hats-data/src/main/java/ichunport/hats/data/HatsData.java:178` (vs `LayerHat.java:109-121`)
- **Details**: `HatPreview.views` renders the base hat and all accessories simultaneously without filtering out cubes listed in `AccessorySpec.hideParentParts()`. For hats whose accessories swap out parent cubes, the preview will draw overlapping parent and accessory cubes.
- **Confirmation**: Source inspection of `HatPreview.java:249-257` vs `LayerHat.java:109-121`.

### [RISK-3] `HatPreview` alpha threshold drops translucent details (`alpha < 128`)
- **Severity**: `risk`
- **Location**: `hats-data/src/main/java/ichunport/hats/data/HatPreview.java:150-155` (vs `LayerHat.java:127`)
- **Details**: Documented in `HatPreview`'s Javadoc (`lines 23-24`), the rasteriser skips `alpha < 128` and renders `alpha >= 128` fully opaque, whereas `LayerHat` uses `RenderTypes.entityTranslucentCull(texture)` with alpha blending. Hats planned with translucent panels (e.g. `hologram_ring`, `fishbowl_hat`, `snow_globe`) will preview as either invisible or opaque.
- **Confirmation**: Source inspection of `HatPreview.java:150-155` and `LayerHat.java:127`.

### [RISK-4] Tier detail table limits beyond cube counts and max accessories are not enforced by `HatValidator`
- **Severity**: `risk`
- **Location**: `hats-data/src/main/java/ichunport/hats/data/HatValidator.java:130-139`, `HatLimits.java:14-42` (vs `docs/HAT_PLAN.md:30-36`)
- **Details**: `HatValidator` enforces `TIER_CUBES` and `<= TIER_ACCESSORIES` (max 0/0/1/2/3), matching the "Hard limits" list (`HAT_PLAN.md:38-45`), but does not enforce the `HAT_PLAN.md:30-36` detail table's minimum accessories for Epic (1–2) and Legendary (1–3), per-tier palette colour counts (e.g. Common 2–3), or per-tier fill-type restrictions (e.g. Common: solid/outline/stripes only).
- **Confirmation**: Source inspection of `HatLimits.java:14-42` and `HatValidator.java:130-139`.

### [RISK-5] `:hats-data:validateHats` fails on Gradle input check when `hats-data/specs` does not exist
- **Severity**: `risk`
- **Location**: `hats-data/build.gradle:16,29`
- **Details**: `inputs.dir(specsDir)` is declared without `.optional()`, so Gradle rejects `:hats-data:validateHats` (and `:hats-data:generateHats` / `:hats-data:previewHats` which depend on it) when `hats-data/specs` has not been created yet, even though `HatsData.loadSpecs` (`HatsData.java:79-82`) handles a missing directory.
- **Confirmation**: Confirmed by running `./gradlew :hats-data:validateHats`, which failed with `Input file does not exist ... hats-data/specs`.

### [NIT-1] Minor validation gaps (`uv` length, `direction`, `period`, `NaN`, null elements)
- **Severity**: `nit`
- **Location**: `hats-data/src/main/java/ichunport/hats/data/HatValidator.java:195,228,247,295-327`, `HatBuilder.java:148,246-247`
- **Details**:
  - Explicit `c.uv()` with length != 2 causes `ArrayIndexOutOfBoundsException` in `HatBuilder.packUvs` instead of a validation error.
  - `FaceSpec.direction()` (anything != `"horizontal"` silently falls back to `"vertical"`) and `period <= 0` (silently clamped to `1`) are not validated.
  - `HatValidator.checkModel` checks `p[axis] < b[axis] - 1e-6 || p[axis] > b[axis + 3] + 1e-6`, which evaluates `false` for `NaN`.
  - Null entries inside `cubes`, `colors`, or `pixels` throw `NullPointerException` instead of adding a validation message.
- **Confirmation**: Source inspection.

### [NIT-2] Negated zero produces `-0.0` in generated `model.json`
- **Severity**: `nit`
- **Location**: `hats-data/src/main/java/ichunport/hats/data/HatBuilder.java:126,133`
- **Details**: `-p[1]`, `-p[2]`, `-r[1]`, `-r[2]` turn `0.0F` into `-0.0F` when `pivot`/`rotation` are `0` or `null`. Round-trip passes (`TblPart.equals` uses `Float.compare` and Gson preserves `"-0.0"`), though normalizing `-0.0F` to `0.0F` is cleaner.
- **Confirmation**: Source inspection of `HatBuilder.java:126,133`.

### [NIT-3] `HatSpec.pools` is a `List<String>` while `HatBuilder` writes only `getFirst()`
- **Severity**: `nit`
- **Location**: `hats-data/src/main/java/ichunport/hats/data/HatSpec.java:29`, `hats-data/src/main/java/ichunport/hats/data/HatBuilder.java:52`
- **Details**: `HatNotes` only stores a single `hats-pool:` string (`HatNotes.java:107-108`), so any additional entries in `HatSpec.pools` beyond index `0` are silently ignored.
- **Confirmation**: Source inspection of `HatSpec.java:29`, `HatBuilder.java:52`, and `HatNotes.java:107-108`.

---

## Verification Checklist Against Ground Truth

1. **Spec -> Model Space Mapping (`SpecSpace.java`, `HatBuilder.java:118-135`)**: **PASS**.
   - Spec space `(x, y, z)` maps to model space `(x, -y, -z)` (180° rotation about X, proper rotation $\det = +1$).
   - `TblBox` maps `[from, from+size]` to `pos = (fx, -(fy+h), -(fz+d))`, `dim = (w, h, d)`, `expand = (g, g, g)`.
   - `TblPart` maps `pivot` to `rotP = (px, -py, -pz)` and `rotation` to `rotA = (rx, -ry, -rz)` in the same X-then-Y-then-Z order (`ModelPart.translateAndRotate` uses `Quaternionf.rotationZYX(zRot, yRot, xRot)` = $R_z R_y R_x$, matching `SpecSpace.transform`'s `parent * T * Rz * Ry * Rx`).
   - Confirmed directly in `SpecSpaceAndModelTest.threeAxisRotatedChildCubeMatchesMinecraftModelPartMath`.
2. **Per-Face UV Placement & Orientation (`SpecSpace.java:153-168`)**: **PASS**.
   - Verified all 6 faces (`up` -> `Direction.DOWN`, `down` -> `Direction.UP` with `flipX=true` and inverted `v1..v0`, `front` -> `NORTH`, `back` -> `SOUTH`, `left` -> `WEST`, `right` -> `EAST`) directly against `ModelPart.Cube` (`ModelPart.java:279-319`) and `ModelPart.Polygon` (`ModelPart.java:361-364`).
   - Confirmed directly on an asymmetric `5x4x3` cube with 24 distinct corner colours in `SpecSpaceAndModelTest.everyFacePixelOrientationMatchesModelPartPolygonUvs`.
3. **UV Packing (`HatBuilder.java:138-208`)**: **BUG FOUND (BUG-1)**.
   - Normal shelf-packing and texture-too-small errors work cleanly (`HatPackingAndDeterminismTest`).
   - Fails with an infinite loop when `rowH == 0` and explicit UVs block the row (`HatPackingAndDeterminismTest.packUvsDoesNotHangWhenExplicitUvBlocksRowWithZeroRowH`, `@Disabled`).
4. **Validator Rules vs `HAT_PLAN.md` (`HatValidator.java`, `HatLimits.java`)**: **2 BUGS FOUND (BUG-2, BUG-3), 1 RISK (RISK-4)**.
   - All 41 existing rules in `HatValidator` verified individually in `HatValidatorRulesTest` (43 active tests passing).
   - `FILL_TYPES.contains` substring bug (BUG-2) and default-locale `toLowerCase()` bug (BUG-3) reproduced and `@Disabled`.
5. **Determinism (`TblWriter.java` `c090e9f`, `HatBuilder.java`, `HatsData.java`)**: **PASS** (generation) / **BUG-3** (validator).
   - `TblWriter.FIXED_TIME` (`2000-01-01T00:00`) via `ZipEntry.setTimeLocal` in both `TblWriter` and `HatsData.generate` is unaffected by wall-clock time and JVM `TimeZone`.
   - `HatsData.generate` uses `TreeMap`, `Locale.ROOT`, deterministic `SplittableRandom` hashing, and SHA-256/MD5 identifiers. Confirmed byte-identical across `(en-US, UTC)`, `(tr-TR, America/Los_Angeles)`, and `(ja-JP, Pacific/Kiritimati)` in `HatPackingAndDeterminismTest.generationIsIdenticalUnderDifferentLocaleAndTimeZone`.
6. **Preview Correctness (`HatPreview.java`)**: **1 BUG FOUND (BUG-4), 2 RISKS (RISK-2, RISK-3)**.
   - Camera projection (`View.ISO(-35, 30)`, `View.FRONT(0, 0)`), back-face culling, depth ordering among hat cubes, and Minecraft directional face shading (`1.0 / 0.8 / 0.6 / 0.5`) match `ModelPart` / `SpecSpace` (`HatPreviewTest`).
   - Flush cubes at `z = 4` / `x = ±4` are hidden by the reference head (BUG-4), `hideParentParts` is ignored (RISK-2), and `< 50%` alpha is dropped (RISK-3).

---

## `@Disabled` Bug Tests Added

All 4 real bugs have failing tests added first and marked `@Disabled("bug: ...")` so `:hats-data:build` remains green:
1. `HatPackingAndDeterminismTest#packUvsDoesNotHangWhenExplicitUvBlocksRowWithZeroRowH` — `@Disabled("bug: packUvs infinite-loops when rowH == 0 and explicit UVs block row y")`
2. `HatValidatorRulesTest#substringFillTypeMustFailCheckFaces` — `@Disabled("bug: HatValidator uses String.contains on FILL_TYPES so substrings like 'sol' bypass checkFaces")`
3. `HatValidatorRulesTest#bundledNameCollisionUnderTurkishLocale` — `@Disabled("bug: HatValidator uses default-locale toLowerCase(), missing collisions like 'Inhaler' under tr-TR")`
4. `HatPreviewTest#flushHeadbandAtZ4IsVisibleOverReferenceHead` — `@Disabled("bug: HatPreview draws head first without 1.005x scale and drops z <= depth, hiding flush headbands")`
