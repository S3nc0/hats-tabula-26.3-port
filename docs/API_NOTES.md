# API Notes

This document records build system mechanics and verified 26.3 / Fabric API symbols.

## Build System (`net.fabricmc.fabric-loom` 1.19.4)

### Loom Mode
- **Plugin ID**: `net.fabricmc.fabric-loom` version `1.19.4`
- **Obfuscation**: Disabled (`disableObfuscation = true`), targeting unobfuscated Minecraft 26.3 using official Mojang names directly.
- **`mappings` line**: **Forbidden**. When `disableObfuscation` is active in Loom:
  - The `mappings` configuration is not registered.
  - Calling `mappings` or `loom.layered(...)` throws `UnsupportedOperationException: Cannot get layered mapping factories in a non-obfuscated environment`.
  - No mappings line or Parchment configuration should be present in `build.gradle`.
- **Minecraft dependency syntax**:
  ```groovy
  minecraft "com.mojang:minecraft:${project.minecraft_version}"
  ```
  The `minecraft` configuration is registered by Loom as non-transitive, downloading the vanilla client/server jars and merging them.
- **Mod dependencies**:
  - `modImplementation`, `modCompileOnly`, and `modRuntimeOnly` are **not registered** when `disableObfuscation = true`.
  - Standard Gradle configurations are used:
    ```groovy
    implementation "net.fabricmc:fabric-loader:${project.loader_version}"
    implementation "net.fabricmc.fabric-api:fabric-api:${project.fabric_version}"
    ```
- **Jar-in-Jar (`include`)**:
  - The `include` configuration is registered by Loom and functions normally for Jar-in-Jar bundling (e.g., `include project(':tabula-format')`).
- **Java Toolchain & Options**:
  - JDK 25 toolchain with `options.release = 25`.
  - Compiler flags: `-Xlint:all -Werror` applied across all subprojects.
- **Decompiled Source Jars on Disk**:
  - Minecraft Common Sources: `.gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-common-1b0498e74c/26.3/minecraft-common-1b0498e74c-26.3-sources.jar`
  - Minecraft Client-Only Sources: `.gradle/loom-cache/minecraftMaven/net/minecraft/minecraft-clientOnly-1b0498e74c/26.3/minecraft-clientOnly-1b0498e74c-26.3-sources.jar`
  - Fabric API Sources: `~/.gradle/caches/modules-2/files-2.1/net.fabricmc.fabric-api/*/*/*-sources.jar`

---

## Verified Symbols

| Symbol | Exact Signature | Source File Verified In | Date |
|---|---|---|---|
| `TextInputManager` | `class com.mojang.blaze3d.platform.TextInputManager` | `minecraft-clientOnly-...-sources.jar!com/mojang/blaze3d/platform/TextInputManager.java` | 2026-11-20 |
| `TextInputManager.onTextInputFocusChange` | `void onTextInputFocusChange(Object owner, boolean focused)` | `TextInputManager.java` | 2026-11-20 |
| `Minecraft.onTextInputFocusChange` | `void onTextInputFocusChange(GuiEventListener element, boolean isFocused)` | `Minecraft.java` | 2026-11-20 |
| `Minecraft.textInputManager` | `TextInputManager textInputManager()` | `Minecraft.java` | 2026-11-20 |
| `InputConstants` (SDL3 keycodes) | `public static final int KEY_A = 4; ...` (SDL3 scancodes) | `InputConstants.java` | 2026-11-20 |
| `InputConstants` (Mouse buttons) | `MOUSE_BUTTON_LEFT = 1; MOUSE_BUTTON_MIDDLE = 2; MOUSE_BUTTON_RIGHT = 3;` (1-indexed) | `InputConstants.java` | 2026-11-20 |
| `LivingEntityRenderLayerRegistrationCallback` | `void registerLayers(EntityType<? extends LivingEntity> entityType, LivingEntityRenderer<?, ?, ?> entityRenderer, RegistrationHelper registrationHelper, EntityRendererProvider.Context context)` | `fabric-rendering-v1-...-sources.jar!LivingEntityRenderLayerRegistrationCallback.java` | 2026-11-20 |
| `KeyMappingHelper` | `public static KeyMapping registerKeyMapping(KeyMapping keyMapping)` | `fabric-key-mapping-api-v1-...-sources.jar!KeyMappingHelper.java` | 2026-11-20 |
| `PayloadTypeRegistry` | **CORRECTED by Opus 2026-11-20:** `static PayloadTypeRegistry<RegistryFriendlyByteBuf> serverboundPlay()` / `clientboundPlay()` (no `playC2S`/`playS2C` exists in 26.3). Instance method: `<T extends CustomPacketPayload> TypeAndCodec<? super B, T> register(CustomPacketPayload.Type<T>, StreamCodec<? super B, T>)` | `fabric-networking-api-v1-...-sources.jar!PayloadTypeRegistry.java` | 2026-11-20 |
| `ServerPlayNetworking` | `public static <T extends CustomPacketPayload> void registerGlobalReceiver(CustomPacketPayload.Type<T> type, PlayPayloadHandler<T> handler)` | `fabric-networking-api-v1-...-sources.jar!ServerPlayNetworking.java` | 2026-11-20 |
| `AttachmentRegistry` | `public static <T> AttachmentType<T> createPersistent(Identifier id, Codec<T> codec)` | `fabric-data-attachment-api-v1-...-sources.jar!AttachmentRegistry.java` | 2026-11-20 |

---

## `:tabula-format` Public API (`ichunport.tabula.format`)

> [!NOTE]
> `:tabula-format` is a **pure-Java library** (Java 25 + Gson only) and is **NOT a Minecraft API**. It has zero Minecraft, Mojang, or Fabric imports (enforced by `:tabula-format:checkNoMinecraftImports`).

