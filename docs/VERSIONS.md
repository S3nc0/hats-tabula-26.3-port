# Target versions

Checked 2026-11-20 against the official metadata endpoints listed below. This is **Phase 0 data, not yet build-verified**: Phase 1 confirms it with a real `./gradlew build`.

| Component | Prompt assumed | Actual (2026-11-20) | Source |
|---|---|---|---|
| Minecraft | 26.3 | **26.3**, stable, released 2026-09-15T11:23:02Z | meta.fabricmc.net/v2/versions/game, Mojang version manifest |
| Obfuscation | unobfuscated | **Confirmed**: the 26.3 version JSON has `client`/`server` downloads and no `client_mappings`/`server_mappings` | piston-meta.mojang.com version JSON |
| Java | 25 | **25** (`javaVersion.majorVersion = 25`, runtime `java-runtime-epsilon`) | Mojang version JSON |
| Fabric Loader | 0.19.5+ | **0.20.1** (latest stable; 0.19.5 is no longer the stable tag) | meta.fabricmc.net/v2/versions/loader |
| Fabric API | latest for 26.3 | **0.166.2+26.3** | maven.fabricmc.net fabric-api maven-metadata.xml |
| Fabric Loom | 1.17 | **1.19.4** (latest non-alpha; 1.20.0 is alpha). Plugin id `net.fabricmc.fabric-loom` | maven.fabricmc.net plugin marker metadata |
| Gradle | 9.6.0 | Loom 1.19.4 declares `org.gradle.plugin.api-version = 9.8.0`, so **Gradle >= 9.8.0** is needed. The current Gradle release is 9.9.1. | fabric-loom-1.19.4.module, services.gradle.org |

## Differences from the brief
- Loom **1.17 → 1.19.4**, so Gradle **9.6.0 → 9.8.0 or newer** (proposal: 9.9.1).
- Loader **0.19.5 → 0.20.1**.

## Open checks for Phase 1 (UNVERIFIED until a build runs)
- Loom 1.19.4 builds MC 26.3 and supports `splitEnvironmentSourceSets()` + `genSources`.
- Fabric API 0.166.2+26.3 resolves together with Loader 0.20.1.
- Local JDK: **Eclipse Temurin 25.0.5+8 LTS** (installed 2026-11-20 via `brew install --cask temurin@25`, at `/Library/Java/JavaVirtualMachines/temurin-25.jdk`).

Not checked: the IntelliJ ≥ 2025.3 mixin note, and the SDL3/`textInputManager` claims (those belong in API_NOTES.md after genSources).

## Decisions confirmed by the human (2026-11-20)
- Mod IDs: `ichunutil_port`, `hats_port`, `tabula_port`.
