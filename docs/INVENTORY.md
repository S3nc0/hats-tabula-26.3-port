# Comprehensive Class Inventory & Dependency Analysis

This document indexes every `.java` source file across all four reference repositories, detailing each class's one-line purpose, supported feature IDs, Forge/iChunUtil/Fabric dependencies, and porting risk rating (`L` / `M` / `H`).

---

## Verification Check: Disk Files vs Table Rows

A strict script verification was executed to count physical `.java` files on disk against the cataloged table rows in this document:

| Repository | Disk `.java` Count | Table Rows Cataloged | Match Status |
|---|:---:|:---:|:---:|
| `hats-1.16` | **70** | **70** | **100% MATCH** |
| `tabula-1.16` | **52** | **52** | **100% MATCH** |
| `ichunutil-1.16` | **119** | **119** | **100% MATCH** |
| `ichunutil-1.21.5` | **125** | **125** | **100% MATCH** |
| **TOTAL** | **366** | **366** | **100% COMPLETE (366/366)** |

> [!IMPORTANT]
> Every single Java source file in all four reference repositories is cataloged below without omission.

---

## Hats 1.16 (Forge) — 70 Classes
*Hats mod client and server source classes*

### Package `me.ichun.mods.hats.client.config` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ConfigClient` | Client configuration definition for rendering preferences, first-person view, and UI. | HAT-15 | FML Lifecycle, iChunUtil Config | **L** |

### Package `me.ichun.mods.hats.client.core` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EventHandlerClient` | Client event listener handling keybind inputs, client ticks, and rendering dispatches. | HAT-06, HAT-15 | Forge Events, iChunUtil Core, iChunUtil Tracker | **M** |

### Package `me.ichun.mods.hats.client.entity` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EntityDummy` | Dummy entity representation used for UI preview rendering in GUI workspaces. | HAT-06 | @OnlyIn, FML Lifecycle, Forge Events, iChunUtil Core, iChunUtil Render, iChunUtil Tracker | **M** |

### Package `me.ichun.mods.hats.client.gui` (3 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `IHatSetter` | Interface for GUI elements or windows that can receive and apply selected hat data. | HAT-06, HAT-08 | Minecraft Vanilla Only | **L** |
| `TutorialHandler` | Manages tutorial display state, steps, and persistence for new users. | HAT-06 | iChunUtil BNS GUI | **L** |
| `WorkspaceHats` | Primary fullscreen BNS workspace screen for Hats customization, preview, and selection. | HAT-06, HAT-07, HAT-08 | iChunUtil BNS GUI, iChunUtil Core | **H** |

### Package `me.ichun.mods.hats.client.gui.window` (11 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `WindowAllHats` | Sub-window displaying grid of all discovered and available hats. | HAT-06 | iChunUtil BNS GUI | **M** |
| `WindowHalfGreyout` | Modal overlay dimmer window providing focused background greyout. | HAT-06 | iChunUtil BNS GUI | **L** |
| `WindowHatManagement` | Sub-window containing primary hat equip, unequip, customize, and color buttons. | HAT-06, HAT-07, HAT-08 | FML Lifecycle, iChunUtil BNS GUI | **M** |
| `WindowHatOptions` | Settings popup window allowing users to toggle visual hat rendering options in-game. | HAT-15 | iChunUtil BNS GUI, iChunUtil Render | **M** |
| `WindowHatSorter` | Popup dialog allowing user to configure and apply active sorting and filtering criteria. | HAT-06 | iChunUtil BNS GUI | **M** |
| `WindowHatsList` | Scrollable container window hosting the filtered hat entries. | HAT-06 | iChunUtil BNS GUI, iChunUtil Render | **M** |
| `WindowInputReceiver` | Abstract window capturing keyboard and mouse input events. | HAT-06 | iChunUtil BNS GUI | **M** |
| `WindowSetAccessory` | Modal window for browsing and selecting accessories attached to an active base hat. | HAT-08 | iChunUtil BNS GUI, iChunUtil Render | **M** |
| `WindowSetColouriser` | Color selection modal window with HSB sliders and RGB picker for dynamic recoloring. | HAT-07 | iChunUtil BNS GUI, iChunUtil Render | **H** |
| `WindowSidebar` | Sidebar utility window for auxiliary navigation and quick links. | HAT-06 | iChunUtil BNS GUI | **M** |
| `WindowTutorial` | Interactive tutorial popup window explaining Hats UI controls to first-time users. | HAT-06 | iChunUtil BNS GUI, iChunUtil Render | **L** |

### Package `me.ichun.mods.hats.client.gui.window.element` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ElementHatRender` | BNS UI element executing 3D OpenGL viewport rendering of interactive hat model preview. | HAT-06, HAT-07 | iChunUtil BNS GUI, iChunUtil Render | **H** |
| `ElementHatsScrollView` | Custom scrollview element displaying hat grid items with pagination and smooth scroll. | HAT-06 | iChunUtil BNS GUI, iChunUtil Render | **M** |

### Package `me.ichun.mods.hats.client.layer` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `LayerHat` | Entity render layer injecting 3D hat rendering onto players and living entities in world. | HAT-09, HAT-14 | iChunUtil Core, iChunUtil HeadInfo | **H** |

### Package `me.ichun.mods.hats.client.model` (3 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ModelHat` | Client model wrapper converting Tabula Project geometry into Minecraft renderable vertices. | HAT-09 | @OnlyIn, iChunUtil Tabula | **H** |
| `ModelHatLauncher` | Tabula-based custom 3D model for the handheld Hat Launcher weapon item. | HAT-10 | @OnlyIn | **M** |
| `ModelRendererDragonHook` | Specialized model renderer hook handling Ender Dragon neck and head matrix transformations. | HAT-09, HAT-14 | iChunUtil HeadInfo | **H** |

### Package `me.ichun.mods.hats.client.module.tabula` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `HatsTabulaPlugin` | Tabula plugin adding Hats toolbar integration to directly open/export hats from Tabula. | HAT-01, TAB-11 | @OnlyIn, iChunUtil BNS GUI, iChunUtil Tabula | **L** |

### Package `me.ichun.mods.hats.client.render` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ItemRenderHatLauncher` | Custom item renderer rendering 3D ModelHatLauncher in player hand and GUI inventory. | HAT-10 | iChunUtil Core, iChunUtil Render | **H** |
| `RenderHatEntity` | Entity renderer rendering the flying 3D hat projectile launched from Hat Launcher. | HAT-10 | FML Lifecycle | **H** |

### Package `me.ichun.mods.hats.client.toast` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `NewHatPartToast` | Minecraft Toast implementation showing on-screen notification when a new hat is unlocked. | HAT-04, HAT-13 | @OnlyIn | **M** |
| `Toast` | Abstract base toast class managing rendering timings and background banners. | HAT-13 | @OnlyIn | **L** |

### Package `me.ichun.mods.hats.common` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `Hats` | Main mod class initializing Hats, registering packet channel, config, and setup hooks. | HAT-01, HAT-11, HAT-15 | @OnlyIn, FML Lifecycle, Forge API, Forge Events, Forge Network, iChunUtil Core, iChunUtil HeadInfo, iChunUtil Network | **M** |

### Package `me.ichun.mods.hats.common.command` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `CommandHats` | Brigadier command registering `/hats` with unlock, give, rehatify, and test subcommands. | HAT-12 | Forge Network, iChunUtil Core, iChunUtil HeadInfo | **M** |
| `HatInfosArgument` | Brigadier argument type offering auto-completion of registered hat names in commands. | HAT-12 | Minecraft Vanilla Only | **L** |

### Package `me.ichun.mods.hats.common.config` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ConfigServer` | Server configuration definition for spawn rates, whitelist/blacklist, pools, and tokens. | HAT-02, HAT-03 | FML Lifecycle, iChunUtil Config, iChunUtil Tabula | **L** |

### Package `me.ichun.mods.hats.common.core` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EventHandlerServer` | Server event listener handling mob spawning, entity death drops, player join, and sync. | HAT-03, HAT-04, HAT-05, HAT-11 | Forge API, Forge Events, Forge Network, iChunUtil HeadInfo | **H** |

### Package `me.ichun.mods.hats.common.entity` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EntityHat` | Custom projectile entity launched by Hat Launcher carrying hat data to target. | HAT-10 | @OnlyIn, Forge Network, iChunUtil Core | **M** |

### Package `me.ichun.mods.hats.common.hats` (5 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EnumRarity` | Enum defining hat rarity tiers, text colors, and default weight distribution. | HAT-02 | Minecraft Vanilla Only | **L** |
| `HatHandler` | Core manager handling mob hat assignment, weighted random pools, and entity checks. | HAT-02, HAT-03 | @OnlyIn, Forge Network, iChunUtil Core, iChunUtil HeadInfo | **M** |
| `HatInfo` | Data model representing loaded hat, metadata, colorizer, accessories, and model cache. | HAT-01, HAT-02, HAT-07, HAT-08 | @OnlyIn, FML Lifecycle, iChunUtil Core, iChunUtil HeadInfo, iChunUtil Render, iChunUtil Tabula | **H** |
| `HatPool` | Collection of hats grouped into a designated drop/spawn pool. | HAT-02, HAT-03 | None (Pure Java) | **L** |
| `HatResourceHandler` | Handles filesystem discovery, unzipping default hats, and registry of loaded HatInfo. | HAT-01 | FML Lifecycle, iChunUtil Core, iChunUtil Tabula | **M** |

### Package `me.ichun.mods.hats.common.hats.advancement` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `Advancements` | Defines and registers custom advancement criteria triggers for unlocking hats. | HAT-13 | FML Lifecycle, Forge Events, iChunUtil Core | **M** |