| Type | Kind | Key Signatures / Components | Purpose |
|---|---|---|---|
| `TblProject` | `record` | `(String author, int projVersion, List<String> notes, float scaleX, float scaleY, float scaleZ, int texWidth, int texHeight, String textureFile, String textureFileMd5, List<TblPart> parts, int partCountProjectLife, String identifier, String name, TblTexture texture, Map<String, JsonElement> unknownFields)`<br>`List<TblPart> allParts()`, `List<TblBox> allBoxes()` | Immutable Tabula v5 model root record; preserves notes/parts order and unknown JSON fields. |
| `TblPart` | `record` | `(List<String> notes, int texWidth, int texHeight, boolean matchProject, int texOffX, int texOffY, float rotPX, float rotPY, float rotPZ, float rotAX, float rotAY, float rotAZ, boolean mirror, boolean showModel, List<TblBox> boxes, List<TblPart> children, String identifier, String name, Map<String, JsonElement> unknownFields)` | Immutable transform group / part node in the model hierarchy. |
| `TblBox` | `record` | `(float posX, float posY, float posZ, float dimX, float dimY, float dimZ, float expandX, float expandY, float expandZ, int texOffX, int texOffY, String identifier, String name, Map<String, JsonElement> unknownFields)` | Immutable 3D cuboid attached to a `TblPart`. |
| `TblTexture` | `record` | `(byte[] bytes, int width, int height)` | Defensive-copied PNG texture bytes and `IHDR` pixel dimensions. |
| `TblLimits` | `record` | `(long maxEntryBytes, long maxTotalBytes, int maxEntries, int maxPartsAndBoxes, int maxDepth, int maxTextureDimension, int maxTexturePixels)`<br>`TblLimits.DEFAULT` (`5 MB` entry, `20 MB` total, `100` entries, `500` parts+boxes, depth `10`, `1024` UV tex dimension, `2048` PNG IHDR pixels) | Hardening limits enforced during streaming ZIP and JSON parsing. |
| `TblReadResult` | `sealed interface` | `record Ok(TblProject project, List<String> warnings)`<br>`record Failed(String reason)` | Result type returned by `TblReader`. |
| `TblReader` | `final class` | `static TblReadResult read(Path path)`<br>`static TblReadResult read(Path path, TblLimits limits)`<br>`static TblReadResult read(InputStream in, String sourceName)`<br>`static TblReadResult read(InputStream in, String sourceName, TblLimits limits)` | Defensive `.tbl` reader; catches all `Throwable` (including `Error`) and never throws on bad input. |
| `TblWriter` | `final class` | `static void write(TblProject project, OutputStream out) throws IOException`<br>`static void write(TblProject project, Path path) throws IOException`<br>`static String toJsonString(TblProject project)`<br>`static JsonObject toJsonObject(TblProject project)` | Deterministic `.tbl` writer writing `model.json` then `texture.png` in 1.16-compatible schema. |
| `HatNotes` | `record` | `static HatNotes parse(TblProject project)`<br>`static HatNotes parse(List<String> notes)`<br>`enum Rarity { COMMON, UNCOMMON, RARE, EPIC, LEGENDARY }` | Parser for `hats-*` metadata notes matching Hats 1.16 `HatInfo.findMeta()` rules while keeping unknown notes untouched. |

### Networking (added by Opus, P2-core, 2026-11-20)
| Symbol | Exact signature | Source file | Date |
|---|---|---|---|
| `ServerPlayNetworking.PlayPayloadHandler` | `void receive(T payload, Context context)`; Javadoc: "called on the server thread" | fabric-networking-api-v1 6.4.1 `ServerPlayNetworking.java` | 2026-11-20 |
| `ServerPlayNetworking.Context` | `MinecraftServer server()`, `ServerPlayer player()`, `PacketSender responseSender()` | same | 2026-11-20 |
| `ServerPlayNetworking.send` / `canSend` | `static void send(ServerPlayer, CustomPacketPayload)`; `static boolean canSend(ServerPlayer, CustomPacketPayload.Type<?>)` | same | 2026-11-20 |
| `ClientPlayNetworking` | `static boolean registerGlobalReceiver(Type<T>, PlayPayloadHandler<T>)` (render thread), `static void send(CustomPacketPayload)`, `static boolean canSend(Type<?>)`; `Context.client()`, `Context.player()` → `LocalPlayer` | `ClientPlayNetworking.java` | 2026-11-20 |
| `PayloadTypeRegistry.registerLarge` | `registerLarge(Type<T>, StreamCodec<? super B,T>, int maxPacketSize)`: auto-splitting; **set the smallest limit** (memory DoS) | `PayloadTypeRegistry.java` | 2026-11-20 |
| Codec decode thread | the `decodePredicate` doc says decoding runs on the **netty thread**, so codecs must do bounded reads only | `PayloadTypeRegistry.java` | 2026-11-20 |
| `PlayerLookup` | `all(MinecraftServer)`, `tracking(Entity)`, `around(ServerLevel, Vec3, double)` → `Collection<ServerPlayer>` | `PlayerLookup.java` | 2026-11-20 |
| `ServerPlayConnectionEvents.DISCONNECT` | `void onPlayDisconnect(ServerGamePacketListenerImpl listener, MinecraftServer server)`; `listener.player` is a public field | `ServerPlayConnectionEvents.java`, MC `ServerGamePacketListenerImpl.java:242` | 2026-11-20 |
| `CustomPacketPayload.Type` | `record Type<T>(Identifier id)`; also `static <T> Type<T> createType(String id)` | MC `CustomPacketPayload.java` | 2026-11-20 |
| `Identifier` | `final class net.minecraft.resources.Identifier`; `static fromNamespaceAndPath(String,String)`, `static parse(String)`. **`ResourceLocation` does not exist in 26.3.** | MC `Identifier.java` | 2026-11-20 |
| `ByteBufCodecs` | `static StreamCodec<ByteBuf,String> stringUtf8(int max)`, `static StreamCodec<ByteBuf,byte[]> byteArray(int max)` | MC `ByteBufCodecs.java` | 2026-11-20 |
| `StreamCodec` | `static of(StreamEncoder, StreamDecoder)`, `ofMember(...)`, `unit(V)` | MC `StreamCodec.java` | 2026-11-20 |
| `Player.getGameProfile().name()` | `GameProfile` is a record in 26.3 (`name()`, not `getName()`) | MC `Player.java:1267,1673` | 2026-11-20 |

