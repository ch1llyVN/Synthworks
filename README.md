# Synthworks v1.0.9

Kotlin/Paper plugin for Extraction Fantasy on Purpur 1.21.11. Synthworks provides configurable custom items, recipe-book and blueprint GUIs, custom crafting, and an in-game administrator editor.

For the complete plugin wiki, split into player and administrator/developer guides, see [Tiếng Việt](./SYNTHWORKS-DOCUMENTATION.md) and [English](./SYNTHWORKS-WIKI-EN.md).

## Requirements and build

- Java 21
- Gradle 8.10+
- Purpur/Paper 1.21.11

```bash
gradle build
```

The plugin JAR is created at `build/libs/Synthworks-1.0.9.jar`. Copy it to the server's `plugins/` directory and restart. Kotlin Standard Library is bundled into the JAR.

## Custom item resource pack

Place PNG item textures in `plugins/Synthworks/resource/textures/`, model JSON files in `plugins/Synthworks/resource/models/`, and PNG files referenced by model JSON in `plugins/Synthworks/resource/textures/models/`. In a model JSON, refer to a PNG in that folder as `models/<filename>` (for example, `"layer0": "models/steel_blade"`). Select a texture or model from slot 5 in the item editor. The plugin generates `resource-pack.zip`, serves it over the configured HTTP port, and sends it to players on join. Set `resource-pack.server-ip` to an address reachable by players and allow the configured TCP port through your firewall. `/sw resource list` lists available assets; `/sw resource reload` regenerates and sends the pack.

For armor and elytra templates, use the equipment texture button in slot 4, before the item model button. Enter a unique PNG filename and matching type, for example `crusaderwing.png elytra`. Put that equipment-layer PNG under `plugins/Synthworks/resource/equipments/`. Armor layer images should use the normal Minecraft equipment texture layout and resolution. See the wiki for all plugin features and configuration.

When upgrading from Synthesis, Synthworks copies files that are missing from `plugins/Synthworks/` from the old `plugins/Synthesis/` folder without overwriting existing files. The old folder is left untouched.

## Commands

- Root command and alias: `/synthworks`, `/sw`
- `/synthworks open <player>` — open the player menu for an online player (admin)
- `/synthworks editor` — open the administrator editor (`/synthworks edit` also works)
- `/sw looter` — create and configure loot chest profiles (admin)
- `/synthworks give item <player> <id> [amount]` — give a configured item
- `/synthworks give crafter <player>` — give a placeable Synthworks Crafter
- `/synthworks give blueprint <player> <recipe_id>` — give a recipe blueprint
- `/sw blueprint add|revoke <player> [recipe_id]` — grant or revoke blueprint access; omit recipe ID to apply to all recipes
- `/synthworks reload` — reload config, items, and recipes
- `/synthworks info` — show plugin status (`/synthworks debug` is retained)

The root command is also registered as `/sw`. Admin permission: `synthworks.admin` (default OP). Player menu permission: `synthworks.use` (default true). The legacy `synthesis.admin` and `synthesis.use` permissions remain recognized during migration.

## Player crafting

Right-click a placed Synthworks Crafter to open the player menu. Ordinary vanilla Crafter blocks are not intercepted and retain their normal redstone crafting behavior. The Recipe Book is grouped by recipe category. Recipes marked as requiring a blueprint remain locked until the player right-clicks the matching blueprint. Unlocked recipes also appear in Blueprint Storage.

Select a recipe and either place each required ingredient in its matching input slot and press **C** for manual crafting, or press the cyan **Q** panel to quick craft once from your inventory. Quick Craft is available immediately for recipes without a blueprint. For blueprint recipes, unlock the blueprint and successfully craft manually once; Quick Craft is enabled for later crafts. Missing ingredients are not consumed.

Blueprint unlocks are stored per player under `plugins/Synthworks/players/`.