### Package `me.ichun.mods.hats.common.hats.sort` (12 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `FilterContributor` | Sorting and filtering logic for hat collection: Contributor. | HAT-06 | None (Pure Java) | **L** |
| `FilterHas` | Sorting and filtering logic for hat collection: Has. | HAT-06 | None (Pure Java) | **L** |
| `FilterHasAccessories` | Sorting and filtering logic for hat collection: HasAccessories. | HAT-06 | None (Pure Java) | **L** |
| `FilterNotFavourite` | Sorting and filtering logic for hat collection: NotFavourite. | HAT-06 | None (Pure Java) | **L** |
| `FilterUndiscovered` | Sorting and filtering logic for hat collection: Undiscovered. | HAT-06 | None (Pure Java) | **L** |
| `HatSorter` | Sorting and filtering logic for hat collection: Hat. | HAT-06 | None (Pure Java) | **L** |
| `SortHandler` | Sorting and filtering logic for hat collection: SortHandler. | HAT-06 | None (Pure Java) | **L** |
| `SorterAlphabetical` | Sorting and filtering logic for hat collection: Alphabetical. | HAT-06 | None (Pure Java) | **L** |
| `SorterCount` | Sorting and filtering logic for hat collection: Count. | HAT-06 | None (Pure Java) | **L** |
| `SorterDiscovered` | Sorting and filtering logic for hat collection: Discovered. | HAT-06 | None (Pure Java) | **L** |
| `SorterFavourite` | Sorting and filtering logic for hat collection: Favourite. | HAT-06 | None (Pure Java) | **L** |
| `SorterRarity` | Sorting and filtering logic for hat collection: Rarity. | HAT-06 | None (Pure Java) | **L** |

### Package `me.ichun.mods.hats.common.item` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ItemHatLauncher` | Weapon item firing hat projectiles with right-click and opening ammo selection on sneak. | HAT-10 | @OnlyIn, FML Lifecycle, Forge API, Forge Network, iChunUtil Core | **M** |

### Package `me.ichun.mods.hats.common.packet` (15 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `PacketEntityHatDetails` | Network packet handling client/server synchronization: EntityHatDetails. | HAT-11 | @OnlyIn, Forge Events, iChunUtil Network | **M** |
| `PacketEntityHatEntityDetails` | Network packet handling client/server synchronization: EntityHatEntityDetails. | HAT-11 | @OnlyIn, Forge Events, iChunUtil Network | **M** |
| `PacketGiveHat` | Network packet handling client/server synchronization: GiveHat. | HAT-11 | Forge Events, iChunUtil Network | **M** |
| `PacketHatCustomisation` | Network packet handling client/server synchronization: HatCustomisation. | HAT-11 | Forge Events, iChunUtil Network | **M** |
| `PacketHatFragment` | Network packet handling client/server synchronization: HatFragment. | HAT-11 | @OnlyIn, FML Lifecycle, Forge Events, iChunUtil Network | **H** |
| `PacketHatLauncherCustomisation` | Network packet handling client/server synchronization: HatLauncherCustomisation. | HAT-11 | Forge Events, iChunUtil Network | **M** |
| `PacketHatsList` | Network packet handling client/server synchronization: HatsList. | HAT-11 | Forge Events, iChunUtil Core, iChunUtil Network | **H** |
| `PacketHatsListResponse` | Network packet handling client/server synchronization: HatsListResponse. | HAT-11 | @OnlyIn, Forge Events, iChunUtil BNS GUI, iChunUtil Core, iChunUtil Network | **H** |
| `PacketHeadInfos` | Network packet handling client/server synchronization: HeadInfos. | HAT-11 | Forge Events, iChunUtil HeadInfo, iChunUtil Network | **M** |
| `PacketNewHatPart` | Network packet handling client/server synchronization: NewHatPart. | HAT-11 | @OnlyIn, Forge Events, iChunUtil Network | **M** |
| `PacketPing` | Network packet handling client/server synchronization: Ping. | HAT-11 | FML Lifecycle, Forge Events, iChunUtil HeadInfo, iChunUtil Network | **M** |
| `PacketRehatify` | Network packet handling client/server synchronization: Rehatify. | HAT-11 | @OnlyIn, Forge Events, iChunUtil Core, iChunUtil Network | **M** |
| `PacketRequestEntityHatDetails` | Network packet handling client/server synchronization: RequestEntityHatDetails. | HAT-11 | Forge Events, iChunUtil Network | **M** |
| `PacketRequestHeadInfos` | Network packet handling client/server synchronization: RequestHeadInfos. | HAT-11 | Forge Events, iChunUtil HeadInfo, iChunUtil Network | **M** |
| `PacketUpdateHats` | Network packet handling client/server synchronization: UpdateHats. | HAT-11 | @OnlyIn, Forge Events, iChunUtil Network | **M** |

### Package `me.ichun.mods.hats.common.thread` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ThreadReadHats` | Background thread reading and parsing `.tbl` files from disk into memory. | HAT-01 | @OnlyIn, FML Lifecycle | **M** |

### Package `me.ichun.mods.hats.common.world` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `HatsSavedData` | World saved data storing player hat inventory, active hats, and persistent state. | HAT-05 | Forge API | **H** |

---

## Tabula 1.16 (Forge) — 52 Classes
*Tabula model editor mod source classes*

### Package `me.ichun.mods.tabula.client.core` (3 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ConfigClient` | Client configuration for editor grid display, keybindings, and render options. | TAB-01 | FML Lifecycle, iChunUtil Config | **L** |
| `EventHandlerClient` | Client event listener handling editor key shortcuts and title screen button injection. | TAB-01 | Forge Events, iChunUtil Tabula | **M** |
| `ResourceHelper` | Utility helper resolving texture resources and asset streams. | TAB-01, TAB-05 | FML Lifecycle | **L** |

### Package `me.ichun.mods.tabula.client.export` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ExportList` | Registry of supported model exporter types (Java, Block JSON, Texture, HeadInfo). | TAB-09, TAB-10 | iChunUtil Tabula | **L** |

### Package `me.ichun.mods.tabula.client.export.types` (6 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ExportBlockJson` | Exporter logic or UI dialog for exporting model data: ExportBlockJson. | TAB-09, TAB-10 | iChunUtil BNS GUI, iChunUtil Tabula | **M** |
| `ExportHandInfo` | Exporter logic or UI dialog for exporting model data: ExportHandInfo. | TAB-09, TAB-10 | iChunUtil BNS GUI, iChunUtil Core, iChunUtil HeadInfo, iChunUtil Tabula | **M** |
| `ExportHeadInfo` | Exporter logic or UI dialog for exporting model data: ExportHeadInfo. | TAB-09, TAB-10 | iChunUtil BNS GUI, iChunUtil HeadInfo, iChunUtil Tabula | **M** |
| `ExportJava` | Exporter logic or UI dialog for exporting model data: ExportJava. | TAB-09, TAB-10 | iChunUtil BNS GUI, iChunUtil Tabula | **M** |
| `ExportProjectTexture` | Exporter logic or UI dialog for exporting model data: ExportProjectTexture. | TAB-09, TAB-10 | iChunUtil Tabula | **M** |
| `ExportTextureMap` | Exporter logic or UI dialog for exporting model data: ExportTextureMap. | TAB-09, TAB-10 | iChunUtil Tabula | **M** |

### Package `me.ichun.mods.tabula.client.export.types.handInfo` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `WindowExportHandInfo` | Exporter logic or UI dialog for exporting model data: WindowExportHandInfo. | TAB-09, TAB-10 | iChunUtil BNS GUI, iChunUtil Core, iChunUtil Tabula | **M** |

### Package `me.ichun.mods.tabula.client.export.types.headInfo` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ModelGooglyEye` | 3D googly eye model used as visual preview in HeadInfo positioning tool. | TAB-10 | Minecraft Vanilla Only | **M** |
| `PreviewRenderHandler` | Renders entity preview with dynamic googly eyes in HeadInfo export window. | TAB-10 | iChunUtil HeadInfo, iChunUtil Tabula | **H** |

### Package `me.ichun.mods.tabula.client.gui` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `IProjectInfo` | Interface for editor components accessing active Tabula project metadata. | TAB-01, TAB-02 | Minecraft Vanilla Only | **L** |
| `WorkspaceTabula` | Fullscreen master workspace screen hosting Tabula 3D viewport and dock windows. | TAB-01 | iChunUtil BNS GUI, iChunUtil Core, iChunUtil HeadInfo, iChunUtil Render, iChunUtil Tabula | **H** |

### Package `me.ichun.mods.tabula.client.gui.window` (8 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `WindowBoxInfo` | Inspector window for editing box dimensions, position offset, dilation, and mirror. | TAB-04 | iChunUtil BNS GUI, iChunUtil Tabula | **H** |
| `WindowChat` | In-editor chat window for multiplayer collaborative editing sessions. | TAB-14 | iChunUtil BNS GUI | **M** |
| `WindowInputReceiver` | Abstract window capturing keyboard shortcuts and text input for editor. | TAB-01, TAB-04 | iChunUtil BNS GUI | **M** |
| `WindowModelTree` | Hierarchical parts tree window managing model parts, children, and visibility. | TAB-03 | iChunUtil BNS GUI, iChunUtil Tabula | **H** |
| `WindowPartInfo` | Inspector window for editing part pivot points, rotation angles, and UV offsets. | TAB-04 | iChunUtil BNS GUI, iChunUtil Tabula | **H** |
| `WindowProjectNavigator` | Quick navigation panel showing project outline and part hierarchy. | TAB-03 | iChunUtil BNS GUI, iChunUtil Render | **M** |
| `WindowTexture` | 2D texture sheet inspector window displaying texture map and UV rectangles. | TAB-05 | iChunUtil BNS GUI, iChunUtil Core, iChunUtil Render, iChunUtil Tabula | **H** |
| `WindowToolbar` | Top menu toolbar hosting New, Open, Save, Undo, Redo, and Export buttons. | TAB-01, TAB-02, TAB-06 | iChunUtil BNS GUI, iChunUtil Core, iChunUtil Tabula | **M** |

### Package `me.ichun.mods.tabula.client.gui.window.element` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ElementProjectButton` | UI button element displaying project thumbnail and metadata in file dialogs. | TAB-02 | iChunUtil BNS GUI | **L** |