## Client gametest (Opus, verified 2026-11-20 against fabric-client-gametest-api-v1 sources and Loom 1.19.4 bytecode)
| Symbol | Signature / use | File |
|---|---|---|
| Loom `fabricApi.configureTests { }` | `GameTestSettings`: `createSourceSet`, `modId`, `enableGameTests`, `enableClientGameTests`, `eula`, `clearRunDirectory`, `username`. Adds source set `gametest` + task `runClientGameTest` (run dir `build/run/clientGameTest`) | `net/fabricmc/loom/api/fabricapi/GameTestSettings.class` |
| `FabricClientGameTest` | `void runTest(ClientGameTestContext)`; entrypoint key `fabric-client-gametest`; starts on `TitleScreen` | `api/client/gametest/v1/FabricClientGameTest.java` |
| `ClientGameTestContext` | `setScreen(Supplier<Screen>)`, `waitForScreen(Class)`, `waitTick(s)`, `computeOnClient(FailableFunction<Minecraft,T,E>)`, `runOnClient`, `takeScreenshot(String)`, `getInput()` | `context/ClientGameTestContext.java` |
| `TestInput` | `setCursorPos(x,y)` in **window** units (MouseHandler.onMove), `pressMouse(int sdlButton)`, `pressKey(int)`, `typeChars(String)`, `scroll(double)` | `TestInput.java`, `impl/.../TestInputImpl.java:341` |
| GUI → window units | `MouseHandler.getScaledXPos(window, x) = x * getGuiScaledWidth() / getScreenWidth()` | `MouseHandler.java:302` |
| `Gui.screen()` | current screen (replaces `Minecraft.screen` field access) | `FabricClientGameTestRunner.java:117` |
| `TextInputManager` | private `textInputEnabled`, no getter; the test reads it reflectively | `com/mojang/blaze3d/platform/TextInputManager.java:11` |
| `GuiGraphicsExtractor.text(..., int color, ...)` | skipped when `ARGB.alpha(color) == 0` | `GuiGraphicsExtractor.java:266` |

| `FabricLoader.getInstance` | `static FabricLoader getInstance()` | `fabric-loader-0.20.1-sources.jar!net/fabricmc/loader/api/FabricLoader.java` | 2026-11-20 |
| `FabricLoader.getConfigDir` | `Path getConfigDir()` | `fabric-loader-0.20.1-sources.jar!net/fabricmc/loader/api/FabricLoader.java` | 2026-11-20 |
| `FabricLoader.getEnvironmentType` | `EnvType getEnvironmentType()` | `fabric-loader-0.20.1-sources.jar!net/fabricmc/loader/api/FabricLoader.java` | 2026-11-20 |
| `FabricLoader.isDevelopmentEnvironment` | `boolean isDevelopmentEnvironment()` | `fabric-loader-0.20.1-sources.jar!net/fabricmc/loader/api/FabricLoader.java` | 2026-11-20 |
| `EnvType` | `public enum EnvType { CLIENT, SERVER }` | `fabric-loader-0.20.1-sources.jar!net/fabricmc/api/EnvType.java` | 2026-11-20 |
| `ModInitializer` | `public interface ModInitializer { void onInitialize(); }` | `fabric-loader-0.20.1-sources.jar!net/fabricmc/api/ModInitializer.java` | 2026-11-20 |
| `ClientModInitializer` | `public interface ClientModInitializer { void onInitializeClient(); }` | `fabric-loader-0.20.1-sources.jar!net/fabricmc/api/ClientModInitializer.java` | 2026-11-20 |
| `ServerLifecycleEvents.SERVER_STARTING` | `Event<ServerStarting> SERVER_STARTING` (`void onServerStarting(MinecraftServer server)`) | `fabric-lifecycle-events-v1-...-sources.jar!net/fabricmc/fabric/api/event/lifecycle/v1/ServerLifecycleEvents.java` | 2026-11-20 |
| `ServerLifecycleEvents.SERVER_STOPPING` | `Event<ServerStopping> SERVER_STOPPING` (`void onServerStopping(MinecraftServer server)`) | `fabric-lifecycle-events-v1-...-sources.jar!net/fabricmc/fabric/api/event/lifecycle/v1/ServerLifecycleEvents.java` | 2026-11-20 |
| `ServerPlayConnectionEvents.JOIN` | `Event<Join> JOIN` (`void onPlayReady(ServerGamePacketListenerImpl handler, PacketSender sender, MinecraftServer server)`) | `fabric-networking-api-v1-...-sources.jar!net/fabricmc/fabric/api/networking/v1/ServerPlayConnectionEvents.java` | 2026-11-20 |
| `ClientPlayConnectionEvents.DISCONNECT` | `Event<Disconnect> DISCONNECT` (`void onPlayDisconnect(ClientPacketListener handler, Minecraft client)`) | `fabric-networking-api-v1-...-sources.jar!net/fabricmc/fabric/api/client/networking/v1/ClientPlayConnectionEvents.java` | 2026-11-20 |
| `PacketSender` | `public interface PacketSender` | `fabric-networking-api-v1-...-sources.jar!net/fabricmc/fabric/api/networking/v1/PacketSender.java` | 2026-11-20 |
| `CommandRegistrationCallback.EVENT` | `Event<CommandRegistrationCallback> EVENT` (`void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext registryAccess, Commands.CommandSelection environment)`) | `fabric-command-api-v2-...-sources.jar!net/fabricmc/fabric/api/command/v2/CommandRegistrationCallback.java` | 2026-11-20 |
| `FakePlayer` | `public class FakePlayer extends ServerPlayer` | `fabric-entity-events-v1-...-sources.jar!net/fabricmc/fabric/api/entity/FakePlayer.java` | 2026-11-20 |
| `Util.make` | `public static <T> T make(final T value, final Consumer<? super T> consumer)` | `minecraft-common-...-sources.jar!net/minecraft/util/Util.java` | 2026-11-20 |
| `ChatFormatting` | `public enum ChatFormatting` (`ChatFormatting.RED`, `ChatFormatting.values()`) | `minecraft-common-...-sources.jar!net/minecraft/ChatFormatting.java` | 2026-11-20 |
| `Language` | `public abstract class Language` (`public static Language getInstance()`, `public abstract String getOrDefault(final String elementId)`) | `minecraft-common-...-sources.jar!net/minecraft/locale/Language.java` | 2026-11-20 |
| `MinecraftServer` | `public abstract class MinecraftServer extends ReentrantBlockableEventLoop<TickTask> implements ServerInfo, CommandSource, ChunkIOErrorReporter` | `minecraft-common-...-sources.jar!net/minecraft/server/MinecraftServer.java` | 2026-11-20 |
| `ServerPlayer` | `public class ServerPlayer extends Player` (`public ServerPlayer connection`, etc.) | `minecraft-common-...-sources.jar!net/minecraft/server/level/ServerPlayer.java` | 2026-11-20 |
| `ServerGamePacketListenerImpl.getPlayer` | `public ServerPlayer getPlayer()` | `minecraft-common-...-sources.jar!net/minecraft/server/network/ServerGamePacketListenerImpl.java` | 2026-11-20 |
| `Entity.getDisplayName` | `public Component getDisplayName()` | `minecraft-common-...-sources.jar!net/minecraft/world/entity/Entity.java` | 2026-11-20 |
| `CommandSourceStack` | `public class CommandSourceStack implements SharedSuggestionProvider, ExecutionCommandSource<CommandSourceStack>` | `minecraft-common-...-sources.jar!net/minecraft/commands/CommandSourceStack.java` | 2026-11-20 |
| `Minecraft.execute` (`BlockableEventLoop.execute`) | `public void execute(final Runnable command)` (inherited by `public class Minecraft extends ReentrantBlockableEventLoop<Runnable>`) | `minecraft-common-...-sources.jar!net/minecraft/util/thread/BlockableEventLoop.java` & `minecraft-clientOnly-...-sources.jar!net/minecraft/client/Minecraft.java` | 2026-11-20 |


