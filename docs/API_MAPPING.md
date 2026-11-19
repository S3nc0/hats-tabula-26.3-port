# API Mapping: 1.16 Forge / 1.21.5 Fabric -> Minecraft 26.3 Fabric

This document maps all APIs, engine hooks, events, rendering pipelines, networking, GUI systems, and persistence mechanisms from **Minecraft 1.16 (Forge)** and **iChunUtil 1.21.5 (Fabric)** to **Minecraft 26.3 (Fabric)**.

> [!IMPORTANT]
> **Golden Rule of Phase 0**: The decompiled Minecraft 26.3 sources are not yet generated in this reconnaissance phase. Therefore, **zero 26.3 symbols are presented as verified facts**. Every 26.3 symbol is strictly designated as:
> - `UNVERIFIED (expected: <name>)` — based on documented Fabric API patterns, modern vanilla conventions, and the 26.3 release notes.
> - `UNKNOWN` — where architectural divergence requires source decompilation in Phase 1 before a symbol can be identified.
>
> All hints are attributed to their origin (Fabric Developer Documentation, Fabric 26.3 Release Blog, NeoForge 26.3 Porting Primer, or Mojang official mapping patterns).

---

## 1. Summary of Platform Architectural Shifts

| Subsystem | 1.16.5 Forge Approach | 1.21.5 Fabric Starting Base | Target 26.3 Fabric Architecture | Major Risk / Breaking Change |
|---|---|---|---|---|
| **Naming Mappings** | Forge MCP / SRG Mappings | Official Mojang Mappings | Official Mojang Mappings (Unobfuscated) | No Yarn / intermediary names permitted; strictly official Mojang symbols. |
| **Window & Input Backend** | GLFW (`GLFW.GLFW_KEY_*`) | GLFW | **SDL3 (via LWJGL 3.4+ SDL bindings)** | **Critical**: Never use GLFW constants. Text fields must report focus (`onTextInputFocusChange`). |
| **Rendering Pipeline** | Immediate-mode OpenGL, `GlStateManager`, `MatrixStack`, live entity access in `LayerRenderer` | `PoseStack`, `MultiBufferSource`, `VertexConsumer` | **Decoupled RenderState Architecture**: State extraction (`extractRenderState`) separated from draw submission (`render`) | **Critical**: Live `LivingEntity` is inaccessible during render submission. Hat data must be copied into `RenderState`. |
| **Entity Persistence** | Forge Capabilities & `WorldSavedData` (`HatsSavedData`) | Custom NBT compound attachments | **Fabric Data Attachment API** (`fabric-data-attachment-api-v1`) with versioned `Codec` | All persistent player and entity data must be serialized via versioned codecs. |
| **Networking** | Forge `SimpleChannel` with indexed packets | Fabric Networking API (pre-codec) | **Custom Packet Payloads**: `CustomPacketPayload` + `StreamCodec<RegistryFriendlyByteBuf, T>` | Strict payload size validation, payload registration on `PayloadTypeRegistry`. |
| **GUI Framework** | Legacy BNS GUI with direct `RenderSystem` and Tessellator calls | BNS GUI modernized for 1.21.5 | BNS GUI on 26.3 `GuiGraphics` + SDL3 focus reporting | SDL3 input focus handling required on every text entry widget. |

---

## 2. Forge 1.16 Events -> Fabric 26.3 Events / Mixins

