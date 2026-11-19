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