## Phase 4: Hats core (verified by Opus, 2026-11-20)
All signatures were read in the decompiled 26.3 / Fabric API 0.166.2 sources (`minecraft-common`/`minecraft-clientOnly` sources jars and the `fabric-*-sources.jar` files).

| Symbol | Exact signature | Verified in | Date |
|---|---|---|---|
| `AttachmentRegistry.create` | `public static <A> AttachmentType<A> create(Identifier id, Consumer<Builder<A>> consumer)` | `fabric-data-attachment-api-v1!AttachmentRegistry.java` | 2026-11-20 |
| `AttachmentRegistry.Builder` | `persistent(Codec<A>)`, `copyOnDeath()`, `syncWith(StreamCodec<? super RegistryFriendlyByteBuf, A>, AttachmentSyncPredicate)` | same file | 2026-11-20 |
| `AttachmentSyncPredicate` | `static all()`, `static targetOnly()` | `fabric-data-attachment-api-v1!AttachmentSyncPredicate.java` | 2026-11-20 |
| `AttachmentTarget` | `getAttached(AttachmentType<A>)`, `getAttachedOrElse(AttachmentType<A>, A)`, `setAttached(AttachmentType<A>, A)` | `fabric-data-attachment-api-v1!AttachmentTarget.java` | 2026-11-20 |
| `ServerEntityEvents.ENTITY_LOAD` | `Event<Load>` (`void onLoad(Entity entity, ServerLevel level)`) | `fabric-lifecycle-events-v1!ServerEntityEvents.java` | 2026-11-20 |
| `ServerLivingEntityEvents.AFTER_DEATH` | `Event<AfterDeath>` (`void afterDeath(LivingEntity entity, DamageSource damageSource)`) | `fabric-entity-events-v1!ServerLivingEntityEvents.java` | 2026-11-20 |
| `ServerLifecycleEvents.SERVER_STARTING` | `Event<ServerStarting>` (`void onServerStarting(MinecraftServer server)`) | `fabric-lifecycle-events-v1!ServerLifecycleEvents.java` | 2026-11-20 |
| `RenderStateDataKey.create` | `public static <T> RenderStateDataKey<T> create(Supplier<String> debugName)` | `fabric-rendering-v1!RenderStateDataKey.java` | 2026-11-20 |
| `FabricRenderState` | `getData(RenderStateDataKey<T>)`, `setData(RenderStateDataKey<T>, @Nullable T)`; injected into `EntityRenderState` | `fabric-rendering-v1!FabricRenderState.java` | 2026-11-20 |
| `LivingEntityRenderLayerRegistrationCallback.RegistrationHelper.register` | `<T extends EntityRenderState> void register(RenderLayer<T, ? extends EntityModel<T>> renderLayer)` | `fabric-rendering-v1!LivingEntityRenderLayerRegistrationCallback.java` | 2026-11-20 |
| `LevelExtractionEvents.END_EXTRACTION` | `Event<EndExtraction>` (`void endExtraction(LevelExtractionContext context)`) | `fabric-rendering-v1!level/LevelExtractionEvents.java` | 2026-11-20 |
| `EntityRenderer.createRenderState` | `public final S createRenderState(final T entity, final float partialTicks)` (mixin target, RETURN) | `minecraft-clientOnly!net/minecraft/client/renderer/entity/EntityRenderer.java` | 2026-11-20 |
| `LivingEntityRenderer.submit` | calls `this.model.setupAnim(state)` before `layer.submit(...)`, so layers see the posed model | `minecraft-clientOnly!.../entity/LivingEntityRenderer.java` | 2026-11-20 |
| `LivingEntityRenderer.getOverlayCoords` | `public static int getOverlayCoords(final LivingEntityRenderState state, final float whiteOverlayProgress)` | same file | 2026-11-20 |
| `RenderLayer` | `public RenderLayer(final RenderLayerParent<S, M> renderer)`, `public M getParentModel()`, `public abstract void submit(PoseStack, SubmitNodeCollector, int lightCoords, S state, float yRot, float xRot)` | `minecraft-clientOnly!.../entity/layers/RenderLayer.java` | 2026-11-20 |
| `CustomHeadLayer.submit` | pattern copied: `parentModel.root().translateAndRotate(poseStack)` then head transform | `minecraft-clientOnly!.../entity/layers/CustomHeadLayer.java` | 2026-11-20 |
| `OrderedSubmitNodeCollector.submitModelPart` | `default void submitModelPart(ModelPart, PoseStack, RenderType, int lightCoords, int overlayCoords, @Nullable UvMapping, int tintedColor, int outlineColor)` | `minecraft-clientOnly!.../renderer/OrderedSubmitNodeCollector.java` | 2026-11-20 |
| `ModelPart` | `public ModelPart(List<Cube>, Map<String, ModelPart>)`, `setPos(float,float,float)`, `setRotation(float,float,float)`, `public boolean visible`, `hasChild(String)`, `getChild(String)`, `translateAndRotate(PoseStack)` (rotation order Z, Y, X) | `minecraft-clientOnly!net/minecraft/client/model/geom/ModelPart.java` | 2026-11-20 |
| `ModelPart.Cube` | `public Cube(int xTexOffs, int yTexOffs, float minX, float minY, float minZ, float width, float height, float depth, float growX, float growY, float growZ, boolean mirror, float xTexSize, float yTexSize, Set<Direction> visibleFaces)` | same file | 2026-11-20 |
| `Model.root` | `public final ModelPart root()` | `minecraft-clientOnly!net/minecraft/client/model/Model.java` | 2026-11-20 |
| `RenderTypes.entityTranslucentCull` | `public static RenderType entityTranslucentCull(final Identifier texture)` | `minecraft-clientOnly!.../rendertype/RenderTypes.java` | 2026-11-20 |
| `RenderTypes.trimmedArmorGlint` | `public static RenderType trimmedArmorGlint()` (the glint-only pass vanilla submits over armor models) | same file; used by `EquipmentLayerRenderer` | 2026-11-20 |
| `PoseStack.rotateDegrees` | `public void rotateDegrees(final Axis axis, final float angle)` | `minecraft-clientOnly!com/mojang/blaze3d/vertex/PoseStack.java` | 2026-11-20 |
| `NativeImage` | `static read(byte[])`, `NativeImage(int,int,boolean)`, `getPixel(int,int)` / `setPixel(int,int,int)` (ARGB), `copyFrom(NativeImage)`, `close()` | `minecraft-clientOnly!com/mojang/blaze3d/platform/NativeImage.java` | 2026-11-20 |
| `DynamicTexture` | `public DynamicTexture(final Supplier<String> label, final NativeImage image)` (uploads in the constructor) | `minecraft-clientOnly!.../texture/DynamicTexture.java` | 2026-11-20 |
| `TextureManager` | `register(Identifier, AbstractTexture)`, `release(Identifier)` (removes and closes) | `minecraft-clientOnly!.../texture/TextureManager.java` | 2026-11-20 |
| `Identifier` | `fromNamespaceAndPath`, `tryParse(String)`, `tryBuild(String, String)`, `isValidNamespace(String)` | `minecraft-common!net/minecraft/resources/Identifier.java` | 2026-11-20 |
| `EntityType.getKey` | `public static Identifier getKey(final EntityType<?> type)` (entity types live in `EntityTypes`, ids in `EntityTypeIds`) | `minecraft-common!net/minecraft/world/entity/EntityType.java` | 2026-11-20 |
| `ArmorStand.isBaby` | returns `isSmall()`, so small armor stands use a head info's "baby" override | `minecraft-common!.../decoration/ArmorStand.java:458` | 2026-11-20 |
| `ServerPlayer.sendSystemMessage` | `public void sendSystemMessage(final Component message, final boolean overlay)` | `minecraft-common!net/minecraft/server/level/ServerPlayer.java` | 2026-11-20 |
| `DamageSource.getEntity` | `public @Nullable Entity getEntity()` (the "true source" of 1.16) | `minecraft-common!.../damagesource/DamageSource.java` | 2026-11-20 |
| `StreamCodec` | `composite(...)`, `map(Function, Function)`, `apply(CodecOperation)`, `cast()`; `ByteBufCodecs.list(int)`, `stringUtf8(int)`, `VAR_INT`, `BOOL` | `minecraft-common!net/minecraft/network/codec/{StreamCodec,ByteBufCodecs}.java` | 2026-11-20 |
| `Codec.recursive` / `listOf(int,int)` | DFU 10.0.21 `public static <A> Codec<A> recursive(String, Function<Codec<A>, Codec<A>>)`; `listOf(int, int)` | `javap` on `datafixerupper-10.0.21.jar` | 2026-11-20 |