| Old Forge 1.16 Event / Hook | Old Purpose in Hats / Tabula | 26.3 Fabric Target Equivalent | Status in 26.3 | Risk | Hint Source & Implementation Notes |
|---|---|---|:---:|:---:|---|
| `EntityJoinWorldEvent` / `LivingSpawnEvent.SpecialSpawn` | Detecting newly spawned mobs to assign random hats (`EventHandlerServer`) | `ServerEntityWorldChangeEvents.AFTER_ENTITY_LOAD` or Mixin on `Mob.finalizeSpawn` | `UNVERIFIED (expected: net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityWorldChangeEvents.AFTER_ENTITY_LOAD)` | Medium | Fabric API Lifecycle Events / Vanilla `Mob.finalizeSpawn` mixin ensures hats attach only once on initial world spawn. |
| `LivingDeathEvent` | Detecting mob kill by player to unlock hat (`EventHandlerServer`) | `ServerLivingEntityEvents.AFTER_DEATH` | `UNVERIFIED (expected: net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH)` | Medium | Fabric Entity Events v1 provides `AFTER_DEATH` callback with `(LivingEntity entity, DamageSource damageSource)`. |
| `PlayerEvent.PlayerLoggedInEvent` | Syncing unlocked hats to client on join (`EventHandlerServer`) | `ServerPlayConnectionEvents.JOIN` | `UNVERIFIED (expected: net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN)` | Low | Fabric Networking API standard connection callback. |
| `PlayerEvent.PlayerLoggedOutEvent` | Cleaning up server tracking caches | `ServerPlayConnectionEvents.DISCONNECT` | `UNVERIFIED (expected: net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT)` | Low | Fabric Networking API disconnect callback. |
| `PlayerEvent.StartTracking` / `StopTracking` | Syncing entity hat details to nearby clients | `EntityTrackingEvents.START_TRACKING` / `STOP_TRACKING` or Mixin on `ServerEntity` | `UNVERIFIED (expected: net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents.START_TRACKING)` | Medium | Fabric Networking provides tracking listeners; ensures newly visible entities send hat state to client. |
| `TickEvent.ClientTickEvent` | Client keybind polling and toast ticks | `ClientTickEvents.END_CLIENT_TICK` | `UNVERIFIED (expected: net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK)` | Low | Fabric Client Lifecycle Events standard tick callback. |
| `TickEvent.ServerTickEvent` | Server hat generation / async tasks | `ServerTickEvents.END_SERVER_TICK` | `UNVERIFIED (expected: net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK)` | Low | Fabric Lifecycle Events server tick callback. |
| `RegisterCommandsEvent` | Registering `/hats` command suite | `CommandRegistrationCallback.EVENT` | `UNVERIFIED (expected: net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT)` | Low | Fabric Command API v2 callback providing Brigadier `CommandDispatcher`. |
| `RenderPlayerEvent.Pre` / `Post` | Injecting hat rendering on player avatar | Living Entity Feature Render Layer (`RenderLayer`) | `UNVERIFIED (expected: net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback; note: callback name may have changed in Mojang-named Fabric API; verify)` | **High** | Replaced by Fabric Feature Renderer registration callback. In vanilla Mojang mappings, feature renderers are named `RenderLayer`. |

---

## 3. Capabilities & World Persistence -> Fabric 26.3 Attachments

| Old 1.16 Forge API | Old Purpose in Hats | 26.3 Fabric Target Equivalent | Status in 26.3 | Risk | Hint Source & Implementation Notes |
|---|---|---|:---:|:---:|---|
| `CapabilityManager.INSTANCE` / `@CapabilityInject` | Attaching hat data to player and mob entities | Fabric Data Attachment API (`AttachmentRegistry.createDefaulted(...)`, `AttachmentType<T>`) | `UNVERIFIED (expected: net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry)` | **High** | Fabric Data Attachment API v1 provides persistent entity attachments saved into NBT automatically. |
| `HatsSavedData` (`WorldSavedData`) | Storing global/player hat inventories in world directory | `SavedData` or Level Data Attachment | `UNVERIFIED (expected: net.minecraft.world.level.saveddata.SavedData)` | **High** | Vanilla `DimensionDataStorage` / `SavedData` with `Type<T>` factory or player attachment (formerly PersistentState in Yarn mappings). |
| `INBTSerializable` / `CompressedStreamTools` | Manual NBT compound read/write | Versioned `Codec<T>` (`RecordCodecBuilder`) + `DataResult` | `UNVERIFIED (expected: com.mojang.serialization.Codec)` | Medium | Mojang DataFixerUpper (DFU) `Codec` pattern is standard across 26.3 for all save migrations. |

---

## 4. Networking & Packet Serialization -> Fabric 26.3

