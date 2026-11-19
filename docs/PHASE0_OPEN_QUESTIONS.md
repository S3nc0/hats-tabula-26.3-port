# Phase 0 Open Questions & H-Risk Resolution Plans

This document catalogs every **High-Risk (H-Risk)** architectural item identified during the Phase 0 reconnaissance of Hats, Tabula, and iChunUtil. For each item, an actionable, step-by-step resolution plan is defined for **Phase 1** (once `./gradlew genSources` runs and the decompiled Minecraft 26.3 sources are available).

> [!IMPORTANT]
> **Gate 0 Requirement**: Every H-risk item cataloged below must have a concrete resolution plan. No item may remain `UNKNOWN` without an explicit investigation and verification strategy.

---

## High-Risk Item Index

| ID | Domain | Subsystem | Summary | Phase 1 Action |
|:---:|---|---|---|---|
| **H-01** | Rendering | Entity Render Layers | Decoupled 26.3 RenderState extraction vs live entity access | Search `LivingEntityRenderer` & inject render state |
| **H-02** | GUI / Input | SDL3 Focus Management | Missing `onTextInputFocusChange` breaks typing in custom text widgets | Hook focus reporting in `ElementTextField` |
| **H-03** | Rendering / VRAM | Dynamic Texture Allocation | GPU memory leaks from recolored HSB hat textures | Implement bounded LRU cache & F3+T reload purge |
| **H-04** | Persistence | Entity Attachments | Replacing 1.16 Forge Capabilities with Fabric Data Attachment API | Implement versioned `Codec` & attachment types |
| **H-05** | Networking | Custom Packet Payloads | Large project fragmentation and packet buffer limits | Restrict payload size & implement chunked streams |
| **H-06** | Model Anchoring | HeadInfo Geometry Rules | Evolution of vanilla mob model bone hierarchies | Audit decompiled entity model bone trees |
| **H-07** | Performance | Arbitrary Mesh Rendering | Draw call and matrix overhead from high-cube models (e.g. Lego Hat) | Profile batching & compile static vertex buffers |
| **H-08** | Security | Tabula Archive Parsing | Zip-Slip directory traversal and zip-bomb denial of service | Enforce canonical paths & strict extraction limits |

---

## Detailed Plans

### H-01: Decoupled Entity Rendering Architecture (`LivingEntityRenderState`)

#### The Problem
In 1.16.5 Forge, `LayerHat` extended `LayerRenderer` and directly inspected the live `LivingEntity` parameter passed into `render(...)`. It queried inventory, resolved HSB colorizers, dynamically computed matrices, and rendered `ModelHat`.
In Minecraft 26.3, the rendering engine has undergone an overhaul that **strictly decouples state extraction from draw submission**:
1. **Extraction Phase** (`extractRenderState`): Executed on the main thread (or pre-pass), copying visual properties from `LivingEntity` into a temporary `LivingEntityRenderState` object.
2. **Submission Phase** (`render`): Executed during drawing. The renderer receives only the `RenderState`, a `PoseStack`, and a `MultiBufferSource`. **The live `LivingEntity` is completely unavailable.**

Attempting to access a live entity during draw submission, or retaining references to dead/unloaded entities, causes concurrency faults and visual desync.

#### Phase 1 Resolution Plan
1. **Source Search Target**: Once `genSources` completes, search decompiled sources for:
   - `LivingEntityRenderer.extractRenderState`
   - `LivingEntityRenderState`
   - `net.minecraft.client.renderer.entity.layers.RenderLayer` (vanilla Mojang name; formerly `FeatureRenderer` in Yarn)
2. **Render State Extension**:
   - Create a duck-typing interface: `HatsRenderStateAccess` containing getters and setters for:
     - `String hatName`
     - `List<String> activeAccessories`
     - `float[] colorizerRGBA`
     - `float[] hsbValues`
     - `boolean isBaby`
     - `HeadInfo headInfo`
   - Apply a Fabric Mixin to `LivingEntityRenderState` implementing `HatsRenderStateAccess`.
3. **Extraction Hook**:
   - Mixin into `LivingEntityRenderer.extractRenderState(LivingEntity, S, float)`: Read the entity's hat attachment from `fabric-data-attachment-api-v1` and populate `HatsRenderStateAccess`.
4. **Submission Hook**:
   - In `LayerHat.render(PoseStack, MultiBufferSource, int, S, float, float)`, read state exclusively from `HatsRenderStateAccess`. Never reference entity instances.
5. **Feature Layer Registration**:
   - Search Fabric API sources jar for `LivingEntityFeatureRendererRegistrationCallback` (note: callback name may have changed in Mojang-named Fabric API; verify in Phase 1). Verify its registration signature and attach `LayerHat` to all registered living entity renderers.

---

### H-02: SDL3 Text Input Focus Management in BNS Custom GUI