## Phase 4: /hats commands & Suggestions (verified 2026-11-20 against decompiled 26.3 + Fabric sources)

| Symbol | Exact Signature | Source File Verified In | Date |
|---|---|---|---|
| `Commands.LEVEL_GAMEMASTERS` | `public static final PermissionCheck LEVEL_GAMEMASTERS = new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)` (`PermissionLevel.GAMEMASTERS` id = 2) | `net/minecraft/commands/Commands.java:167`, `Permissions.java`, `PermissionLevel.java` | 2026-11-20 |
| `Commands.hasPermission` | `public static <T extends PermissionSetSupplier> PermissionProviderCheck<T> hasPermission(final PermissionCheck permission)` | `net/minecraft/commands/Commands.java:543` | 2026-11-20 |
| `Commands.literal` / `argument` / `getDispatcher` | `static LiteralArgumentBuilder<CommandSourceStack> literal(String)`, `static <T> RequiredArgumentBuilder<CommandSourceStack, T> argument(String, ArgumentType<T>)`, `CommandDispatcher<CommandSourceStack> getDispatcher()` | `net/minecraft/commands/Commands.java:443,447,462` | 2026-11-20 |
| `CommandSourceStack.sendSuccess` / `sendFailure` / `getServer` | `void sendSuccess(Supplier<Component>, boolean)`, `void sendFailure(Component)`, `MinecraftServer getServer()` | `net/minecraft/commands/CommandSourceStack.java:431,474,505` | 2026-11-20 |
| `EntityArgument` | `static EntityArgument entity()`, `static Entity getEntity(CommandContext<CommandSourceStack>, String)`, `static EntityArgument entities()`, `static Collection<? extends Entity> getEntities(...)`, `static EntityArgument player()`, `static ServerPlayer getPlayer(...)` | `net/minecraft/commands/arguments/EntityArgument.java:46-80` | 2026-11-20 |
| `SharedSuggestionProvider.suggest` | `static CompletableFuture<Suggestions> suggest(Iterable<String> values, SuggestionsBuilder builder)` | `net/minecraft/commands/SharedSuggestionProvider.java:240` | 2026-11-20 |
| `Component.literal` / `translatable` / `translatableEscape` | `static MutableComponent literal(String)`, `static MutableComponent translatable(String, Object...)`, `static MutableComponent translatableEscape(String, Object...)` | `net/minecraft/network/chat/Component.java:135-147` | 2026-11-20 |
| `MinecraftServer.getCommands` | `public Commands getCommands()` (`MinecraftServer` inherits `BlockableEventLoop.execute(Runnable)`) | `net/minecraft/server/MinecraftServer.java:1665` | 2026-11-20 |
| `TestServerContext.runCommand` | `void runCommand(String command)` | `fabric-client-gametest-api-v1/.../TestServerContext.java` | 2026-11-20 |