| Old 1.16 API | Old Purpose in Hats / Tabula | 26.3 Fabric Target Equivalent | Status in 26.3 | Risk | Hint Source & Implementation Notes |
|---|---|---|:---:|:---:|---|
| Forge `SimpleChannel` (`PacketChannel`) | Mod network channel | Fabric Networking API (`PayloadTypeRegistry.playS2C()`, `playC2S()`) | `UNVERIFIED (expected: net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry)` | **High** | Modern Fabric networking uses custom payloads registered with typed identifiers. |
| `AbstractPacket` (`PacketBuffer`) | Packet payload base class | `CustomPacketPayload` implementing `Type<T>` | `UNVERIFIED (expected: net.minecraft.network.protocol.common.custom.CustomPacketPayload)` | Medium | Each packet defines a static `CustomPacketPayload.Type<T>` holding an identifier (note: `ResourceLocation` was reportedly renamed `Identifier` in recent versions; UNVERIFIED, check in genSources). |
| Packet Serialization (`read(PacketBuffer)`, `write(PacketBuffer)`) | ByteBuf reading and writing | `StreamCodec<RegistryFriendlyByteBuf, T>` | `UNVERIFIED (expected: net.minecraft.network.codec.StreamCodec)` | Medium | Functional codec decoding/encoding payload instances from `RegistryFriendlyByteBuf` (Mojang mapping name; was `RegistryByteBuf` in Yarn). |
| Packet Handling (`handle(Supplier<Context>)`) | Executing received packet logic | `ServerPlayNetworking.registerGlobalReceiver(...)` / `ClientPlayNetworking.registerGlobalReceiver(...)` | `UNVERIFIED (expected: net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver)` | Medium | Handlers receive `(payload, context)` and must schedule execution via `context.server().execute(...)` or `context.client().execute(...)`. |
| `PacketDataFragment` | Fragmenting large Tabula models across multiple packets | Chunked `CustomPacketPayload` stream or file hash synchronization | `UNVERIFIED (expected: custom chunking protocol)` | **High** | Modern network channels enforce strict maximum buffer limits (typically 32KB to 1MB per payload). Large projects must be sliced into numbered chunks with integrity verification. |

---

## 5. GUI & Input Subsystem (SDL3 Migration)

| Old 1.16 API | Old Purpose in Hats / Tabula | 26.3 Fabric Target Equivalent | Status in 26.3 | Risk | Hint Source & Implementation Notes |
|---|---|---|:---:|:---:|---|
| `Screen.render(MatrixStack, int, int, float)` | Master screen render loop in BNS `Workspace` | `Screen.render(GuiGraphics, int, int, float)` | `UNVERIFIED (expected: net.minecraft.client.gui.screens.Screen.render)` | Medium | Modern vanilla GUI rendering submits drawing via `GuiGraphics` rather than raw `MatrixStack`. |
| `RenderSystem.enableBlend()`, `color4f()`, `Tessellator.getInstance()` | Direct OpenGL drawing in BNS elements | `GuiGraphics.fill()`, `blit()`, `blitSprite()` | `UNVERIFIED (expected: net.minecraft.client.gui.GuiGraphics)` | **High** | Immediate mode calls deprecated. Must use `GuiGraphics` batching or custom `RenderType` pipelines. |
| `GLFW.GLFW_KEY_*` / `GLFW.GLFW_MOUSE_BUTTON_*` | Hardcoded input constants in keybinds and text boxes | **SDL3 / `InputConstants`** (`InputConstants.Type.KEYSYM`, `InputConstants.getKey(...)`) | `UNVERIFIED (expected: com.mojang.blaze3d.platform.InputConstants)` | **High** | **26.3 Replaced GLFW with SDL3.** Never use GLFW constants. Mouse button and scancode integers differ under SDL3. |
| Text Field Focus Handling | Text box typing in `ElementTextField`, `ElementNumberInput` | **`onTextInputFocusChange` reporting** | `UNVERIFIED (expected: net.minecraft.client.Minecraft.getInstance().textInputManager().onTextInputFocusChange(...)` OR `Minecraft.getInstance().onTextInputFocusChange(this, focused)`) | **High** | **Critical 26.3 Requirement**: Every text input widget **must** explicitly notify Minecraft of focus changes. If omitted, SDL3 IME/text dispatch ignores typing. |

---

## 6. Rendering Pipeline & Decoupled Render State