### Package `me.ichun.mods.tabula.client.gui.window.popup` (13 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `WindowEditProject` | Modal dialog popup window for editor workflow: WindowEditProject. | TAB-02, TAB-07, TAB-08, TAB-12 | iChunUtil BNS GUI, iChunUtil Tabula | **M** |
| `WindowExport` | Exporter logic or UI dialog for exporting model data: WindowExport. | TAB-09, TAB-10 | iChunUtil BNS GUI, iChunUtil Tabula | **M** |
| `WindowExportBlockJson` | Exporter logic or UI dialog for exporting model data: WindowExportBlockJson. | TAB-09, TAB-10 | iChunUtil BNS GUI, iChunUtil Tabula | **M** |
| `WindowExportHeadInfo` | Exporter logic or UI dialog for exporting model data: WindowExportHeadInfo. | TAB-09, TAB-10 | iChunUtil BNS GUI, iChunUtil HeadInfo, iChunUtil Tabula | **M** |
| `WindowExportJava` | Exporter logic or UI dialog for exporting model data: WindowExportJava. | TAB-09, TAB-10 | iChunUtil BNS GUI, iChunUtil Tabula | **M** |
| `WindowGhostProject` | Modal dialog popup window for editor workflow: WindowGhostProject. | TAB-02, TAB-07, TAB-08, TAB-12 | iChunUtil BNS GUI, iChunUtil Tabula | **M** |
| `WindowImportMCProject` | Modal dialog popup window for editor workflow: WindowImportMCProject. | TAB-02, TAB-07, TAB-08, TAB-12 | iChunUtil BNS GUI, iChunUtil Core, iChunUtil Render, iChunUtil Tabula | **M** |
| `WindowImportProject` | Modal dialog popup window for editor workflow: WindowImportProject. | TAB-02, TAB-07, TAB-08, TAB-12 | iChunUtil BNS GUI, iChunUtil Tabula | **M** |
| `WindowNewProject` | Modal dialog popup window for editor workflow: WindowNewProject. | TAB-02, TAB-07, TAB-08, TAB-12 | iChunUtil BNS GUI, iChunUtil Tabula | **M** |
| `WindowNewTexture` | Modal dialog popup window for editor workflow: WindowNewTexture. | TAB-02, TAB-07, TAB-08, TAB-12 | iChunUtil BNS GUI, iChunUtil Core | **M** |
| `WindowOpenProject` | Modal dialog popup window for editor workflow: WindowOpenProject. | TAB-02, TAB-07, TAB-08, TAB-12 | iChunUtil BNS GUI, iChunUtil Tabula | **M** |
| `WindowSaveAs` | Modal dialog popup window for editor workflow: WindowSaveAs. | TAB-02, TAB-07, TAB-08, TAB-12 | iChunUtil BNS GUI, iChunUtil Tabula | **M** |
| `WindowSaveOverwrite` | Modal dialog popup window for editor workflow: WindowSaveOverwrite. | TAB-02, TAB-07, TAB-08, TAB-12 | iChunUtil BNS GUI, iChunUtil Tabula | **M** |

### Package `me.ichun.mods.tabula.client.model` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ModelVoxel` | Rendering helper rendering individual voxel cubes with wireframe or textured faces. | TAB-01, TAB-04 | iChunUtil Tabula | **H** |
| `ModelWaxTablet` | Decorative 3D model representing the wax tablet modeling tool. | TAB-01 | Minecraft Vanilla Only | **L** |

### Package `me.ichun.mods.tabula.client.render` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `TileRendererTabulaRasa` | Block entity renderer rendering user-selected 3D Tabula model on pedestal in world. | TAB-13 | Minecraft Vanilla Only | **H** |

### Package `me.ichun.mods.tabula.client.tabula` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `Mainframe` | Core editor controller managing 3D camera, viewport raycasts, undo/redo, and rendering. | TAB-01, TAB-04, TAB-06 | Forge API, iChunUtil BNS GUI, iChunUtil Core, iChunUtil Tabula | **H** |

### Package `me.ichun.mods.tabula.common` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `Tabula` | Main mod class for Tabula model editor, initializing networking, blocks, and events. | TAB-01, TAB-13, TAB-14 | @OnlyIn, FML Lifecycle, Forge API, Forge Events, iChunUtil Network, iChunUtil Tabula | **M** |

### Package `me.ichun.mods.tabula.common.block` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `BlockTabulaRasa` | In-world block displaying custom Tabula models when right-clicked. | TAB-13 | Minecraft Vanilla Only | **M** |

### Package `me.ichun.mods.tabula.common.packet` (8 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `PacketChat` | Network packet supporting multiplayer collaborative editing sessions: Chat. | TAB-14 | @OnlyIn, Forge Events, iChunUtil Network | **M** |
| `PacketEditorStatus` | Network packet supporting multiplayer collaborative editing sessions: EditorStatus. | TAB-14 | @OnlyIn, Forge Events, iChunUtil Network | **M** |
| `PacketKillSession` | Network packet supporting multiplayer collaborative editing sessions: KillSession. | TAB-14 | @OnlyIn, Forge Events, iChunUtil Network | **M** |
| `PacketListenerChange` | Network packet supporting multiplayer collaborative editing sessions: ListenerChange. | TAB-14 | @OnlyIn, Forge Events, iChunUtil Network | **M** |
| `PacketPing` | Network packet supporting multiplayer collaborative editing sessions: Ping. | TAB-14 | @OnlyIn, Forge Events, iChunUtil Network | **M** |
| `PacketProjectFragment` | Network packet supporting multiplayer collaborative editing sessions: ProjectFragment. | TAB-14 | FML Lifecycle, Forge Events, iChunUtil Core, iChunUtil Network, iChunUtil Tabula | **H** |
| `PacketRequestProject` | Network packet supporting multiplayer collaborative editing sessions: RequestProject. | TAB-14 | Forge Events, iChunUtil Core, iChunUtil Network, iChunUtil Tabula | **H** |
| `PacketRequestSession` | Network packet supporting multiplayer collaborative editing sessions: RequestSession. | TAB-14 | @OnlyIn, Forge Events, iChunUtil Network | **M** |

### Package `me.ichun.mods.tabula.common.tileentity` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `TileEntityTabulaRasa` | Block entity storing active model filename and rotation for Tabula Rasa display. | TAB-13 | @OnlyIn, iChunUtil Tabula | **M** |

---

## iChunUtil 1.16 (Forge) — 119 Classes
*Legacy utility library providing BNS GUI, HeadInfo, and Tabula project tools*

### Package `me.ichun.mods.ichunutil.api.client.hand` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `HandInfo` | Data model describing item hand positioning offsets and rotation matrices. | TAB-10, Shared Library | @OnlyIn, FML Lifecycle, iChunUtil Core, iChunUtil HeadInfo | **L** |

### Package `me.ichun.mods.ichunutil.api.common` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `PlacementCorrector` | Interface adjusting item placement matrices relative to entity pose. | TAB-10, Shared Library | @OnlyIn | **L** |

### Package `me.ichun.mods.ichunutil.api.common.head` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `HeadInfo` | Core HeadInfo system component: HeadInfo. | HAT-14, TAB-10, Shared Library | @OnlyIn, FML Lifecycle, iChunUtil Core | **M** |
| `HeadInfoDelegate` | Core HeadInfo system component: HeadInfoDelegate. | HAT-14, TAB-10, Shared Library | @OnlyIn | **M** |

### Package `me.ichun.mods.ichunutil.api.common.head.entity` (16 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `HeadBat` | Entity-specific head positioning rules and bone anchors for Bat. | HAT-14, Shared HeadInfo | @OnlyIn, iChunUtil HeadInfo | **M** |
| `HeadBee` | Entity-specific head positioning rules and bone anchors for Bee. | HAT-14, Shared HeadInfo | @OnlyIn, iChunUtil HeadInfo | **M** |
| `HeadBodyHorse` | Entity-specific head positioning rules and bone anchors for BodyHorse. | HAT-14, Shared HeadInfo | @OnlyIn, iChunUtil HeadInfo | **M** |
| `HeadCat` | Entity-specific head positioning rules and bone anchors for Cat. | HAT-14, Shared HeadInfo | @OnlyIn, iChunUtil HeadInfo | **M** |
| `HeadEnderman` | Entity-specific head positioning rules and bone anchors for Enderman. | HAT-14, Shared HeadInfo | @OnlyIn, iChunUtil HeadInfo | **M** |
| `HeadGhast` | Entity-specific head positioning rules and bone anchors for Ghast. | HAT-14, Shared HeadInfo | @OnlyIn, iChunUtil HeadInfo | **M** |
| `HeadLlama` | Entity-specific head positioning rules and bone anchors for Llama. | HAT-14, Shared HeadInfo | @OnlyIn, iChunUtil HeadInfo | **M** |
| `HeadMagmaCube` | Entity-specific head positioning rules and bone anchors for MagmaCube. | HAT-14, Shared HeadInfo | @OnlyIn, iChunUtil HeadInfo | **M** |
| `HeadParrot` | Entity-specific head positioning rules and bone anchors for Parrot. | HAT-14, Shared HeadInfo | @OnlyIn, iChunUtil HeadInfo | **M** |
| `HeadRabbit` | Entity-specific head positioning rules and bone anchors for Rabbit. | HAT-14, Shared HeadInfo | @OnlyIn, iChunUtil HeadInfo | **M** |
| `HeadSheep` | Entity-specific head positioning rules and bone anchors for Sheep. | HAT-14, Shared HeadInfo | @OnlyIn, iChunUtil HeadInfo | **M** |
| `HeadShulker` | Entity-specific head positioning rules and bone anchors for Shulker. | HAT-14, Shared HeadInfo | @OnlyIn, iChunUtil HeadInfo | **M** |
| `HeadSnowman` | Entity-specific head positioning rules and bone anchors for Snowman. | HAT-14, Shared HeadInfo | @OnlyIn, iChunUtil HeadInfo | **M** |
| `HeadSpider` | Entity-specific head positioning rules and bone anchors for Spider. | HAT-14, Shared HeadInfo | @OnlyIn, iChunUtil HeadInfo | **M** |
| `HeadWither` | Entity-specific head positioning rules and bone anchors for Wither. | HAT-14, Shared HeadInfo | iChunUtil HeadInfo | **M** |
| `HeadWolf` | Entity-specific head positioning rules and bone anchors for Wolf. | HAT-14, Shared HeadInfo | @OnlyIn, iChunUtil HeadInfo | **M** |

### Package `me.ichun.mods.ichunutil.client.core` (3 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ConfigClient` | iChunUtil 1.16 utility class (ConfigClient) supporting mod lifecycle, events, or data. | Shared Library | FML Lifecycle, iChunUtil BNS GUI, iChunUtil Config, iChunUtil Core, iChunUtil HeadInfo | **M** |
| `EventHandlerClient` | iChunUtil 1.16 utility class (EventHandlerClient) supporting mod lifecycle, events, or data. | Shared Library | Forge Events, iChunUtil Config, iChunUtil Core, iChunUtil Render | **M** |
| `ResourceHelper` | iChunUtil 1.16 utility class (ResourceHelper) supporting mod lifecycle, events, or data. | Shared Library | FML Lifecycle, iChunUtil BNS GUI, iChunUtil Core | **M** |