## Phase 5: Hats GUI core (verified by Opus, 2026-11-20)
| Symbol | Exact signature | Verified in | Date |
|---|---|---|---|
| `KeyMapping` | `public KeyMapping(final String name, final int keysym, final KeyMapping.Category category)`; `KeyMapping.Category.INVENTORY` | `minecraft-clientOnly!net/minecraft/client/KeyMapping.java:87` | 2026-11-20 |
| `KeyMapping.consumeClick` | `public boolean consumeClick()`: counts presses, so a tap shorter than one tick is not lost (iChunUtil `KeyListener` drains it) | same file `:113` | 2026-11-20 |
| `InputConstants.KEY_H` | `11` (SDL scancode) | `minecraft-clientOnly!com/mojang/blaze3d/platform/InputConstants.java` | 2026-11-20 |
| `GuiGraphicsExtractor.entity` | `public void entity(final EntityRenderState renderState, final float scale, final Vector3fc translation, final Quaternionfc rotation, final @Nullable Quaternionfc overrideCameraAngle, final int x0, final int y0, final int x1, final int y1)` (pattern: `InventoryScreen.extractEntityInInventoryFollowsMouse`) | `minecraft-clientOnly!net/minecraft/client/gui/GuiGraphicsExtractor.java:1008` | 2026-11-20 |
| `EntityRenderDispatcher.getRenderer` / `EntityRenderer.createRenderState` | build a GUI-only render state for the preview, then override `HatRenderData` on it | `minecraft-clientOnly!.../entity/EntityRenderDispatcher.java`, `EntityRenderer.java` | 2026-11-20 |

## Phase 6: Tabula editor core (verified by Opus, 2026-11-20)
| Symbol | Exact signature | Verified in | Date |
|---|---|---|---|
| `PictureInPictureRenderer<T>` | `protected abstract void renderToTexture(T renderState, PoseStack poseStack, SubmitNodeCollector submitNodeCollector)`, `public abstract Class<T> getRenderStateClass()`, `protected abstract String getTextureLabel()`, `protected float getTranslateY(int height, int guiScale)`; `prepare` translates to (width/2, getTranslateY), scales by `guiScale * scale()` with z flipped, and uses an orthographic projection | `minecraft-clientOnly!net/minecraft/client/gui/render/pip/PictureInPictureRenderer.java` | 2026-11-20 |
| `PictureInPictureRenderState` | `x0() x1() y0() y1() scale() @Nullable scissorArea()` + `ScreenArea.bounds()`; `static getBounds(int x0, int y0, int x1, int y1, @Nullable ScreenRectangle scissorArea)` | `minecraft-clientOnly!net/minecraft/client/renderer/state/gui/pip/PictureInPictureRenderState.java` | 2026-11-20 |
| `GuiGraphicsExtractor.guiRenderState` / `scissorStack` | `public final GuiRenderState guiRenderState`; `public final ScissorStack scissorStack` with `public @Nullable ScreenRectangle peek()`; `GuiRenderState.addPicturesInPictureState(PictureInPictureRenderState)` is public | `GuiGraphicsExtractor.java:98,104,1480`; `GuiRenderState.java:74` | 2026-11-20 |
| `GuiGraphicsExtractor.nextStratum` | `public void nextStratum()` (draws after the earlier stratum, used for the gizmo over the viewport) | `GuiGraphicsExtractor.java:149` | 2026-11-20 |
| `PictureInPictureRendererRegistry.register` | `public static void register(Factory factory)`, `Factory#createRenderer(Context ctx)`; Fabric pools extra instances when one frame has several states of the same class | `fabric-rendering-v1!PictureInPictureRendererRegistry.java`, `impl/.../PictureInPictureRendererPool.java` | 2026-11-20 |
| `SubmitNodeCollector.submitCustomGeometry` | `void submitCustomGeometry(PoseStack poseStack, RenderType renderType, SubmitNodeCollector.CustomGeometryRenderer customGeometryRenderer)`; `CustomGeometryRenderer#render(PoseStack.Pose pose, VertexConsumer buffer)` | `OrderedSubmitNodeCollector.java:193`, `SubmitNodeCollector.java:9` | 2026-11-20 |
| `RenderTypes.lines` / `linesTranslucent` / `entityTranslucent` | `public static RenderType lines()` (opaque: ignores alpha), `linesTranslucent()`, `entityTranslucent(Identifier)` | `minecraft-clientOnly!.../rendertype/RenderTypes.java:635,758,762` | 2026-11-20 |
| `VertexConsumer` (lines) | `addVertex(PoseStack.Pose, float, float, float)`, `setColor(int)`, `setNormal(PoseStack.Pose, float, float, float)`, `VertexConsumer setLineWidth(float width)` | `minecraft-clientOnly!com/mojang/blaze3d/vertex/VertexConsumer.java:30,141` | 2026-11-20 |
| `Lighting.Entry.ENTITY_IN_UI` | `gameRenderer.lighting().setupFor(Lighting.Entry)` | `minecraft-clientOnly!com/mojang/blaze3d/platform/Lighting.java:77` | 2026-11-20 |
| `EntityModelSet.bakeLayer` / `ModelLayers.PLAYER` | `public ModelPart bakeLayer(final ModelLayerLocation id)`; `Minecraft.getEntityModels()` | `EntityModelSet.java:15`, `Minecraft.java:3004` | 2026-11-20 |
| `DefaultPlayerSkin.getDefaultTexture` | `public static Identifier getDefaultTexture()` | `minecraft-clientOnly!net/minecraft/client/resources/DefaultPlayerSkin.java:32` | 2026-11-20 |
| `LightCoordsUtil.FULL_BRIGHT` / `OverlayTexture.NO_OVERLAY` | `15728880`; `pack(0, 10)` | `minecraft-common!net/minecraft/util/LightCoordsUtil.java:9`; `OverlayTexture.java:12` | 2026-11-20 |
| `ModelPart.translateAndRotate` | translate(x/16, y/16, z/16), then `rotate(new Quaternionf().rotationZYX(zRot, yRot, xRot))`, then scale; repeated on JOML matrices for picking | `ModelPart.java:164` | 2026-11-20 |
| `ScreenEvents.AFTER_INIT` / `Screens.getWidgets` | `Event<AfterInit>` (`void afterInit(Minecraft client, Screen screen, int scaledWidth, int scaledHeight)`); `public static List<AbstractWidget> getWidgets(Screen screen)` (mutable) | `fabric-screen-api-v1!ScreenEvents.java:99,191`, `Screens.java:43` | 2026-11-20 |
| `Button.builder` / `Tooltip.create` | `public static Button.Builder builder(Component, Button.OnPress)`, `bounds(int,int,int,int)`, `build()`; `Tooltip.create(Component)` | `Button.java:21,86,100` | 2026-11-20 |
| `ContainerEventHandler` drags | `mouseDragged` and `mouseReleased` only forward button 1 (left); `mouseClicked` sets dragging only for button 1. The Tabula workspace captures right/middle drags itself | `minecraft-clientOnly!.../components/events/ContainerEventHandler.java:39-71` | 2026-11-20 |
| `InputWithModifiers` / `KeyEvent` | `hasControlDownWithQuirk()` (Cmd on macOS, `InputQuirks.EDIT_SHORTCUT_KEY_MODIFIER`), `hasShiftDown()`; `KeyEvent.key()` is the SDL scancode, `shortcutKey()` the layout keycode | `InputWithModifiers.java`, `KeyEvent.java`, `InputQuirks.java` | 2026-11-20 |
| `InputConstants.isKeyDown` / mouse buttons | `public static boolean isKeyDown(final int key)`; `KEY_LCONTROL 224`, `KEY_LGUI 227`, `KEY_RCONTROL 228`, `KEY_RGUI 231`, `KEY_DELETE 76`, `KEY_HOME 74`; `MOUSE_BUTTON_LEFT 1`, `MIDDLE 2`, `RIGHT 3` | `InputConstants.java` | 2026-11-20 |
| `TestInput` (Fabric client gametest) | key events are sent with modifiers `0`; `holdControl()` holds `KEY_LGUI` on macOS, `KEY_LCONTROL` elsewhere, so shortcuts also read the live key state | `fabric-client-gametest-api-v1!impl/.../TestInputImpl.java:108,192` | 2026-11-20 |