| Old 1.16 API | Old Purpose in Hats / Tabula | 26.3 Fabric Target Equivalent | Status in 26.3 | Risk | Hint Source & Implementation Notes |
|---|---|---|:---:|:---:|---|
| `LayerRenderer<T, M>` (`LayerHat`) | Entity layer rendering hat on mob heads | `RenderLayer<S, M>` (where `S extends LivingEntityRenderState`) | `UNVERIFIED (expected: net.minecraft.client.renderer.entity.layers.RenderLayer)` | **High** | **26.3 Overhaul**: In Mojang mappings, layers are `RenderLayer` (was `FeatureRenderer` in Yarn). Renderers render from `RenderState` rather than live entity pointers. |
| Direct Entity Inspection in Render (`entity.getItemStackFromSlot()`, `entity.getPersistentData()`) | Inspecting mob to determine worn hat during render pass | **State Extraction Phase**: `extractRenderState(LivingEntity, LivingEntityRenderState, float)` | `UNVERIFIED (expected: net.minecraft.client.renderer.entity.LivingEntityRenderer.extractRenderState)` | **High** | Data extraction occurs off-thread or pre-pass. Hat metadata, active accessory, and colors must be copied into a custom interface mixed into `LivingEntityRenderState`. |
| Live Entity Access during Submission | Calling `entity.isBaby()`, `entity.tickCount` during draw | **STRICTLY PROHIBITED** | `UNVERIFIED (render state extraction pattern)` | **High** | Attempting to access live entity objects during submission will cause concurrency faults or visual desync. |
| `LivingEntityRenderer` Layer Registration | Injecting `LayerHat` into living entity renderers | `LivingEntityFeatureRendererRegistrationCallback` | `UNVERIFIED (expected: net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback; note: callback name may have changed in Mojang-named Fabric API; verify)` | **High** | Fabric API callback providing renderer and helper to attach custom feature render layers. |
| `ModelRenderer` (`ModelPart`) / `ModelHat` | Tabula cube hierarchy compilation into render buffers | Modern `ModelPart` with `ModelPartData` / `PartDefinition` or static vertex baking | `UNVERIFIED (expected: net.minecraft.client.model.geom.ModelPart)` | **High** | Modern `ModelPart` uses immutable cube definitions and cuboid lists. |
| `NativeImageTexture` (`RenderSystem.recordRenderCall`) | Dynamic GPU texture allocation for HSB recolored hats | `DynamicTexture` registered on `TextureManager` | `UNVERIFIED (expected: net.minecraft.client.renderer.texture.DynamicTexture)` | **High** | Dynamic textures uploaded to GPU must be explicitly tracked and released via `TextureManager.release(...)` (note: `ResourceLocation` was reportedly renamed `Identifier` in recent versions; UNVERIFIED, check in genSources) to prevent GPU memory leaks. |

---

## 7. Keybindings

| Old 1.16 API | Old Purpose | 26.3 Fabric Target Equivalent | Status in 26.3 | Risk | Hint Source & Implementation Notes |
|---|---|---|:---:|:---:|---|
| `ClientRegistry.registerKeyBinding(...)` | Registering 'H' key to open Hat Manager GUI | `KeyBindingHelper.registerKeyBinding(...)` | `UNVERIFIED (expected: net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding; note: may be KeyMappingHelper in Mojang-named Fabric API; verify)` | Low | Standard Fabric Client KeyBinding helper. |
| `KeyBinding` (`KeyConflictContext`, `KeyModifier`) | Keybinding definition | `KeyMapping` with `InputConstants.Type` | `UNVERIFIED (expected: net.minecraft.client.KeyMapping)` | Low | Vanilla Mojang mapping symbol for keybindings. |

---

## 8. Configuration Subsystem

| Old 1.16 API | Old Purpose | 26.3 Fabric Target Equivalent | Status in 26.3 | Risk | Hint Source & Implementation Notes |
|---|---|---|:---:|:---:|---|
| `ForgeConfigSpec` / `ConfigBase` with `@Prop` | Mod configuration definition and file sync | iChunUtil 1.21.5 `ConfigHandler` with TOML (`ConfigToToml`) | `UNVERIFIED (expected: me.ichun.mods.ichunutil.common.config.ConfigHandler)` | Low | Port from `ichunutil-1.21.5` common module; stores `.toml` files in `FabricLoader.getInstance().getConfigDir()`. |
| In-Game Config GUI (`WorkspaceConfigs`) | In-game configuration editor | Modernized BNS Config Workspace | `UNVERIFIED (expected: me.ichun.mods.ichunutil.client.gui.config.WorkspaceConfigs)` | Medium | Direct port from `ichunutil-1.21.5`; integrate with ModMenu via `ModMenuApi.getModConfigScreenFactory()`. |

---

## 9. Resource Reload Listeners

| Old 1.16 API | Old Purpose | 26.3 Fabric Target Equivalent | Status in 26.3 | Risk | Hint Source & Implementation Notes |
|---|---|---|:---:|:---:|---|
| `ISelectiveResourceReloadListener` / `IResourceManagerReloadListener` | Detecting F3+T reloads to reload hat pack and purge textures | `IdentifiableResourceReloadListener` registered via `ResourceManagerHelper` | `UNVERIFIED (expected: net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener)` | Medium | Fabric Resource Loader API v0 provides `ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(...)`. |

---

## 10. File I/O & Mod Paths