Crafter particles rise from the block like the Trial Spawner effect. In `config.yml`, `settings.crafter.particle-location` sets the emission point relative to the block origin (for example `x: 1, y: 1, z: 1` is one block offset on each axis); `particle-delta` sets random spread around that point, `particle-count` sets particles per emission, and `particle-speed` sets their upward velocity. The default particle is `trial_spawner_detection_ominous`.

## Administrator editor

Run `/synthworks editor` as an operator. The editor can create, edit, and delete custom items and recipes, and give recipe outputs or blueprints.

- Custom item creation: place a template item in the center slot. The menu can set display name, lore, weight in kg per item, block placement, vanilla-crafting eligibility, glint, unbreakable state, durability, max stack size, and attributes. Item weight appears at the bottom of its tooltip. Player weight appears in the action bar only above 100 kg; movement speed and jump strength each decrease by 1% per kg over that limit. Text options are entered in chat. Attribute format: `ATTRIBUTE:amount:operation,...`, for example `ARMOR:4:ADD_NUMBER`.
- Recipe creation: place up to eight ingredient stacks in the ingredient slots and a Synthworks custom item in the output slot. Ingredient stack amounts are saved as required counts. Set the category and whether a blueprint is required, then save.
- Recipe categories create the folders shown in the player Recipe Book (for example `dtier`, `ctier`, `junk`, `salvage`, `refined`, `misc`).

Item definitions are stored as `plugins/Synthworks/custom_items/<folder>/<item_id>.yml`; recipes are stored as `plugins/Synthworks/recipes/<folder>/<recipe_id>.yml`. Existing single-file YAML data is split into this folder structure during reload.

## Item configuration

Example `custom_items/ctier/ctier_copper_wire.yml`:

```yaml
material: COPPER_INGOT
name: "&6Copper Wire"
lore:
  - "&7Industrial component"
custom-model-data: 43001
amount: 1
max-stack-size: 64
unbreakable: false
glint: false
block-placement: false
vanilla-crafting: false
durability: 0
attributes: {}
weight: 0.0
```

Run `/synthworks reload`, then `/synthworks give item <player> ctier_copper_wire`.

Synthworks writes new PersistentDataContainer keys under its `synthworks` namespace and still reads the old `synthesis` keys, so items and blueprints already distributed remain recognized. ExecutableItems integration is not included in this version.

## Messages

Synthworks ships in English only. English message templates are generated at `plugins/Synthworks/lang/en.yml`; edit them to customize wording. There is no language selector or alternate locale support.

## Notes

- Attribute enum identifiers depend on the Bukkit API version.
- `durability` is current damage, not maximum durability.
- Use unique item IDs and avoid renaming IDs after distribution unless planning a migration.
# Loot chests

Administrators can open `/sw looter` to create and configure looter profiles. Profiles select a block material (barrel by default), loot entries and their chances, maximum populated slots, per-slot chance reduction, and restock duration. Right-click a profile to receive its tagged block item, then place it to deploy that looter. Only deployed looter blocks are interactive. Search time is 0.1 seconds per kilogram, or one second for items without a weight value. Found items are highlighted green; empty slots can accept deposited items.

The default occupied slot limit for new profiles is `settings.looter.max-populated-slots` in `config.yml`; each profile's editor value controls its generated slot count. Profiles are saved separately in `plugins/Synthworks/looters/`, with filenames based on their in-game display names and stable IDs inside each file. Existing `looters.yml` data is migrated and archived as `looters.yml.migrated`. Active chest contents and placed locations remain in `looter_states.yml`. Search duration is configured with `settings.looter.search-milliseconds-per-0.1kg` (Bukkit scheduler resolution is 50 ms).

Inventory overload settings are under `settings.weight`: `overload-threshold-kg` sets the threshold (100 kg by default), and `speed-and-jump-reduction-percent-per-kg` sets the speed and jump reduction per excess kilogram (1% by default).