## Phase 6: Tabula panels & Hats export (verified 2026-11-20)
| Symbol | Exact signature | Verified in | Date |
|---|---|---|---|
| `FabricLoader.getGameDir` | `Path getGameDir()` | `fabric-loader-0.20.1.jar!net/fabricmc/loader/api/FabricLoader.java` | 2026-11-20 |
| `FabricLoader.getEntrypoints` | `<T> List<T> getEntrypoints(String key, Class<T> type)` | `fabric-loader-0.20.1.jar!net/fabricmc/loader/api/FabricLoader.java` | 2026-11-20 |
| `EditBox.setEditable` / `keyPressed` | `public void setEditable(final boolean isEditable)`; `public boolean keyPressed(final KeyEvent event)` (handles Backspace/Delete/arrows directly when focused) | `net/minecraft/client/gui/components/EditBox.java:272,548` | 2026-11-20 |
| `Screen.keyPressed` / `onClose` | checks `event.isEscape() && this.shouldCloseOnEsc()` before widget delegation and invokes `onClose()` | `net/minecraft/client/gui/screens/Screen.java:129,204` | 2026-11-20 |
| `I18n.get` | `public static String get(final String id, final Object... args)` | `net/minecraft/client/resources/language/I18n.java:11` | 2026-11-20 |
| `Mth.clamp` | `public static float clamp(final float value, final float min, final float max)` | `net/minecraft/util/Mth.java:102` | 2026-11-20 |
| `GuiGraphicsExtractor.enableScissor` / `disableScissor` | `public void enableScissor(final int x0, final int y0, final int x1, final int y1)`; `public void disableScissor()` | `net/minecraft/client/gui/GuiGraphicsExtractor.java:157,162` | 2026-11-20 |


## Phase 5: Hats Selection GUI & Focus Navigation (verified 2026-11-20 against decompiled 26.3 + Fabric sources)

| Symbol | Exact Signature | Source File Verified In | Date |
|---|---|---|---|
| `GuiGraphicsExtractor.blit` (colored) | `public void blit(RenderPipeline renderPipeline, Identifier texture, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight, int color)` | `net/minecraft/client/gui/GuiGraphicsExtractor.java:315` | 2026-11-20 |
| `RenderPipelines.GUI_TEXTURED` | `public static final RenderPipeline GUI_TEXTURED` | `net/minecraft/client/renderer/RenderPipelines.java:1207` | 2026-11-20 |
| `GuiGraphicsExtractor.enableScissor` / `disableScissor` | `public void enableScissor(int x0, int y0, int x1, int y1)`, `public void disableScissor()` | `net/minecraft/client/gui/GuiGraphicsExtractor.java:157,162` | 2026-11-20 |
| `GuiGraphicsExtractor.pose` | `public Matrix3x2fStack pose()` | `net/minecraft/client/gui/GuiGraphicsExtractor.java:145` | 2026-11-20 |
| `GuiEventListener` focus & bounds | `ComponentPath nextFocusPath(FocusNavigationEvent)`, `ComponentPath getCurrentFocusPath()`, `boolean capturesInput()`, `ScreenRectangle getRectangle()` | `net/minecraft/client/gui/components/events/GuiEventListener.java:50-76` | 2026-11-20 |
| `ContainerEventHandler.nextFocusPath` | `default @Nullable ComponentPath nextFocusPath(FocusNavigationEvent navigationEvent)` (handles `TabNavigation` and `ArrowNavigation`) | `net/minecraft/client/gui/components/events/ContainerEventHandler.java:131-145` | 2026-11-20 |
| `ComponentPath` | `static ComponentPath leaf(GuiEventListener)`, `static @Nullable ComponentPath path(ContainerEventHandler, @Nullable ComponentPath)` | `net/minecraft/client/gui/ComponentPath.java:8-15` | 2026-11-20 |
| `ScreenRectangle` | `public record ScreenRectangle(ScreenPosition position, int width, int height)` + `ScreenRectangle(int x, int y, int width, int height)` | `net/minecraft/client/gui/navigation/ScreenRectangle.java:8-13` | 2026-11-20 |
| `InputWithModifiers` (`KeyEvent`) | `boolean isEscape()`, `boolean isSelection()`, `boolean isConfirmation()`, `boolean isLeft()`, `boolean isRight()`, `boolean isUp()`, `boolean isDown()`, `boolean isCycleFocus()`, `boolean hasShiftDown()`, `boolean hasControlDown()` | `net/minecraft/client/input/InputWithModifiers.java:18-60`, `net/minecraft/client/input/KeyEvent.java:9` | 2026-11-20 |
| `Minecraft.resizeGui` | `public void resizeGui()` (recomputes `window.calculateScale` and calls `gui.screen().resize(...)`) | `net/minecraft/client/Minecraft.java:1512` | 2026-11-20 |
| `Window.getGuiScale` | `public int getGuiScale()` | `com/mojang/blaze3d/platform/Window.java:701` | 2026-11-20 |
| `TestInput.resizeWindow` | `void resizeWindow(int width, int height)` | `net/fabricmc/fabric/api/client/gametest/v1/TestInput.java:407` | 2026-11-20 |


