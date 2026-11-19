# ADR-001: Architecture, modules, IDs, data and sync

Status: **Accepted** (2026-11-20). Mod IDs were confirmed by the human. 26.3 symbols named here are UNVERIFIED until they appear in docs/API_NOTES.md.

## Modules (one Gradle multi-project)
| Gradle project | Mod ID | Depends on | Minecraft? |
|---|---|---|---|
| `:tabula-format` | none (plain library, bundled via jar-in-jar) | nothing but Gson (provided by MC at runtime; `compileOnly` + test `implementation`) | **No.** Pure Java 25; a build check fails on any `net.minecraft` import. |
| `:ichunutil` | `ichunutil_port` | Fabric API | Yes |
| `:hats` | `hats_port` | `:ichunutil`, `:tabula-format` | Yes |
| `:tabula` | `tabula_port` | `:ichunutil`, `:tabula-format` | Yes |

- Fabric only. iChunUtil 1.21.5's `common` + `fabric` + `LoaderDelegate` indirection is **collapsed into one module**, since we have no Forge/NeoForge targets. Loader-abstraction classes are deleted, not ported.
- Every MC module uses Loom `splitEnvironmentSourceSets()`: `src/main` (common/server) and `src/client`. Client code physically cannot be referenced from `main`.
- Plugin: `net.fabricmc.fabric-loom` (the non-remapping plugin for unobfuscated 26.x). Use plain `implementation`, with no `mappings` line and no Parchment. Versions are in docs/VERSIONS.md / gradle.properties.

## Packages
Original packages `me.ichun.mods.<mod>` are relocated to **`ichunport.<mod>`** (for example, `me.ichun.mods.hats.common.hats.HatInfo` becomes `ichunport.hats.common.hats.HatInfo`). The sub-package structure is kept 1:1, so diffs against reference/ stay readable. Reason: if an official iChun jar is ever installed alongside ours, identical class names would crash the game.

## Data model and authority
- **Server-authoritative.** The server owns: each player's hat inventory (unlocked hats + counts), each player's worn hat + colour, each mob's assigned hat, and spawn/drop rolls. Clients send only *requests* (for example "wear hat X with colour Y"). The server validates ownership, string lengths (hat name ≤ 128 chars, ≤ 32 accessories), colour ranges, and a rate limit of ≤ 10 requests/second per player.
- **Hat identity on the wire:** the hat's path name plus a content hash (SHA-1 of the `.tbl` bytes). Model files are never sent by default; clients use their own `config/hats/`. Mismatches render a fallback or nothing. Server→client model transfer is **deferred to "later"** (ADR-003).
- **Persistence:** Fabric Data Attachment API.
  - `hats_port:player_hats` on players: persistent, `copyOnDeath`, synced to the owner only.
  - `hats_port:entity_hat` on mobs: persistent, synced to all trackers.
  - Every codec is a record with a leading `int version` field (currently 1), so it can migrate. Missing or invalid data decodes to empty defaults, never a crash.
- **Networking:** `CustomPacketPayload` + `StreamCodec` per packet, registered through Fabric's payload registry. The handler body runs on the server/client thread through the context's executor. Packets are small and change-driven (no per-tick sends).

## Threading
| Work | Thread |
|---|---|
| Scanning + parsing `config/hats/*.tbl` (tabula-format) | background executor; publishes an immutable snapshot by atomic swap |
| Texture upload / release | render thread only, through `Minecraft.execute` / reload apply stage |
| Attachments, rolls, packet handling | server thread |
| Render-state extraction / submission | render thread; reads only the immutable snapshot + extracted state |

## Rendering
- One vanilla-style `RenderLayer` added to living-entity renderers through Fabric's living-entity layer registration callback (exact 26.3 name UNVERIFIED).
- Hat data (hat id, colour, alpha, HeadInfo transform) is copied into the entity render state during **extraction**. Submission never touches the live entity. Mechanism (Fabric render-state data hook vs. a minimal mixin on `extractRenderState`) is decided in Phase 4 after reading genSources; it is H-01 in PHASE0_OPEN_QUESTIONS.md.
- Tabula models become a baked mesh (built per `.tbl`, cached by content hash) drawn through the same submission path vanilla uses for entity model parts. No immediate-mode GL.

## Mixins
Last resort only. `defaultRequire: 1`, no `@Overwrite`, and every mixin carries a "why no API covers this" comment.

## License
LGPL-3.0. `COPYING` + `COPYING.LESSER` at the repo root. Original headers are kept, plus "Modified 2026 for the 26.3 Fabric port". iChun is credited in each `fabric.mod.json` (`authors` / `contributors`) and the README. Names are "Hats (26.3 Port)" and so on, never presented as official.