### Package `me.ichun.mods.ichunutil.client.gui.bns` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `Theme` | BNS UI framework component (Theme) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | Forge API | **L** |
| `Workspace` | BNS UI framework component (Workspace) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | Forge API, Forge Events, iChunUtil BNS GUI, iChunUtil Core, iChunUtil Render | **H** |

### Package `me.ichun.mods.ichunutil.client.gui.bns.window` (10 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `Fragment` | BNS UI framework component (Fragment) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI, iChunUtil Render | **L** |
| `IWindows` | BNS UI framework component (IWindows) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `Window` | BNS UI framework component (Window) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI, iChunUtil Core, iChunUtil Render | **M** |
| `WindowConfirmation` | BNS UI framework component (WindowConfirmation) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `WindowContextMenu` | BNS UI framework component (WindowContextMenu) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `WindowDock` | BNS UI framework component (WindowDock) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI, iChunUtil Core | **M** |
| `WindowEditList` | BNS UI framework component (WindowEditList) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `WindowGreyout` | BNS UI framework component (WindowGreyout) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI, iChunUtil Render | **M** |
| `WindowPopup` | BNS UI framework component (WindowPopup) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `WindowYesNoCancel` | BNS UI framework component (WindowYesNoCancel) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |

### Package `me.ichun.mods.ichunutil.client.gui.bns.window.constraint` (3 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `Constraint` | BNS UI framework component (Constraint) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | Minecraft Vanilla Only | **L** |
| `IConstrainable` | BNS UI framework component (IConstrainable) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | None (Pure Java) | **L** |
| `IConstrained` | BNS UI framework component (IConstrained) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | None (Pure Java) | **L** |

### Package `me.ichun.mods.ichunutil.client.gui.bns.window.view` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `View` | BNS UI framework component (View) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **L** |
| `ViewEditList` | BNS UI framework component (ViewEditList) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **L** |

### Package `me.ichun.mods.ichunutil.client.gui.bns.window.view.element` (24 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `Element` | BNS UI framework component (Element) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI, iChunUtil Render | **M** |
| `ElementButton` | BNS UI framework component (ElementButton) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `ElementButtonRotatable` | BNS UI framework component (ElementButtonRotatable) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `ElementButtonTextured` | BNS UI framework component (ElementButtonTextured) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI, iChunUtil Render | **H** |
| `ElementCheckbox` | BNS UI framework component (ElementCheckbox) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `ElementClickable` | BNS UI framework component (ElementClickable) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `ElementContextMenu` | BNS UI framework component (ElementContextMenu) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `ElementDropdownContextMenu` | BNS UI framework component (ElementDropdownContextMenu) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI, iChunUtil Render | **M** |
| `ElementFertile` | BNS UI framework component (ElementFertile) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `ElementList` | BNS UI framework component (ElementList) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI, iChunUtil Core, iChunUtil Render | **M** |
| `ElementNumberInput` | BNS UI framework component (ElementNumberInput) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI, iChunUtil Render | **H** |
| `ElementPadding` | BNS UI framework component (ElementPadding) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `ElementProgressBar` | BNS UI framework component (ElementProgressBar) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `ElementRightClickable` | BNS UI framework component (ElementRightClickable) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `ElementScrollBar` | BNS UI framework component (ElementScrollBar) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI, iChunUtil Render | **M** |
| `ElementScrollView` | BNS UI framework component (ElementScrollView) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `ElementSharedSpace` | BNS UI framework component (ElementSharedSpace) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `ElementTextField` | BNS UI framework component (ElementTextField) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI, iChunUtil Core | **H** |
| `ElementTextWrapper` | BNS UI framework component (ElementTextWrapper) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `ElementTexture` | BNS UI framework component (ElementTexture) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI, iChunUtil Render | **H** |
| `ElementToggle` | BNS UI framework component (ElementToggle) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `ElementToggleRotatable` | BNS UI framework component (ElementToggleRotatable) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `ElementToggleTextable` | BNS UI framework component (ElementToggleTextable) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI | **M** |
| `ElementToggleTextured` | BNS UI framework component (ElementToggleTextured) providing windowing, constraints, or widgets. | HAT-06, TAB-01, Shared Library | iChunUtil BNS GUI, iChunUtil Render | **H** |

### Package `me.ichun.mods.ichunutil.client.gui.config` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `WorkspaceConfigs` | Configuration framework component (WorkspaceConfigs) supporting annotations and file sync. | HAT-15, TAB-01, Shared Library | FML Lifecycle, iChunUtil BNS GUI, iChunUtil Config, iChunUtil Core | **L** |

### Package `me.ichun.mods.ichunutil.client.gui.config.window` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `WindowConfigs` | Configuration framework component (WindowConfigs) supporting annotations and file sync. | HAT-15, TAB-01, Shared Library | iChunUtil BNS GUI, iChunUtil Config | **L** |
| `WindowValues` | Configuration framework component (WindowValues) supporting annotations and file sync. | HAT-15, TAB-01, Shared Library | iChunUtil BNS GUI, iChunUtil Config | **L** |

### Package `me.ichun.mods.ichunutil.client.gui.config.window.view` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ViewConfigs` | Configuration framework component (ViewConfigs) supporting annotations and file sync. | HAT-15, TAB-01, Shared Library | FML Lifecycle, iChunUtil BNS GUI, iChunUtil Config | **L** |
| `ViewValues` | Configuration framework component (ViewValues) supporting annotations and file sync. | HAT-15, TAB-01, Shared Library | iChunUtil BNS GUI, iChunUtil Config | **L** |

### Package `me.ichun.mods.ichunutil.client.gui.mouse` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `MouseHelper` | iChunUtil 1.16 utility class (MouseHelper) supporting mod lifecycle, events, or data. | Shared Library | Minecraft Vanilla Only | **M** |

### Package `me.ichun.mods.ichunutil.client.item` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ItemEffectHandler` | Gameplay utility for attached entities or dual-handed weapon items (ItemEffectHandler). | HAT-10, Shared Library | @OnlyIn, Forge API, Forge Events, iChunUtil Core | **M** |

### Package `me.ichun.mods.ichunutil.client.key` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `KeyBind` | iChunUtil 1.16 utility class (KeyBind) supporting mod lifecycle, events, or data. | Shared Library | FML Lifecycle, Forge API, Forge Events | **M** |

### Package `me.ichun.mods.ichunutil.client.model` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ModelBee` | iChunUtil 1.16 utility class (ModelBee) supporting mod lifecycle, events, or data. | Shared Library | Minecraft Vanilla Only | **M** |

### Package `me.ichun.mods.ichunutil.client.model.item` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `IModel` | iChunUtil 1.16 utility class (IModel) supporting mod lifecycle, events, or data. | Shared Library | Minecraft Vanilla Only | **M** |
| `ItemModelRenderer` | Gameplay utility for attached entities or dual-handed weapon items (ItemModelRenderer). | HAT-10, Shared Library | Forge API, iChunUtil Core | **H** |

### Package `me.ichun.mods.ichunutil.client.model.tabula` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ModelRotationPoint` | Tabula model rendering engine (ModelRotationPoint) compiling project parts into render buffers. | HAT-09, TAB-01, Shared Library | Minecraft Vanilla Only | **H** |
| `ModelTabula` | Tabula model rendering engine (ModelTabula) compiling project parts into render buffers. | HAT-09, TAB-01, Shared Library | iChunUtil Tabula | **H** |

### Package `me.ichun.mods.ichunutil.client.model.util` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ModelHelper` | iChunUtil 1.16 utility class (ModelHelper) supporting mod lifecycle, events, or data. | Shared Library | iChunUtil Core, iChunUtil Tabula | **M** |

### Package `me.ichun.mods.ichunutil.client.render` (3 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `LatchedEntityRenderer` | Rendering helper (LatchedEntityRenderer) handling native images, OpenGL states, or entity rendering. | HAT-07, HAT-09, Shared Library | FML Lifecycle, iChunUtil Core | **H** |
| `NativeImageTexture` | Rendering helper (NativeImageTexture) handling native images, OpenGL states, or entity rendering. | HAT-07, HAT-09, Shared Library | Minecraft Vanilla Only | **H** |
| `RenderHelper` | Rendering helper (RenderHelper) handling native images, OpenGL states, or entity rendering. | HAT-07, HAT-09, Shared Library | @OnlyIn, FML Lifecycle, iChunUtil Core | **H** |

### Package `me.ichun.mods.ichunutil.client.toast` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ToastGui` | iChunUtil 1.16 utility class (ToastGui) supporting mod lifecycle, events, or data. | Shared Library | @OnlyIn | **M** |

### Package `me.ichun.mods.ichunutil.client.tracker` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ClientEntityTracker` | Client/server entity tracking utility (ClientEntityTracker) monitoring entity visibility/render state. | HAT-09, Shared Library | @OnlyIn, FML Lifecycle, Forge API, Forge Events, iChunUtil Core, iChunUtil Render, iChunUtil Tracker | **M** |

### Package `me.ichun.mods.ichunutil.client.tracker.entity` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EntityTracker` | Client/server entity tracking utility (EntityTracker) monitoring entity visibility/render state. | HAT-09, Shared Library | @OnlyIn, Forge Network, iChunUtil Tracker | **M** |

### Package `me.ichun.mods.ichunutil.client.tracker.render` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `RenderTracker` | Rendering helper (RenderTracker) handling native images, OpenGL states, or entity rendering. | HAT-07, HAT-09, Shared Library | FML Lifecycle, iChunUtil Tracker | **H** |

### Package `me.ichun.mods.ichunutil.client.tracker.tag` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `Tag` | Client/server entity tracking utility (Tag) monitoring entity visibility/render state. | HAT-09, Shared Library | iChunUtil Tracker | **M** |

