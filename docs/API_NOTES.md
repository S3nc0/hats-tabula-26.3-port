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

