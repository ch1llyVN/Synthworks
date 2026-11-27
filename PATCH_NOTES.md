# Patch notes

## Synthworks v1.0.9 (update add)

### Added

- Added a wearable equipment texture option before the item model picker for armor and elytra templates.
- Added chat selection in the format `<name.png> <elytra|helmet|chestplate|leggings|boots>`, with compatibility and texture-file validation.
- Generates vanilla equipment-layer assets and applies the equipment model only to the matching Synthworks custom item.
- Loads equipment-layer PNG files from `plugins/Synthworks/resource/equipments/`, including subfolders.
- Added Vietnamese and English player and administrator/developer wikis in `SYNTHWORKS-DOCUMENTATION.md` and `SYNTHWORKS-WIKI-EN.md`.
- Stores each looter profile in its own YAML file under `plugins/Synthworks/looters/`, named from its in-game display name; legacy `looters.yml` profiles migrate automatically.
- Added configurable inventory overload threshold and movement/jump reduction per excess kilogram.
- Added configurable looter search time in milliseconds per 0.1 kg of item weight.

## Synthworks v1.0.8 (update add)

### Added

- Added `plugins/Synthworks/resource/textures/` and `resource/models/` inputs, with model textures stored under `resource/textures/models/`.
- Added generated resource-pack ZIP hosting over HTTP and join-time delivery with REQUIRED, OPTIONAL, or NONE policies.
- Added texture/model selection at slot 5 in the custom item editor and applies the chosen item model only to Synthworks custom items.
- Added `resource-pack.server-ip`, `resource-pack.web-server-port`, and `resource-pack.enforcement` configuration.

### Fixed

- Placed generated textures in the item atlas and normalized custom model texture references, fixing missing-texture placeholders.
- Refreshes generated pack assets when opening the model picker and previews the selected resource in the editor template.
- Applies the selected item model to existing online custom-item stacks when the pack reloads or players join.

## Synthworks v1.0.7 (update add)

### Changed

- Changed nearby looter particles from a ring to a cube outline around the block.
- Restricted looter restock timer text displays to operators.
- Added a particle color control to the looter editor. Enter a `#RRGGBB` hex color in chat; the value is saved to `settings.looter.particle-color`.

## Synthworks v1.0.6 (update add)

### Changed

- Fixed selecting model blocks in the yellow preview slot by supporting held, cursor-carried, and dragged block items.
- Changed searchable loot slots to green and randomized generated item slot positions.
- Added a floating text display above deployed looters showing the restock countdown or Ready state.

## Synthworks v1.0.5 (update add)

### Changed

- Reworked `/sw looter` with named profiles, tooltip action hints, click-to-edit/give/shift-right-click-to-delete, and separate edit, model, and loot menus.
- Added chat input for profile names and loot entry chances. Loot entries are added by shift-clicking inventory items and removed by shift-clicking entries.
- Looter models can be previewed with a yellow pane and applied from a dedicated model menu.
- Looter items are tagged with their profile and register only when placed; breaking a deployed looter returns its tagged item.

## Synthworks v1.0.4 (update add)

### Changed

- Standardized all built-in plugin messages and menus on English.
- Removed language selection and alternate/custom locale loading. The English message file remains available for wording customization.

## Synthworks v1.0.2 (update add)

### Added

- Reduced jump velocity along with movement speed while overloaded.
- Added each custom item's weight as the final line in its tooltip.
- Added English and Vietnamese locale files with `settings.language` selection and support for administrator-provided locale files.

## Synthworks v1.0.1 (update add)

### Added

- Added `/sw blueprint add|revoke <player> [recipe_id]` to grant or revoke blueprint access for an online player. Omitting the recipe ID applies the change to every current recipe.
- Added per-item weight in the item editor and persistent custom item definitions. Inventory weight includes storage, armor, and offhand items.
- Weight is shown in the action bar only above 100 kg. Movement speed drops by 1% per kilogram over the limit.

## Synthworks 1.0.0

### Fixed