| Old 1.16 API | Old Purpose | 26.3 Fabric Target Equivalent | Status in 26.3 | Risk | Hint Source & Implementation Notes |
|---|---|---|:---:|:---:|---|
| `FMLPaths.MODSDIR.get()` / `FMLPaths.CONFIGDIR.get()` | Locating `mods/hats/` directory | `FabricLoader.getInstance().getConfigDir().resolve("hats")` | `UNVERIFIED (expected: net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir())` | Low | Fabric Loader standard path API. Conforms to modern convention of locating user data under `config/hats/`. |
| `ZipFile` / `ZipInputStream` | Unzipping `hats.zip` and parsing `.tbl` archives | NIO `FileSystems.newFileSystem(path)` or hardened `ZipInputStream` | `UNVERIFIED (expected: java.nio.file.FileSystems)` | Medium | Must enforce canonical path checks to prevent Zip-Slip vulnerabilities. |

---

## 11. Command Registration

| Old 1.16 API | Old Purpose | 26.3 Fabric Target Equivalent | Status in 26.3 | Risk | Hint Source & Implementation Notes |
|---|---|---|:---:|:---:|---|
| `RegisterCommandsEvent` (`CommandDispatcher<CommandSource>`) | Registering `/hats` command hierarchy | `CommandRegistrationCallback.EVENT.register(...)` | `UNVERIFIED (expected: net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback)` | Low | Fabric Command API v2 provides `(dispatcher, registryAccess, environment)`. |
| `CommandSource` | Command sender execution context | `CommandSourceStack` | `UNVERIFIED (expected: net.minecraft.commands.CommandSourceStack)` | Low | Standard Mojang mapping symbol. |

---

## 12. iChunUtil 1.21.5 Fabric-Side APIs -> 26.3 Jump

The `ichunutil-1.21.5` branch already contains a clean Fabric implementation. The delta from 1.21.5 Fabric to 26.3 Fabric is significantly smaller than the jump from 1.16 Forge:

| 1.21.5 Fabric Class | Role in 1.21.5 | 26.3 Target Status | Notes & Required Modifications |
|---|---|:---:|---|
| `me.ichun.mods.ichunutil.loader.fabric.LoaderFabric` | Fabric `ModInitializer` | `UNVERIFIED (expected: me.ichun.mods.ichunutil.loader.fabric.LoaderFabric)` | Standard entrypoint; registers common packet channels and server listeners. |
| `me.ichun.mods.ichunutil.loader.fabric.client.LoaderFabricClient` | Fabric `ClientModInitializer` | `UNVERIFIED (expected: me.ichun.mods.ichunutil.loader.fabric.client.LoaderFabricClient)` | Client entrypoint; registers keybindings and client reload listeners. |
| `me.ichun.mods.ichunutil.loader.fabric.client.ModMenuIntegration` | ModMenu config screen provider | `UNVERIFIED (expected: com.terraformersmc.modmenu.api.ModMenuApi)` | Exposes `WorkspaceConfigs` through ModMenu config button. |
| `me.ichun.mods.ichunutil.loader.fabric.PacketChannelFabric` | Network channel implementation | `UNVERIFIED (expected: net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry)` | Update from raw byte buffer channels to `CustomPacketPayload` + `StreamCodec`. |
| `me.ichun.mods.ichunutil.loader.fabric.EntityPersistentDataHandlerFabric` | Entity NBT persistence | `UNVERIFIED (expected: net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry)` | Migrate custom NBT hooks to official Fabric Data Attachment API. |
| `me.ichun.mods.ichunutil.loader.fabric.event.client.FabricClientEvents` | Client event dispatcher | `UNVERIFIED (expected: net.fabricmc.fabric.api.client.event.lifecycle.v1.*)` | Re-bind client tick and screen event callbacks. |
| `me.ichun.mods.ichunutil.loader.fabric.config.FabricConfigLoader` | TOML config file loader | `UNVERIFIED (expected: me.ichun.mods.ichunutil.loader.fabric.config.FabricConfigLoader)` | Verify config directory path resolution. |
| `me.ichun.mods.ichunutil.mixin.client.MouseHandlerMixin` | Intercepting mouse events for BNS | `UNVERIFIED (expected: mixin target net.minecraft.client.MouseHandler)` | Ensure mouse button constants conform to SDL3 mappings. |
| `me.ichun.mods.ichunutil.mixin.client.LivingEntityRendererAccessorMixin` | Accessing entity layers | `UNKNOWN` | Verify whether accessor mixin is still required or superseded by Fabric feature registration. |
