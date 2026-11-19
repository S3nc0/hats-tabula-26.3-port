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
| `PayloadTypeRegistry` | `public static PayloadTypeRegistry<RegistryFriendlyByteBuf> playC2S()` / `playS2C()` | `fabric-networking-api-v1-...-sources.jar!PayloadTypeRegistry.java` | 2026-11-20 |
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