### Package `me.ichun.mods.ichunutil.common` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `iChunUtil` | iChunUtil 1.16 utility class (iChunUtil) supporting mod lifecycle, events, or data. | Shared Library | @OnlyIn, FML Lifecycle, Forge API, Forge Events, iChunUtil Config, iChunUtil Core, iChunUtil HeadInfo | **M** |

### Package `me.ichun.mods.ichunutil.common.advancement.criterion` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `CodeDefinedTrigger` | iChunUtil 1.16 utility class (CodeDefinedTrigger) supporting mod lifecycle, events, or data. | Shared Library | Minecraft Vanilla Only | **M** |
| `ValueAtOrAboveTrigger` | iChunUtil 1.16 utility class (ValueAtOrAboveTrigger) supporting mod lifecycle, events, or data. | Shared Library | Minecraft Vanilla Only | **M** |

### Package `me.ichun.mods.ichunutil.common.config` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ConfigBase` | Configuration framework component (ConfigBase) supporting annotations and file sync. | HAT-15, TAB-01, Shared Library | FML Lifecycle, Forge API, iChunUtil BNS GUI, iChunUtil Config, iChunUtil Core | **L** |

### Package `me.ichun.mods.ichunutil.common.config.annotations` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `CategoryDivider` | Configuration framework component (CategoryDivider) supporting annotations and file sync. | HAT-15, TAB-01, Shared Library | None (Pure Java) | **L** |
| `Prop` | Configuration framework component (Prop) supporting annotations and file sync. | HAT-15, TAB-01, Shared Library | None (Pure Java) | **L** |

### Package `me.ichun.mods.ichunutil.common.core` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EventHandlerServer` | iChunUtil 1.16 utility class (EventHandlerServer) supporting mod lifecycle, events, or data. | Shared Library | Forge Events | **M** |

### Package `me.ichun.mods.ichunutil.common.data` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `AdvancementGen` | iChunUtil 1.16 utility class (AdvancementGen) supporting mod lifecycle, events, or data. | Shared Library | iChunUtil Core | **M** |
| `LootTableGen` | iChunUtil 1.16 utility class (LootTableGen) supporting mod lifecycle, events, or data. | Shared Library | iChunUtil Core | **M** |

### Package `me.ichun.mods.ichunutil.common.entity` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `LatchedEntity` | Gameplay utility for attached entities or dual-handed weapon items (LatchedEntity). | HAT-10, Shared Library | @OnlyIn, Forge Network | **M** |

### Package `me.ichun.mods.ichunutil.common.entity.util` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EntityHelper` | iChunUtil 1.16 utility class (EntityHelper) supporting mod lifecycle, events, or data. | Shared Library | @OnlyIn, FML Lifecycle, Forge API, Forge Events, iChunUtil Core | **M** |

### Package `me.ichun.mods.ichunutil.common.head` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `HeadHandler` | Core HeadInfo system component: HeadHandler. | HAT-14, TAB-10, Shared Library | FML Lifecycle, Forge Events, iChunUtil Core, iChunUtil HeadInfo | **H** |

### Package `me.ichun.mods.ichunutil.common.head.entity` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `HeadTesting` | Entity-specific head positioning rules and bone anchors for Testing. | HAT-14, Shared HeadInfo | iChunUtil HeadInfo | **M** |

### Package `me.ichun.mods.ichunutil.common.item` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `DualHandedItem` | Gameplay utility for attached entities or dual-handed weapon items (DualHandedItem). | HAT-10, Shared Library | Minecraft Vanilla Only | **M** |

### Package `me.ichun.mods.ichunutil.common.module.tabula` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `TabulaPlugin` | Tabula format parser/writer component (TabulaPlugin) handling JSON models and archives. | HAT-01, TAB-02, Shared Library | @OnlyIn, iChunUtil BNS GUI, iChunUtil Tabula | **M** |

### Package `me.ichun.mods.ichunutil.common.module.tabula.formats` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ImportList` | Tabula format parser/writer component (ImportList) handling JSON models and archives. | HAT-01, TAB-02, Shared Library | iChunUtil Core, iChunUtil Tabula | **M** |

### Package `me.ichun.mods.ichunutil.common.module.tabula.formats.types` (3 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `Exporter` | Tabula format parser/writer component (Exporter) handling JSON models and archives. | HAT-01, TAB-02, Shared Library | @OnlyIn, iChunUtil BNS GUI, iChunUtil Tabula | **M** |
| `Importer` | Tabula format parser/writer component (Importer) handling JSON models and archives. | HAT-01, TAB-02, Shared Library | iChunUtil Tabula | **M** |
| `ImporterTabula` | Tabula format parser/writer component (ImporterTabula) handling JSON models and archives. | HAT-01, TAB-02, Shared Library | iChunUtil Core, iChunUtil Tabula | **H** |

### Package `me.ichun.mods.ichunutil.common.module.tabula.legacy.importer` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ImportTabulaLegacy` | Tabula format parser/writer component (ImportTabulaLegacy) handling JSON models and archives. | HAT-01, TAB-02, Shared Library | iChunUtil Core, iChunUtil Tabula | **M** |

### Package `me.ichun.mods.ichunutil.common.module.tabula.legacy.project` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ProjectInfo` | Tabula format parser/writer component (ProjectInfo) handling JSON models and archives. | HAT-01, TAB-02, Shared Library | None (Pure Java) | **M** |
| `TechneConverter` | Tabula format parser/writer component (TechneConverter) handling JSON models and archives. | HAT-01, TAB-02, Shared Library | None (Pure Java) | **M** |

### Package `me.ichun.mods.ichunutil.common.module.tabula.project` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `Identifiable` | Tabula format parser/writer component (Identifiable) handling JSON models and archives. | HAT-01, TAB-02, Shared Library | None (Pure Java) | **M** |
| `Project` | Tabula format parser/writer component (Project) handling JSON models and archives. | HAT-01, TAB-02, Shared Library | @OnlyIn, FML Lifecycle, iChunUtil Core, iChunUtil Render, iChunUtil Tabula | **H** |

### Package `me.ichun.mods.ichunutil.common.module.techne` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `TC1Json` | iChunUtil 1.16 utility class (TC1Json) supporting mod lifecycle, events, or data. | Shared Library | None (Pure Java) | **M** |
| `TC2Info` | iChunUtil 1.16 utility class (TC2Info) supporting mod lifecycle, events, or data. | Shared Library | iChunUtil Core | **M** |

### Package `me.ichun.mods.ichunutil.common.network` (3 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `AbstractPacket` | Network channel / packet fragmentation utility (AbstractPacket). | HAT-11, TAB-14, Shared Library | Forge Events | **H** |
| `PacketChannel` | Network channel / packet fragmentation utility (PacketChannel). | HAT-11, TAB-14, Shared Library | FML Lifecycle, Forge Events, Forge Network, iChunUtil Core | **H** |
| `PacketDataFragment` | Network channel / packet fragmentation utility (PacketDataFragment). | HAT-11, TAB-14, Shared Library | FML Lifecycle | **H** |

### Package `me.ichun.mods.ichunutil.common.resource` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ResourceReloadListener` | iChunUtil 1.16 utility class (ResourceReloadListener) supporting mod lifecycle, events, or data. | Shared Library | Forge API, Forge Events, iChunUtil Core | **M** |

### Package `me.ichun.mods.ichunutil.common.util` (3 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EventCalendar` | iChunUtil 1.16 utility class (EventCalendar) supporting mod lifecycle, events, or data. | Shared Library | None (Pure Java) | **M** |
| `IOUtil` | iChunUtil 1.16 utility class (IOUtil) supporting mod lifecycle, events, or data. | Shared Library | iChunUtil Core | **M** |
| `ObfHelper` | iChunUtil 1.16 utility class (ObfHelper) supporting mod lifecycle, events, or data. | Shared Library | FML Lifecycle | **M** |

---

## iChunUtil 1.21.5 (Multi-Loader / Fabric) — 125 Classes
*Modern multi-loader library providing modern BNS GUI, TOML config, and Fabric data attachments*

### Package `me.ichun.mods.ichunutil.client.core` (3 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ConfigClient` | iChunUtil 1.21.5 common utility class (ConfigClient). | Modern Library | iChunUtil BNS GUI, iChunUtil Config, iChunUtil Core | **M** |
| `EventHandlerClient` | iChunUtil 1.21.5 common utility class (EventHandlerClient). | Modern Library | iChunUtil Core | **M** |
| `ResourceHelper` | iChunUtil 1.21.5 common utility class (ResourceHelper). | Modern Library | iChunUtil BNS GUI, iChunUtil Core | **M** |

### Package `me.ichun.mods.ichunutil.client.entity` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EntityHelperClient` | Entity helper and persistent data attachment handler (EntityHelperClient). | HAT-05, Modern Persistence | iChunUtil Core | **M** |

### Package `me.ichun.mods.ichunutil.client.gui.bns` (5 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `Fragment` | Modernized BNS GUI framework component (Fragment) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI, iChunUtil Render | **L** |
| `Rectangle` | Modernized BNS GUI framework component (Rectangle) for 1.21.5+. | HAT-06, TAB-01, Modern Library | Minecraft Vanilla Only | **L** |
| `TextureDefinition` | Modernized BNS GUI framework component (TextureDefinition) for 1.21.5+. | HAT-06, TAB-01, Modern Library | None (Pure Java) | **L** |
| `Theme` | Modernized BNS GUI framework component (Theme) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil Core | **L** |
| `Workspace` | Modernized BNS GUI framework component (Workspace) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI, iChunUtil Core, iChunUtil Render | **H** |

### Package `me.ichun.mods.ichunutil.client.gui.bns.constraint` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `Constrainable` | Modernized BNS GUI framework component (Constrainable) for 1.21.5+. | HAT-06, TAB-01, Modern Library | None (Pure Java) | **L** |
| `Constraint` | Modernized BNS GUI framework component (Constraint) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **L** |

### Package `me.ichun.mods.ichunutil.client.gui.bns.contextmenu` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ContextMenuContext` | Modernized BNS GUI framework component (ContextMenuContext) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **L** |
| `IContextMenu` | Modernized BNS GUI framework component (IContextMenu) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI, iChunUtil Core | **L** |