## Phase 7 hardening

| Symbol | Signature | Source | Checked |
|---|---|---|---|
| `ClientTickEvents.END_CLIENT_TICK` | `Event<EndTick>`, `EndTick.onEndTick(Minecraft client)` | `fabric-lifecycle-events-v1/.../api/client/event/lifecycle/v1/ClientTickEvents.java:41,74` | 2026-11-20 |
| `Minecraft.reloadResourcePacks` | `public CompletableFuture<Void> reloadResourcePacks()` (what F3+T calls) | `net/minecraft/client/Minecraft.java:1027` | 2026-11-20 |
| `Minecraft.getFrameTimeNs` | `public long getFrameTimeNs()`: ns spent rendering the last frame | `net/minecraft/client/Minecraft.java:1543` | 2026-11-20 |
| `Gui.overlay` | `public @Nullable Overlay overlay()`: the loading overlay while a reload runs (`Minecraft.gui` is public final) | `net/minecraft/client/gui/Gui.java:296` | 2026-11-20 |
| `EntityTypes.ZOMBIE` | `public static final EntityType<Zombie> ZOMBIE` (26.3 moved the constants from `EntityType` to `EntityTypes`) | `net/minecraft/world/entity/EntityTypes.java:1076` | 2026-11-20 |
| `Commands.performPrefixedCommand` | `public void performPrefixedCommand(CommandSourceStack sender, String command)` (26.3 `time set` goes through world clocks, so tests use the command) | `net/minecraft/commands/Commands.java:316` | 2026-11-20 |
| `TextureManager.byPath` | `private final Map<Identifier, AbstractTexture> byPath`, read by reflection in the hardening gametest only | `net/minecraft/client/renderer/texture/TextureManager.java:30` | 2026-11-20 |

## UI kit (ADR-010, verified by Opus 2026-11-21 against the decompiled 26.3 sources)

| Symbol | Signature / behaviour | Source | Used by |
|---|---|---|---|
| `AbstractWidget.extractWidgetRenderState` | `protected abstract void extractWidgetRenderState(GuiGraphicsExtractor, int mouseX, int mouseY, float a)` | `net/minecraft/client/gui/components/AbstractWidget.java:90` | every widget |
| `AbstractWidget.nextFocusPath` | `public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent)`; returning null skips the widget in Tab order | `.../AbstractWidget.java:152` | `ScrubLabel` |
| `AbstractButton` | `public abstract void onPress(InputWithModifiers)` and `protected abstract void extractContents(GuiGraphicsExtractor, int, int, float)`; `keyPressed` presses on `isSelection()` (Enter/Space/keypad Enter) | `.../AbstractButton.java:29,37,61` | `TextButton`, `IconButton`, `Toggle`, `Dropdown` |
| `AbstractSliderButton` | `protected abstract void updateMessage()`, `protected abstract void applyValue()`, `protected void setValue(double)` (0..1) | `.../AbstractSliderButton.java:132,158,160` | `Slider` |
| `EditBox.isBordered` / `getInnerWidth` | sprite drawn only when `isBordered()`; text placed from the private `bordered` field; `getInnerWidth()` uses `isBordered()` | `.../EditBox.java:404,492,513,573` | `TextField` restyle |
| `EditBox.setFocused` | calls `Minecraft.onTextInputFocusChange(this, focused)` when editable: SDL3 text input follows focus | `.../EditBox.java:531-542` | `TextField` (SDL3 rule) |
| `GuiGraphicsExtractor` | `fill`, `fillGradient(x0,y0,x1,y1,top,bottom)` (vertical), `outline`, `enableScissor`/`disableScissor`, `requestCursor(CursorType)`, `setTooltipForNextFrame(Font, Component, x, y)`, `entity(EntityRenderState, float scale, Vector3fc, Quaternionfc, Quaternionfc, x0, y0, x1, y1)` | `net/minecraft/client/gui/GuiGraphicsExtractor.java:129,157,190,210,218,1008,1130` | `UiDraw`, `ColorPicker`, `ModelPreview` |
| Overlay screen pattern | parent `extractBackground` + `nextStratum()` + parent `extractRenderState(g, -1, -1, a)` + `nextStratum()` | `net/minecraft/client/gui/screens/friends/FriendsOverlayScreen.java:136-140` | `OverlayScreen`, `ConfirmDialog`, `Dropdown` popup |
| `Toast` | `getWantedVisibility()`, `update(ToastManager, long)`, `extractRenderState(GuiGraphicsExtractor, Font, long)`, `width()` default 160, `height()` | `net/minecraft/client/gui/components/toasts/Toast.java:17-45` | `UiToast` |
| `ToastManager.addToast` / `getNotificationDisplayTimeMultiplier` | `public void addToast(Toast)`, `public double getNotificationDisplayTimeMultiplier()`; the manager is `Minecraft.gui.toastManager()` | `.../toasts/ToastManager.java:141,162` | `UiToast` |
| `Mth.hsvToRgb` | `public static int hsvToRgb(float hue, float saturation, float value)` (hue 0..1) | `net/minecraft/util/Mth.java:465` | `ColorPicker` |
| `ARGB.srgbLerp` | `public static int srgbLerp(float alpha, int p0, int p1)` | `net/minecraft/util/ARGB.java:251` | `UiDraw.mix` |
| `MouseHandler.isLeftPressed` | `public boolean isLeftPressed()` | `net/minecraft/client/MouseHandler.java:347` | pressed state of buttons |
| `InputType.isKeyboard` | true for `KEYBOARD_ARROW`/`KEYBOARD_TAB`; `Minecraft.getLastInputType()` | `net/minecraft/client/InputType.java:13` | focus ring only after keyboard input |
| `Minecraft.resizeGui` | recomputes the GUI scale from `options.guiScale()` and resizes the open screen | `net/minecraft/client/Minecraft.java:1512` | `UiKitClientGameTest` scale sweep |
| `TestInput.resizeWindow` | `void resizeWindow(int width, int height)` | `fabric-client-gametest-api-v1/.../TestInput.java:407` | `UiKitClientGameTest` |