- Vanilla Crafter blocks are no longer intercepted by Synthworks; only placed Synthworks Crafters open the custom crafting menu.

## Synthworks 0.1.6

### Changed

- Crafter particles now rise vertically from their configured emission point, matching the upward effect of Trial Spawners.
- Added configurable particle position (`particle-location.x/y/z`), spread (`particle-delta.x/y/z`), and upward speed; particle count remains configurable.

## Synthworks 0.1.5

### Added

- Made the Crafter particle configurable with `settings.crafter.particle`; the default is `trial_spawner_detection_ominous`.
- Added Quick Craft using ingredients from the player's inventory.
- Persisted the first manual craft after a blueprint unlock; blueprint recipes can use Quick Craft after that first manual craft.
- Moved custom items and recipes into per-category folders with a separate YAML file for each entry, migrating entries from the former aggregate files.

### Changed

- Reworked the recipe editor to follow the player's crafting layout, with ingredient previews, matching input positions, and centered output.
- Blueprint names now use the output item's display name rather than its recipe/item ID.
- Craft GUI controls now follow `B` (Back), `Q` (Quick Craft), and `C` (Manual Craft).

## Synthworks 0.1.4

### Changed

- Renamed the plugin and output JAR to Synthworks; the root command is now `/synthworks` with `/sw` as its short alias.
- Renamed the Kotlin entry point and source package to Synthworks.
- Rebranded player/admin menus, messages, item labels, permissions, configuration, and documentation.
- Replaced the placeable Smithing Table workstation with a Crafter block and changed the default menu table material to `CRAFTER`.

### Compatibility

- Copies missing files from the old `plugins/Synthesis/` directory into `plugins/Synthworks/` without overwriting existing files or deleting the old directory.
- Reads old `synthesis` item/blueprint markers and existing Synthesizer location data.
- Recognizes the former permissions `synthesis.admin` and `synthesis.use`.

## Legacy Synthesis 0.1.3 (before the Synthworks rename)

### Added

- Added `/synth` and `/syn` root aliases.
- Organized commands under `open`, `give`, `editor`, `reload`, and `info` groups.
- Added admin command to give a recipe blueprint directly.
- Retained legacy command forms for compatibility.
- Previously proposed **Synthesis: Extraction Fantasy** as the display name; replaced by Synthworks in 0.1.4.

## Legacy Synthesis 0.1.1 (before the Synthworks rename)

### Added

- Added the placeable Synthesizer workstation, based on the Smithing Table model, with nearby enchantment particles and persisted block locations.
- Added `/synthesize givesynth <player>` for administrators.
- Added category-first navigation for player recipes and administrator item/recipe lists.
- Expanded recipe ingredient capacity from five to eight slots.
- Changed blueprints to use the Knowledge Book item.
- Added full Paper `ItemStack` byte serialization for custom item templates so item metadata, components, and persistent data are retained.
- Added item giving from the item management detail menu.
- Added gray glass-pane menu fillers, green confirmation controls, red cancel/back controls, and a yellow custom-item template slot.

### Fixed

- Included Kotlin Standard Library in the plugin JAR to prevent `NoClassDefFoundError` during plugin startup.
- Improved item template movement in the editor and recipe category selection/creation chat flow.
- Resolved recipe categories from the ID prefix when older recipes still have their category set to `misc`.

## Synthworks v1.0.3 (update add)

### Added

- Added the admin loot chest profile editor at `/sw looter`, with paged profiles, block material, loot entries and chances, occupied slot limits, decreasing slot chances, and restock intervals.
- Added searchable looter inventories. Searches take 0.1 seconds per kilogram (1 second for items without weight); yellow marks an active search and the found item is highlighted green.
- Added item deposits, persistent loot state, configurable restocking, and yellow proximity rings within five blocks.
- Added `settings.looter.max-populated-slots`, `settings.looter.slot-chance-decrease`, and `settings.looter.particle-interval-ticks` configuration.
- Added looter editor translations to the English and Vietnamese locales.