### Package `me.ichun.mods.ichunutil.client.gui.bns.window` (5 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `Window` | Modernized BNS GUI framework component (Window) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI, iChunUtil Core, iChunUtil Render | **M** |
| `WindowContextMenu` | Modernized BNS GUI framework component (WindowContextMenu) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **M** |
| `WindowDock` | Modernized BNS GUI framework component (WindowDock) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI, iChunUtil Core | **M** |
| `WindowGeneric` | Modernized BNS GUI framework component (WindowGeneric) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **M** |
| `WindowGreyout` | Modernized BNS GUI framework component (WindowGreyout) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI, iChunUtil Render | **M** |

### Package `me.ichun.mods.ichunutil.client.gui.bns.window.view` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `View` | Modernized BNS GUI framework component (View) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **L** |

### Package `me.ichun.mods.ichunutil.client.gui.bns.window.view.element` (24 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `Element` | Modernized BNS GUI framework component (Element) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI, iChunUtil Render | **M** |
| `ElementButton` | Modernized BNS GUI framework component (ElementButton) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **M** |
| `ElementButtonAbstract` | Modernized BNS GUI framework component (ElementButtonAbstract) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **M** |
| `ElementButtonRotatable` | Modernized BNS GUI framework component (ElementButtonRotatable) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **M** |
| `ElementButtonTextured` | Modernized BNS GUI framework component (ElementButtonTextured) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI, iChunUtil Render | **M** |
| `ElementCheckbox` | Modernized BNS GUI framework component (ElementCheckbox) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **M** |
| `ElementClickable` | Modernized BNS GUI framework component (ElementClickable) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **M** |
| `ElementDropdownContextMenu` | Modernized BNS GUI framework component (ElementDropdownContextMenu) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI, iChunUtil Core, iChunUtil Render | **M** |
| `ElementFertile` | Modernized BNS GUI framework component (ElementFertile) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **M** |
| `ElementList` | Modernized BNS GUI framework component (ElementList) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI, iChunUtil Core, iChunUtil Render | **M** |
| `ElementNumberInput` | Modernized BNS GUI framework component (ElementNumberInput) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI, iChunUtil Render | **H** |
| `ElementPadding` | Modernized BNS GUI framework component (ElementPadding) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **M** |
| `ElementProgressBar` | Modernized BNS GUI framework component (ElementProgressBar) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **M** |
| `ElementScrollBar` | Modernized BNS GUI framework component (ElementScrollBar) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI, iChunUtil Render | **M** |
| `ElementScrollView` | Modernized BNS GUI framework component (ElementScrollView) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **M** |
| `ElementSharedSpace` | Modernized BNS GUI framework component (ElementSharedSpace) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **M** |
| `ElementTextField` | Modernized BNS GUI framework component (ElementTextField) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI, iChunUtil Core | **H** |
| `ElementTextWrapper` | Modernized BNS GUI framework component (ElementTextWrapper) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **M** |
| `ElementTexture` | Modernized BNS GUI framework component (ElementTexture) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI, iChunUtil Render | **M** |
| `ElementToggle` | Modernized BNS GUI framework component (ElementToggle) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **M** |
| `ElementToggleAbstract` | Modernized BNS GUI framework component (ElementToggleAbstract) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **M** |
| `ElementToggleRotatable` | Modernized BNS GUI framework component (ElementToggleRotatable) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **M** |
| `ElementToggleTextable` | Modernized BNS GUI framework component (ElementToggleTextable) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **M** |
| `ElementToggleTextured` | Modernized BNS GUI framework component (ElementToggleTextured) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI, iChunUtil Render | **M** |

### Package `me.ichun.mods.ichunutil.client.gui.bns.window.view.impl` (4 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ViewConfirmation` | Modernized BNS GUI framework component (ViewConfirmation) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **L** |
| `ViewEditList` | Modernized BNS GUI framework component (ViewEditList) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **L** |
| `ViewPopup` | Modernized BNS GUI framework component (ViewPopup) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **L** |
| `ViewYesNoCancel` | Modernized BNS GUI framework component (ViewYesNoCancel) for 1.21.5+. | HAT-06, TAB-01, Modern Library | iChunUtil BNS GUI | **L** |

### Package `me.ichun.mods.ichunutil.client.gui.config` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `WorkspaceConfigs` | Modern TOML config handler (WorkspaceConfigs) replacing 1.16 Forge cfg format. | Configuration | iChunUtil BNS GUI, iChunUtil Config | **M** |

### Package `me.ichun.mods.ichunutil.client.gui.config.view` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ViewConfigs` | Modern TOML config handler (ViewConfigs) replacing 1.16 Forge cfg format. | Configuration | iChunUtil BNS GUI, iChunUtil Config | **M** |
| `ViewValues` | Modern TOML config handler (ViewValues) replacing 1.16 Forge cfg format. | Configuration | iChunUtil BNS GUI, iChunUtil Config, iChunUtil Core | **M** |

### Package `me.ichun.mods.ichunutil.client.gui.mouse` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `MouseHelper` | iChunUtil 1.21.5 common utility class (MouseHelper). | Modern Library | Minecraft Vanilla Only | **M** |

### Package `me.ichun.mods.ichunutil.client.key` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `KeyBind` | iChunUtil 1.21.5 common utility class (KeyBind). | Modern Library | iChunUtil Core | **M** |
| `KeyListener` | iChunUtil 1.21.5 common utility class (KeyListener). | Modern Library | Minecraft Vanilla Only | **M** |

### Package `me.ichun.mods.ichunutil.client.render` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `NativeImageTexture` | Modern render helper and NativeImage dynamic texture utility (NativeImageTexture). | HAT-07, Modern Rendering | Minecraft Vanilla Only | **H** |
| `RenderHelper` | Modern render helper and NativeImage dynamic texture utility (RenderHelper). | HAT-07, Modern Rendering | Minecraft Vanilla Only | **H** |

### Package `me.ichun.mods.ichunutil.common` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `iChunUtil` | iChunUtil 1.21.5 common utility class (iChunUtil). | Modern Library | iChunUtil Core | **M** |

### Package `me.ichun.mods.ichunutil.common.config` (3 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ConfigBase` | Modern TOML config handler (ConfigBase) replacing 1.16 Forge cfg format. | Configuration | iChunUtil BNS GUI, iChunUtil Config, iChunUtil Core | **M** |
| `ConfigHandler` | Modern TOML config handler (ConfigHandler) replacing 1.16 Forge cfg format. | Configuration | iChunUtil Core | **M** |
| `ConfigToToml` | Modern TOML config handler (ConfigToToml) replacing 1.16 Forge cfg format. | Configuration | iChunUtil Core | **M** |

### Package `me.ichun.mods.ichunutil.common.config.annotations` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `CategoryDivider` | Modern TOML config handler (CategoryDivider) replacing 1.16 Forge cfg format. | Configuration | None (Pure Java) | **M** |
| `Prop` | Modern TOML config handler (Prop) replacing 1.16 Forge cfg format. | Configuration | iChunUtil Core | **M** |

### Package `me.ichun.mods.ichunutil.common.core` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EventHandlerServer` | iChunUtil 1.21.5 common utility class (EventHandlerServer). | Modern Library | iChunUtil Core | **M** |

### Package `me.ichun.mods.ichunutil.common.entity` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EntityHelper` | Entity helper and persistent data attachment handler (EntityHelper). | HAT-05, Modern Persistence | iChunUtil Core | **M** |
| `EntityPersistentDataHandler` | Entity helper and persistent data attachment handler (EntityPersistentDataHandler). | HAT-05, Modern Persistence | Minecraft Vanilla Only | **H** |

### Package `me.ichun.mods.ichunutil.common.network` (3 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `AbstractPacket` | Modern custom-payload networking system (AbstractPacket) for packet channels. | HAT-11, Modern Networking | Minecraft Vanilla Only | **H** |
| `PacketChannel` | Modern custom-payload networking system (PacketChannel) for packet channels. | HAT-11, Modern Networking | iChunUtil Core | **H** |
| `PacketDataFragment` | Modern custom-payload networking system (PacketDataFragment) for packet channels. | HAT-11, Modern Networking | Minecraft Vanilla Only | **H** |

### Package `me.ichun.mods.ichunutil.common.resource` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ResourceReloadListener` | iChunUtil 1.21.5 common utility class (ResourceReloadListener). | Modern Library | iChunUtil Core | **M** |

### Package `me.ichun.mods.ichunutil.common.util` (4 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EventCalendar` | iChunUtil 1.21.5 common utility class (EventCalendar). | Modern Library | None (Pure Java) | **M** |
| `IOUtil` | iChunUtil 1.21.5 common utility class (IOUtil). | Modern Library | iChunUtil Core | **M** |
| `StringUtil` | iChunUtil 1.21.5 common utility class (StringUtil). | Modern Library | iChunUtil BNS GUI | **M** |
| `WatchServiceThread` | iChunUtil 1.21.5 common utility class (WatchServiceThread). | Modern Library | iChunUtil Core | **M** |

### Package `me.ichun.mods.ichunutil.loader` (3 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `Env` | iChunUtil 1.21.5 common utility class (Env). | Modern Library | None (Pure Java) | **M** |
| `LoaderDelegate` | iChunUtil 1.21.5 common utility class (LoaderDelegate). | Modern Library | iChunUtil Config, iChunUtil Core | **M** |
| `Side` | iChunUtil 1.21.5 common utility class (Side). | Modern Library | None (Pure Java) | **M** |

### Package `me.ichun.mods.ichunutil.loader.event.client` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `LivingRenderPreEvent` | iChunUtil 1.21.5 common utility class (LivingRenderPreEvent). | Modern Library | iChunUtil Core | **M** |

### Package `me.ichun.mods.ichunutil.loader.event.listener` (6 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EventListener` | iChunUtil 1.21.5 common utility class (EventListener). | Modern Library | None (Pure Java) | **M** |
| `EventListenerBi` | iChunUtil 1.21.5 common utility class (EventListenerBi). | Modern Library | None (Pure Java) | **M** |
| `EventListenerBoolean` | iChunUtil 1.21.5 common utility class (EventListenerBoolean). | Modern Library | None (Pure Java) | **M** |
| `EventListenerBooleanBi` | iChunUtil 1.21.5 common utility class (EventListenerBooleanBi). | Modern Library | None (Pure Java) | **M** |
| `EventListenerBooleanTri` | iChunUtil 1.21.5 common utility class (EventListenerBooleanTri). | Modern Library | None (Pure Java) | **M** |
| `EventListenerTri` | iChunUtil 1.21.5 common utility class (EventListenerTri). | Modern Library | None (Pure Java) | **M** |