#### The Problem
Minecraft 26.3 replaced GLFW with **SDL3** for windowing, display context, and OS input dispatch. Under SDL3, text composition and keyboard character routing are mediated by the OS input method editor (IME) and window focus state.
Vanilla text fields notify the engine when acquiring or losing focus. If a custom widget in a custom GUI framework (such as iChunUtil's BNS) fails to report focus changes:
- SDL3 text input events are discarded or sent to chat.
- Typing into Tabula property boxes (dimensions, rotations, part names) fails completely.

#### Phase 1 Resolution Plan
1. **Source Search Target**: Search decompiled 26.3 sources for:
   - `TextInputManager`
   - `onTextInputFocusChange`
   - References in `EditBox.java` / `AbstractWidget.java`
2. **Framework Integration**:
   - Inspect `me.ichun.mods.ichunutil.client.gui.bns.window.view.element.ElementTextField` and `ElementNumberInput`.
   - In `setFocused(boolean focused)`:
     ```java
     // Target pattern:
     Minecraft.getInstance().textInputManager().onTextInputFocusChange(this, focused);
     // Or for GuiEventListener:
     Minecraft.getInstance().onTextInputFocusChange(this, focused);
     ```
3. **Verification**:
   - Write an interactive GameTest or manual verification script in Tabula: click into every text field, type alphanumeric characters and symbols, press Backspace and Delete, and verify focus transfers cleanly without breaking OS input.

---

### H-03: Dynamic GPU Texture Allocation and Memory Leaks (`NativeImageTexture`)

#### The Problem
Hats supports live HSB recoloring of hats. In 1.16, `HatInfo` computed shifted pixels and registered a new `NativeImageTexture` into `Minecraft.getInstance().getTextureManager()`, keyed by `hsbiser` values.
If players browse many colors or re-equip hats across long sessions, un-freed textures accumulate in GPU VRAM. Furthermore, when the user presses F3+T (resource reload), stale OpenGL texture IDs can cause memory leaks or visual corruption.

#### Phase 1 Resolution Plan
1. **Source Search Target**: Search decompiled sources for `TextureManager.register` and `TextureManager.release` / `close`.
2. **LRU Cache Implementation**:
   - Replace the unbounded `HashMap<String, NativeImageTexture>` in `HatInfo` with a bounded LRU cache (maximum 64 textures per hat model).
   - When an entry is evicted, invoke `textureManager.release(resourceLocation)` and close the underlying `NativeImage`.
3. **Resource Reload Hook**:
   - Register an `IdentifiableResourceReloadListener` via Fabric `ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES)`.
   - On reload, close all cached `NativeImageTexture` instances, delete texture IDs from `TextureManager`, and clear the cache.
4. **Memory Verification Test**:
   - Script 50 consecutive F3+T reloads while wearing a recolored hat; verify GPU memory usage does not increase linearly.

---

### H-04: Server-Authoritative Entity Persistence with Fabric Data Attachment API

#### The Problem
1.16 used Forge's `CapabilityProvider` for per-entity hat data and `WorldSavedData` (`HatsSavedData`) for player inventories.
In 26.3 Fabric:
- Forge capabilities do not exist.
- Fabric provides the **Fabric Data Attachment API** (`fabric-data-attachment-api-v1`), which attaches arbitrary typed data to entities, block entities, chunks, and worlds.
- Data attachments must use Mojang's **`Codec`** system so schemas can be versioned and migrated safely in future updates.

#### Phase 1 Resolution Plan
1. **Source Search Target**: Search Fabric API 26.3 sources for `AttachmentRegistry` and `AttachmentType`.
2. **Attachment Definition**:
   - Define `PlayerHatInventoryAttachment`: records unlocked hat IDs, favorite hat IDs, and token count.
   - Define `EntityHatAttachment`: records equipped hat name, active accessories, and colorizer floats.
3. **Versioned Codecs**:
   - Implement `Codec<PlayerHatInventoryAttachment>` and `Codec<EntityHatAttachment>` using `RecordCodecBuilder`.
   - Include a `dataVersion` integer field. If an older save or default value is encountered, decode with safe defaults instead of failing.
4. **Registration**:
   ```java
   // Note: ResourceLocation was reportedly renamed Identifier in recent versions; UNVERIFIED, check in genSources
   public static final AttachmentType<EntityHatAttachment> HAT_ATTACHMENT =
       AttachmentRegistry.createDefaulted(
           ResourceLocation.fromNamespaceAndPath("hats", "hat_data"),
           EntityHatAttachment::new
       );
   ```
5. **Persistence Verification**:
   - Write a Fabric GameTest: Attach hat to player, save world, reload world, verify hat attachment persists intact.

---

### H-05: Large Project Networking & Custom Payload Packet Chunking

#### The Problem
In Tabula, multiplayer collaborative sessions synchronize entire `.tbl` models. In Hats, the server synchronizes the list of unlocked hats.
In 1.16, `PacketDataFragment` fragmented raw byte arrays. In 26.3 Fabric:
- Custom payloads enforce strict maximum packet buffer lengths (typically 32 KB to 1 MB).
- Oversized packets trigger immediate disconnects for "Packet size exceeds maximum allowable limit".

#### Phase 1 Resolution Plan
1. **Source Search Target**: Search Fabric API sources for `PayloadTypeRegistry` and `StreamCodec`.
2. **Hats Architectural Rule**:
   - **Never send full `.tbl` files over the network.** All clients and the server load hats from their local `config/hats/` directory.
   - Network packets transmit only lightweight string identifiers (e.g. `hat_name = "Crown"`, `colors = [0.2, 0.4, 0.8]`).
3. **Tabula Project Sync (if retained)**:
   - If collaborative modeling is in scope, implement chunked payloads:
     - `ProjectChunkPayload`: `(UUID sessionId, int chunkIndex, int totalChunks, byte[] chunkData)`
     - Reassemble into complete `byte[]` on receiver thread, verify checksum, and parse with `tabula-format`.

---

### H-06: HeadInfo Entity Bone Anchoring across Vanilla and Modded Entities

#### The Problem
Hats sit on heads of diverse entities (bats, bees, cats, horses, ghasts, endermen, llamas, withers, spiders, baby mobs). In 1.16, `HeadInfo` hardcoded translation offsets and rotation angles relative to entity models.
Between 1.16 and 26.3, many vanilla mob models were restructured (e.g. horses and wolves received anatomical updates, hierarchical `ModelPart` trees replaced flat part lists). If bone anchor names or hierarchies shifted, hats will float or clip.

#### Phase 1 Resolution Plan
1. **Source Search Target**: In decompiled 26.3 sources, inspect:
   - `HierarchicalModel`
   - `HorseModel`, `BatModel`, `GhastModel`, `EndermanModel`, `WolfModel`
2. **Bone Path Resolution**:
   - Audit the exact child hierarchy path for the head bone:
     - Humanoid / Zombie / Skeleton: `root.getChild("head")`
     - Horse: `root.getChild("body").getChild("neck").getChild("head")` (verify exact hierarchy)
     - Enderman: `root.getChild("head")` with pitch compensation
3. **HeadInfo Modernization**:
   - Update `HeadHandler` to sample matrices from the resolved model part directly during render state extraction.
   - For modded entities without explicit `HeadInfo`, implement automatic head detection (inspect parts named `"head"` or `"Head"`).

---

### H-07: High-Poly Tabula Model Rendering Performance

#### The Problem
The default hat pack includes complex models with up to 69 cubes (`Lego Hat.tbl`) and multiple nested accessories. If 100 hatted mobs are rendered in a crowded village, evaluating 7,000 individual part matrices every frame using immediate-mode transforms could cause frame-time spikes.

#### Phase 1 Resolution Plan
1. **Benchmark Test**:
   - In Phase 1/4, construct a stress test spawning 100 zombies wearing `Lego Hat.tbl` in the camera frustum. Profile draw calls and frame times.
2. **Static Vertex Baking**:
   - In `tabula-format` / `ichunutil`, compile Tabula parts into pre-transformed, baked quad arrays for rigid hats that don't animate.
   - The renderer submits the entire pre-baked hat geometry in a single vertex buffer batch write (`vertexConsumer.putBulkData`), eliminating per-box matrix multiplication.

---

### H-08: Zip-Slip Vulnerability and Malicious Model Handling

#### The Problem
Tabula `.tbl` files are ZIP archives loaded from disk or user input. Untrusted `.tbl` files could exploit:
- **Zip-Slip**: Entry names containing directory traversal sequences (`../../../../etc/passwd`) escaping the target directory during extraction.
- **Zip-Bomb**: Highly compressed entries expanding into gigabytes of data.
- **Malformed JSON**: Out-of-bounds coordinates, `NaN`, `Infinity`, or circular parent hierarchies.

#### Phase 1 Resolution Plan
1. **Defensive Reader Implementation (`tabula-format`)**:
   - Verify every zip entry's canonical path before extraction:
     ```java
     Path target = destinationDir.resolve(entry.getName()).normalize();
     if (!target.startsWith(destinationDir)) {
         throw new SecurityException("Zip-Slip traversal detected: " + entry.getName());
     }
     ```
2. **Resource Quotas**:
   - Enforce strict size limits: Maximum 5 MB per entry, maximum 20 MB total uncompressed, maximum 100 entries.
   - Enforce geometry limits: Maximum 500 cubes, maximum 10 levels of hierarchy depth.
3. **Fail-Safe Contract**:
   - The loader must **never throw uncaught exceptions to the Minecraft engine**. Any corrupted file must log a clear warning and safely return `null`.
4. **Unit Test Suite**:
   - Test `tabula-format` with deliberately corrupted ZIPs, Zip-Slip mock archives, circular parent references, and `NaN` rotations.
