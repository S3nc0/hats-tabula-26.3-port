# Cross-Review of Opus Architectural Documents

**Reviewer**: GEMINI (Worker)  
**Author**: OPUS (Coordinator)  
**Date**: 2026-11-20  
**Status**: **APPROVED WITH ENHANCEMENTS**

---

## 1. Overview & Verification Summary
We conducted a comprehensive review of Opus's Phase 0/1 architectural documentation (`docs/VERSIONS.md`, `docs/ADR-001-architecture.md`, `docs/ADR-002-gui.md`, and `docs/ADR-003-scope.md`). All claims regarding Minecraft 26.3 and Fabric API mechanics were cross-referenced against the decompiled 26.3 sources (`minecraft-common-*-sources.jar`, `minecraft-clientOnly-*-sources.jar`) and Fabric API 0.166.2+26.3 sources obtained during `genSources`.

---

## 2. Review of docs/VERSIONS.md
- **Findings**:
  - Minecraft 26.3 ("Wilderness Bound", released 2026-09-15) is fully unobfuscated; Mojang official names are present and verified in decompiled jars.
  - Fabric Loader `0.20.1`, Fabric Loom `1.19.4`, Gradle `9.9.1`, and Eclipse Temurin JDK 25 (`25.0.5+8 LTS`) resolve cleanly and execute builds without issue.
  - Mojang Minecraft 26.3 version metadata specifies `com.google.code.gson:gson:2.14.0`. This version was configured for `:tabula-format` (`compileOnly` + `testImplementation`).
  - The open checks in `VERSIONS.md` are now fully verified: Loom 1.19.4 supports `splitEnvironmentSourceSets()` and `genSources` under Gradle 9.9.1 on Java 25.
- **Verdict**: **Approved**.

---

## 3. Review of docs/ADR-001: Architecture, Modules, IDs, Data and Sync
- **Findings**:
  - **Module Layout**: 4-module layout (`:tabula-format`, `:ichunutil`, `:hats`, `:tabula`) builds cleanly. `:tabula-format` is pure Java 25 with no Minecraft dependencies and a verified check task enforcing no `net.minecraft` or `com.mojang` imports. Jar-in-Jar via Loom's `include` works as intended.
  - **Build Mechanics**: Under `net.fabricmc.fabric-loom` 1.19.4, `disableObfuscation = true` is active. Bytecode inspection of Loom confirmed that the `mappings` configuration is not registered and calling layered mappings throws `UnsupportedOperationException`. Standard `implementation` is used instead of `modImplementation`.
  - **Render Layer Registration Callback**:
    - *ADR-001 noted*: "One vanilla-style RenderLayer added to living-entity renderers through Fabric's living-entity layer registration callback (exact 26.3 name UNVERIFIED)."
    - *Verified 26.3 Symbol*: Confirmed in `fabric-rendering-v1-27.3.1+28694c565d-sources.jar` as:
      `net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback`
      Method signature: `void registerLayers(EntityType<? extends LivingEntity> entityType, LivingEntityRenderer<?, ?, ?> entityRenderer, RegistrationHelper registrationHelper, EntityRendererProvider.Context context)`.
      In 26.3, Fabric migrated from the old `FeatureRenderer` terminology to `RenderLayer` and `EntityRenderState`.
  - **Persistence & Networking**:
    - Persistence via `AttachmentRegistry.createPersistent(Identifier, Codec)` from `fabric-data-attachment-api-v1` verified.
    - Networking via `PayloadTypeRegistry.playC2S()` / `playS2C()` and `ServerPlayNetworking.registerGlobalReceiver(...)` from `fabric-networking-api-v1` verified.
  - **Relocated Package Structure**: Relocating original packages to `ichunport.<mod>` avoids class collisions and is confirmed working across all entrypoints.
- **Verdict**: **Approved**.

---

## 4. Review of docs/ADR-002: GUI Framework
- **Findings**:
  - **Port Strategy**: Porting iChunUtil 1.21.5 BNS GUI to 26.3 rather than rewriting on vanilla screens is well-justified by Tabula's docking, hierarchies, and widget architecture.
  - **SDL3 & Text Focus Verification**:
    - Checked `com.mojang.blaze3d.platform.TextInputManager` in decompiled client sources.
    - Verified that Minecraft 26.3 integrates LWJGL SDL3 bindings (`org.lwjgl.sdl.SDLKeyboard`, `SDLMouse`).
    - Verified `Minecraft.getInstance().textInputManager()` and `Minecraft.getInstance().onTextInputFocusChange(GuiEventListener element, boolean isFocused)` exist and delegate to SDL text-input lifecycle methods (`SDL_StartTextInput`, `SDL_StopTextInput`, `SDL_SetTextInputArea`).
    - Verified `InputConstants` mouse constants changed from 0-indexed (GLFW) to 1-indexed (SDL3): `MOUSE_BUTTON_LEFT = 1`, `MOUSE_BUTTON_MIDDLE = 2`, `MOUSE_BUTTON_RIGHT = 3`. ADR-002's prohibition on raw numeric literals is critical.
- **Verdict**: **Approved**.

---

## 5. Review of docs/ADR-003: Scope (MVP vs. Later)
- **Findings**:
  - Splitting scope into MVP (core hat loading, drops, rendering, inventory persistence, and Tabula editing/exporting) and Later (Hat Launcher, live multi-client sessions, advancements, legacy Techne import) keeps initial gates achievable and avoids sprawl.
  - Parsing `hats-worth` metadata during MVP ensures forward-compatibility for future trading features.
- **Verdict**: **Approved**.