### Package `me.ichun.mods.ichunutil.loader.fabric` (6 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EntityPersistentDataHandlerFabric` | Fabric-specific loader implementation (EntityPersistentDataHandlerFabric) bridging events, config, and networking. | Core Fabric Platform | Fabric Events, iChunUtil Core | **H** |
| `EventHandlerServerFabric` | Fabric-specific loader implementation (EventHandlerServerFabric) bridging events, config, and networking. | Core Fabric Platform | Fabric API, Fabric Events, Fabric Networking, iChunUtil Core | **M** |
| `LoaderDelegateFabric` | Fabric-specific loader implementation (LoaderDelegateFabric) bridging events, config, and networking. | Core Fabric Platform | Fabric API, iChunUtil Config, iChunUtil Core | **M** |
| `LoaderFabric` | Fabric-specific loader implementation (LoaderFabric) bridging events, config, and networking. | Core Fabric Platform | Fabric API, iChunUtil Core | **M** |
| `PacketChannelFabric` | Fabric-specific loader implementation (PacketChannelFabric) bridging events, config, and networking. | Core Fabric Platform | Fabric API, Fabric Networking, iChunUtil Core, iChunUtil Network | **M** |
| `ServerListenerFabric` | Fabric-specific loader implementation (ServerListenerFabric) bridging events, config, and networking. | Core Fabric Platform | Fabric Events | **M** |

### Package `me.ichun.mods.ichunutil.loader.fabric.client` (3 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EventHandlerClientFabric` | Fabric-specific loader implementation (EventHandlerClientFabric) bridging events, config, and networking. | Core Fabric Platform | Fabric API, Fabric Events, Fabric KeyBinding, Fabric Networking, iChunUtil Core | **M** |
| `LoaderFabricClient` | Fabric-specific loader implementation (LoaderFabricClient) bridging events, config, and networking. | Core Fabric Platform | Fabric API, iChunUtil Core | **M** |
| `ModMenuIntegration` | Fabric-specific loader implementation (ModMenuIntegration) bridging events, config, and networking. | Core Fabric Platform | iChunUtil Config, iChunUtil Core | **M** |

### Package `me.ichun.mods.ichunutil.loader.fabric.config` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ConfigHandlerFabric` | Fabric-specific loader implementation (ConfigHandlerFabric) bridging events, config, and networking. | Core Fabric Platform | iChunUtil Config | **M** |

### Package `me.ichun.mods.ichunutil.loader.fabric.config.loader` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `FabricConfigLoader` | Fabric-specific loader implementation (FabricConfigLoader) bridging events, config, and networking. | Core Fabric Platform | Fabric API, Fabric Events, Fabric Networking, iChunUtil Config, iChunUtil Core | **M** |
| `PacketConfig` | Fabric-specific loader implementation (PacketConfig) bridging events, config, and networking. | Core Fabric Platform | iChunUtil Network | **M** |

### Package `me.ichun.mods.ichunutil.loader.fabric.event` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `FabricEvents` | Fabric-specific loader implementation (FabricEvents) bridging events, config, and networking. | Core Fabric Platform | Fabric Events | **M** |

### Package `me.ichun.mods.ichunutil.loader.fabric.event.client` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `FabricClientEvents` | Fabric-specific loader implementation (FabricClientEvents) bridging events, config, and networking. | Core Fabric Platform | Fabric API, Fabric Events | **M** |

### Package `me.ichun.mods.ichunutil.loader.forge` (5 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EntityPersistentDataHandlerForge` | Forge/NeoForge loader bridge (EntityPersistentDataHandlerForge) for multi-loader 1.21.5 architecture. | Multi-loader Architecture | iChunUtil Core | **L** |
| `EventHandlerServerForge` | Forge/NeoForge loader bridge (EventHandlerServerForge) for multi-loader 1.21.5 architecture. | Multi-loader Architecture | Forge API, Forge Events, iChunUtil Core | **L** |
| `LoaderDelegateForge` | Forge/NeoForge loader bridge (LoaderDelegateForge) for multi-loader 1.21.5 architecture. | Multi-loader Architecture | @OnlyIn, FML Lifecycle, Forge API, Forge Events, iChunUtil Config, iChunUtil Core | **L** |
| `LoaderForge` | Forge/NeoForge loader bridge (LoaderForge) for multi-loader 1.21.5 architecture. | Multi-loader Architecture | @OnlyIn, FML Lifecycle, Forge API, iChunUtil Config, iChunUtil Core | **L** |
| `PacketChannelForge` | Forge/NeoForge loader bridge (PacketChannelForge) for multi-loader 1.21.5 architecture. | Multi-loader Architecture | @OnlyIn, FML Lifecycle, Forge Network, iChunUtil Network | **L** |

### Package `me.ichun.mods.ichunutil.loader.forge.client` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EventHandlerClientForge` | Forge/NeoForge loader bridge (EventHandlerClientForge) for multi-loader 1.21.5 architecture. | Multi-loader Architecture | @OnlyIn, Forge API, Forge Events, iChunUtil Core | **L** |

### Package `me.ichun.mods.ichunutil.loader.forge.config` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ConfigHandlerForge` | Forge/NeoForge loader bridge (ConfigHandlerForge) for multi-loader 1.21.5 architecture. | Multi-loader Architecture | FML Lifecycle, Forge API, Forge Events, iChunUtil Config, iChunUtil Core | **L** |

### Package `me.ichun.mods.ichunutil.loader.forge.event.client` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ClientSystemChatEvent` | Forge/NeoForge loader bridge (ClientSystemChatEvent) for multi-loader 1.21.5 architecture. | Multi-loader Architecture | Forge Events | **L** |
| `OverlayChangeEvent` | Forge/NeoForge loader bridge (OverlayChangeEvent) for multi-loader 1.21.5 architecture. | Multi-loader Architecture | Forge Events | **L** |

### Package `me.ichun.mods.ichunutil.loader.neoforge` (5 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EntityPersistentDataHandlerNeoForge` | Forge/NeoForge loader bridge (EntityPersistentDataHandlerNeoForge) for multi-loader 1.21.5 architecture. | Multi-loader Architecture | iChunUtil Core | **L** |
| `EventHandlerServerNeoForge` | Forge/NeoForge loader bridge (EventHandlerServerNeoForge) for multi-loader 1.21.5 architecture. | Multi-loader Architecture | iChunUtil Core | **L** |
| `LoaderDelegateNeoForge` | Forge/NeoForge loader bridge (LoaderDelegateNeoForge) for multi-loader 1.21.5 architecture. | Multi-loader Architecture | FML Lifecycle, iChunUtil Config, iChunUtil Core | **L** |
| `LoaderNeoForge` | Forge/NeoForge loader bridge (LoaderNeoForge) for multi-loader 1.21.5 architecture. | Multi-loader Architecture | FML Lifecycle, iChunUtil Config, iChunUtil Core | **L** |
| `PacketChannelNeoForge` | Forge/NeoForge loader bridge (PacketChannelNeoForge) for multi-loader 1.21.5 architecture. | Multi-loader Architecture | iChunUtil Network | **L** |

### Package `me.ichun.mods.ichunutil.loader.neoforge.client` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EventHandlerClientNeoForge` | Forge/NeoForge loader bridge (EventHandlerClientNeoForge) for multi-loader 1.21.5 architecture. | Multi-loader Architecture | iChunUtil Core | **L** |

### Package `me.ichun.mods.ichunutil.loader.neoforge.config` (1 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ConfigHandlerNeoForge` | Forge/NeoForge loader bridge (ConfigHandlerNeoForge) for multi-loader 1.21.5 architecture. | Multi-loader Architecture | FML Lifecycle, Forge Events, iChunUtil Config, iChunUtil Core | **L** |

### Package `me.ichun.mods.ichunutil.loader.neoforge.event.client` (2 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ClientSystemChatEvent` | Forge/NeoForge loader bridge (ClientSystemChatEvent) for multi-loader 1.21.5 architecture. | Multi-loader Architecture | Minecraft Vanilla Only | **L** |
| `OverlayChangeEvent` | Forge/NeoForge loader bridge (OverlayChangeEvent) for multi-loader 1.21.5 architecture. | Multi-loader Architecture | Minecraft Vanilla Only | **L** |

### Package `me.ichun.mods.ichunutil.mixin` (5 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `EntityMixin` | Bytecode mixin hook (EntityMixin) injecting into Minecraft engine lifecycle. | Engine Mixin | iChunUtil Core | **H** |
| `EntitySelectorAccessorMixin` | Bytecode mixin hook (EntitySelectorAccessorMixin) injecting into Minecraft engine lifecycle. | Engine Mixin | Minecraft Vanilla Only | **H** |
| `LevelStorageAccessAccessorMixin` | Bytecode mixin hook (LevelStorageAccessAccessorMixin) injecting into Minecraft engine lifecycle. | Engine Mixin | Minecraft Vanilla Only | **H** |
| `MinecraftServerAccessorMixin` | Bytecode mixin hook (MinecraftServerAccessorMixin) injecting into Minecraft engine lifecycle. | Engine Mixin | Minecraft Vanilla Only | **H** |
| `PlayerMixin` | Bytecode mixin hook (PlayerMixin) injecting into Minecraft engine lifecycle. | Engine Mixin | iChunUtil Core | **H** |

### Package `me.ichun.mods.ichunutil.mixin.client` (6 classes)

| Class Name | One-Line Purpose | Feature IDs | Dependencies | Risk |
|---|---|:---:|---|:---:|
| `ChatListenerMixin` | Bytecode mixin hook (ChatListenerMixin) injecting into Minecraft engine lifecycle. | Engine Mixin | iChunUtil Core | **H** |
| `ClientLevelMixin` | Bytecode mixin hook (ClientLevelMixin) injecting into Minecraft engine lifecycle. | Engine Mixin | iChunUtil Core | **H** |
| `EntityRenderDispatcherMixin` | Bytecode mixin hook (EntityRenderDispatcherMixin) injecting into Minecraft engine lifecycle. | Engine Mixin | iChunUtil Core | **H** |
| `LivingEntityRendererAccessorMixin` | Bytecode mixin hook (LivingEntityRendererAccessorMixin) injecting into Minecraft engine lifecycle. | Engine Mixin | Minecraft Vanilla Only | **H** |
| `MinecraftMixin` | Bytecode mixin hook (MinecraftMixin) injecting into Minecraft engine lifecycle. | Engine Mixin | iChunUtil Core | **H** |
| `MouseHandlerMixin` | Bytecode mixin hook (MouseHandlerMixin) injecting into Minecraft engine lifecycle. | Engine Mixin | iChunUtil Core | **H** |

---

## iChunUtil 1.16 Pieces Hats & Tabula Actually Use

This section audits every class from `ichunutil-1.16` that is imported by `hats-1.16` or `tabula-1.16`, evaluates whether the `ichunutil-1.21.5` branch already possesses an equivalent class, and provides the designated porting target for Phase 1–3.

| 1.16 Class | Consumed By | Functionality in 1.16 | Equivalent in 1.21.5 Branch | Modern Migration Target & Strategy |
|---|:---:|---|---|---|
| `CategoryDivider` | Hats, Tabula | Annotation for config category headers | `ichunutil-1.21.5/common/.../CategoryDivider.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `Prop` | Hats, Tabula | Annotation for config properties | `ichunutil-1.21.5/common/.../Prop.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `ConfigBase` | Hats, Tabula | Base class for typed mod configurations | `ichunutil-1.21.5/common/.../ConfigBase.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `Constraint` | Hats, Tabula | GUI window layout constraint solver | `ichunutil-1.21.5/common/.../Constraint.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `IConstrainable / Constrainable` | Tabula | Interface for constrainable GUI elements | `ichunutil-1.21.5/common/.../Constrainable.java` | Adopt 1.21.5 `Constrainable` in `ichunutil` |
| `Fragment` | Hats, Tabula | Sub-window layout fragment in BNS GUI | `ichunutil-1.21.5/common/.../Fragment.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `Theme` | Hats, Tabula | Visual color/styling theme for BNS windows | `ichunutil-1.21.5/common/.../Theme.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `Workspace` | Hats, Tabula | Top-level Screen hosting BNS window manager | `ichunutil-1.21.5/common/.../Workspace.java` | Direct port from 1.21.5 branch; apply SDL3 text focus rules |
| `Window` | Hats, Tabula | Floating moveable window container in BNS | `ichunutil-1.21.5/common/.../Window.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `WindowGreyout` | Hats | Modal background darkening window | `ichunutil-1.21.5/common/.../WindowGreyout.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `WindowPopup / ViewPopup` | Hats, Tabula | Modal popup dialog container | `ichunutil-1.21.5/common/.../ViewPopup.java` | Refactored to `ViewPopup` in 1.21.5 BNS hierarchy |
| `WindowConfirmation / ViewConfirmation` | Tabula | Confirmation Yes/No modal dialog | `ichunutil-1.21.5/common/.../ViewConfirmation.java` | Refactored to `ViewConfirmation` in 1.21.5 |
| `WindowEditList / ViewEditList` | Tabula | Dialog for editing list of items | `ichunutil-1.21.5/common/.../ViewEditList.java` | Refactored to `ViewEditList` in 1.21.5 |
| `View` | Hats, Tabula | View container inside a Window | `ichunutil-1.21.5/common/.../View.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `Element` | Hats, Tabula | Base UI widget in BNS framework | `ichunutil-1.21.5/common/.../Element.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `ElementButton` | Hats, Tabula | Standard clickable text button widget | `ichunutil-1.21.5/common/.../ElementButton.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `ElementButtonTextured` | Hats, Tabula | Clickable icon button with texture resource | `ichunutil-1.21.5/common/.../ElementButtonTextured.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `ElementClickable` | Hats, Tabula | Abstract clickable element with hover/press | `ichunutil-1.21.5/common/.../ElementClickable.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `ElementFertile` | Hats, Tabula | Container element capable of hosting child elements | `ichunutil-1.21.5/common/.../ElementFertile.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `ElementList` | Hats, Tabula | Vertical list container widget | `ichunutil-1.21.5/common/.../ElementList.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `ElementNumberInput` | Hats, Tabula | Numerical text field with increment/decrement | `ichunutil-1.21.5/common/.../ElementNumberInput.java` | Direct port; enforce SDL3 text focus notification |
| `ElementScrollBar` | Hats, Tabula | Vertical scrollbar widget | `ichunutil-1.21.5/common/.../ElementScrollBar.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `ElementTextField` | Hats, Tabula | Text input field widget | `ichunutil-1.21.5/common/.../ElementTextField.java` | Direct port; **CRITICAL**: hook `onTextInputFocusChange` |
| `ElementTextWrapper` | Hats, Tabula | Multi-line text label widget | `ichunutil-1.21.5/common/.../ElementTextWrapper.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `ElementTexture` | Hats, Tabula | Static texture display widget | `ichunutil-1.21.5/common/.../ElementTexture.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `ElementToggle` | Hats, Tabula | Toggle button widget (checkbox/switch) | `ichunutil-1.21.5/common/.../ElementToggle.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `ElementToggleTextured` | Hats, Tabula | Textured toggle button (e.g. eye visibility icon) | `ichunutil-1.21.5/common/.../ElementToggleTextured.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `EntityHelper` | Hats, Tabula | Entity UUID and distance utilities | `ichunutil-1.21.5/common/.../EntityHelper.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `EventCalendar` | Hats | Real-world date checks (Halloween, Christmas) | `ichunutil-1.21.5/common/.../EventCalendar.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `IOUtil` | Hats, Tabula | Safe file streams and byte copy helpers | `ichunutil-1.21.5/common/.../IOUtil.java` | Direct port from 1.21.5 branch (`ichunutil`) |
| `KeyBind` | Hats, Tabula | Client keybinding registration wrapper | `ichunutil-1.21.5/common/.../KeyBind.java` | Direct port; integrate with Fabric `KeyBindingHelper` |
| `NativeImageTexture` | Hats, Tabula | Dynamic GPU texture uploaded from NativeImage | `ichunutil-1.21.5/common/.../NativeImageTexture.java` | Direct port; implement explicit GPU texture deletion |
| `PacketChannel` | Hats, Tabula | Abstract packet channel wrapper | `ichunutil-1.21.5/common/.../PacketChannel.java` | Modernize on Fabric custom payload networking |
| `PacketDataFragment` | Hats, Tabula | Packet fragmentation for large payloads | `ichunutil-1.21.5/common/.../PacketDataFragment.java` | Modernize on chunked `CustomPacketPayload` |
| `RenderHelper` | Tabula | Matrix stack and quad rendering helpers | `ichunutil-1.21.5/common/.../RenderHelper.java` | Port from 1.21.5; adapt to 26.3 RenderState / MultiBufferSource |
| `iChunUtil` | Hats, Tabula | Main library initialization and logger | `ichunutil-1.21.5/common/.../iChunUtil.java` | Direct port from 1.21.5 branch |
| `Project` | Hats, Tabula | Tabula v5 model data structure | **Missing in 1.21.5** | **Move to `tabula-format`** (Pure Java, zero MC deps) |
| `Identifiable` | Tabula | Abstract base for project objects with IDs | **Missing in 1.21.5** | **Move to `tabula-format`** (Pure Java) |
| `ImporterTabula` | Hats, Tabula | Reader for `.tbl` files into Project | **Missing in 1.21.5** | **Move to `tabula-format`** (Defensive reader with limits) |
| `ImportList` | Hats, Tabula | Registry of model importers | **Missing in 1.21.5** | **Move to `tabula-format`** |
| `Exporter` | Tabula | Interface for model exporters | **Missing in 1.21.5** | **Move to `tabula-format`** or `tabula` |
| `TabulaPlugin` | Hats, Tabula | Plugin interface for Tabula toolbar hooks | **Missing in 1.21.5** | **Move to `tabula`** editor module |
| `ModelTabula` | Hats, Tabula | Model renderer rendering Tabula Project | **Missing in 1.21.5** | **Rebuild in `ichunutil`/`hats`** using 26.3 `ModelPart` / RenderState |
| `HeadHandler` | Hats, Tabula | Registry of entity head positioning offsets | **Missing in 1.21.5** | **Port to `ichunutil` 26.3** (`common`) |
| `HeadInfo` | Hats, Tabula | Head offset, rotation, and scale definitions | **Missing in 1.21.5** | **Port to `ichunutil` 26.3** (`common`) |
| `HeadInfoDelegate` | Tabula | Dynamic head info provider delegate | **Missing in 1.21.5** | **Port to `ichunutil` 26.3** |
| `PlacementCorrector` | Tabula | Hand item matrix adjustment interface | **Missing in 1.21.5** | **Port to `ichunutil` 26.3** |
| `HandInfo` | Tabula | Hand placement offset model | **Missing in 1.21.5** | **Port to `ichunutil` 26.3** |
| `DualHandedItem` | Hats | Interface for items held in two hands | **Missing in 1.21.5** | Defer to Phase 4 (Hat Launcher item) |
| `ItemModelRenderer` | Hats | Custom item renderer for 3D gun models | **Missing in 1.21.5** | Defer to Phase 4; replace with modern 26.3 item model |
| `ItemEffectHandler` | Hats | Handles holding/aiming weapon animations | **Missing in 1.21.5** | Defer to Phase 4 |
| `AdvancementGen` | Hats | Advancement data generation helper | **Missing in 1.21.5** | Replace with Fabric Data Generation (`FabricDataOutput`) |
| `CodeDefinedTrigger` | Hats | Custom advancement criterion trigger | **Missing in 1.21.5** | Replace with vanilla 26.3 `SimpleCriterionTrigger` |
| `ValueAtOrAboveTrigger` | Hats | Numerical advancement criterion trigger | **Missing in 1.21.5** | Replace with vanilla 26.3 `Criterion` with JSON predicates |
| `ClientEntityTracker` | Hats | Entity tracking manager on client | **Missing in 1.21.5** | **Obsolete**: replaced by 26.3 RenderState extraction |
| `EntityTracker` | Hats | Server tracking wrapper for entity state | **Missing in 1.21.5** | **Obsolete**: replaced by Fabric Data Attachments |
| `RenderTracker` | Hats | Monitors entity rendering ticks | **Missing in 1.21.5** | **Obsolete**: 26.3 extracts state per render frame |
