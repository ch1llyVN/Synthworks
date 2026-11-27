# Synthworks Wiki (English)

This wiki documents the features currently implemented in Synthworks v1.0.9. It has separate guides for players and administrators/developers. The Vietnamese edition is [SYNTHWORKS-DOCUMENTATION.md](./SYNTHWORKS-DOCUMENTATION.md).

## Player guide

### Menus and recipes

- An administrator can open your Synthworks menu with `/sw open <player>`.
- **Recipe Book** lists recipes by category. Recipes that require a blueprint remain visible but cannot be used until unlocked.
- **Blueprint Storage** displays the recipes you have unlocked.
- Click a recipe to open its crafting screen. Place the required ingredients into the indicated slots and choose manual craft or Quick Craft.
- A blueprint-gated recipe must be crafted manually once after unlocking before Quick Craft is available. Crafting consumes the displayed ingredients and gives the configured result.
- The plugin validates custom recipe ingredients so they cannot be substituted with a similar item carrying a different Synthworks ID.

### Blueprints

Right-click a Synthworks blueprint item to unlock the recipe named on it. A blueprint is consumed only when it successfully unlocks a recipe; using one for a recipe already unlocked does not consume it. An administrator may also grant or revoke unlocks directly.

### Item weight

Configured item weight appears at the bottom of the tooltip. The plugin totals items in storage, armor, and offhand. The action bar reports weight only while the total exceeds 100 kg. The configured overload threshold defaults to 100 kg. Each kg above it reduces movement speed and jump strength by the configured rate, which defaults to 1% per kg. Weight-bearing items have their configured per-item kg value.

### Looters

Administrators place looter blocks in the world. Right-click a registered looter to search available slots. Empty slots are shown with black panes; searching slots turn yellow and a found item turns green. Wait for the search to finish, then take the item. Players may leave items in the looter inventory. Contents restock according to that profile's timer. Search duration depends on item weight; unweighted items use a one-second default.

## Administrator and developer guide

### Requirements and installation

- Minecraft server using Paper/Purpur 1.21.11 compatible API.
- Java 21 or newer and Gradle 8.10+ to build from source.
- Build with `gradle build`; output is `build/libs/Synthworks-1.0.9.jar`.
- Install the JAR in `plugins/`, start the server once, then configure `plugins/Synthworks/config.yml`.
- Admin commands require `synthworks.admin` (default: OP). Player functionality uses `synthworks.use` (default: true). Legacy `synthesis.admin` and `synthesis.use` permission nodes remain recognized.

### Commands

| Command | Permission | Purpose |
| --- | --- | --- |
| `/sw help` | Any sender | List command help |
| `/sw open <player>` | Admin | Open the player menu for an online player |
| `/sw editor` | Admin | Open the item/recipe editor |
| `/sw give item <player> <id> [amount]` | Admin | Give a configured custom item |
| `/sw give crafter <player>` | Admin | Give a Synthworks Crafter |
| `/sw give blueprint <player> <recipe_id>` | Admin | Give a recipe blueprint item |
| `/sw blueprint add <player> [recipe_id]` | Admin | Unlock one recipe or all current recipes for an online player |
| `/sw blueprint revoke <player> [recipe_id]` | Admin | Revoke one recipe or all current recipe unlocks |
| `/sw looter` | Admin, in-game | Open the looter profile editor |
| `/sw resource list` | Admin | List discovered textures and models |
| `/sw resource reload` | Admin | Rebuild and resend the generated resource pack |
| `/sw reload` | Admin | Reload Synthworks config and stored definitions |
| `/sw info` | Admin | Show plugin version and loaded counts |

`/synthworks` is the full command name; `/sw` is its alias. Blueprint management requires the target player to be online. Omitting `recipe_id` applies the action to every recipe currently loaded.

### Item editor

Open `/sw editor` and select **Create custom item** or **Manage items**. Put the vanilla template in the center slot. The editor supports:

- Block placement, vanilla crafting, glint, unbreakable state, durability, item attributes, weight, display name, lore, and max stack size.
- **Equipment texture** in slot 4 for templates that can be equipped: elytra, helmet, chestplate, leggings, or boots. Enter a PNG filename and type in chat, for example `crusaderwing.png elytra`. The selected type must match the template's equip slot. The PNG is read from `plugins/Synthworks/resource/equipments/` (subfolders are searched); duplicate basenames are rejected.
- **Item model/texture** in slot 5. Choose a PNG from `resource/textures/` or a JSON model from `resource/models/`.
- The equipment model is assigned to that Synthworks item definition. It does not replace the texture for every vanilla item of the same material.

The equipment PNG must use Minecraft's equipment-layer UV layout. Elytra uses the wings layer; leggings use the humanoid leggings layer; helmets, chestplates and boots use the humanoid layer. Equipment texture files are generated into the resource pack when an item definition is saved or the pack is reloaded.

Custom item YAML definitions live under `plugins/Synthworks/custom_items/<folder>/<id>.yml`. Fields include `material`, `name`, `lore`, `custom-model-data`, `amount`, `max-stack-size`, `unbreakable`, `glint`, `block-placement`, `vanilla-crafting`, `durability`, `attributes`, `weight`, `resource-model`, and `equipment-model`. Example:

```yaml
material: IRON_CHESTPLATE
name: "&bCustom Vest"
weight: 8.5
equipment-model: "chestplate:vest_layer.png"
```

The selected equipment PNG must exist below `resource/equipments`. The equipment model and texture are emitted under the plugin's `synthworks` namespace.

### Recipe editor and data

Create/edit recipes in the editor, choose a result item, category, ingredients and whether a blueprint is required. Recipe YAML files are stored in `plugins/Synthworks/recipes/`. Recipes reference Synthworks item IDs for custom results and validate custom ingredients by persistent item ID. After unlocking a blueprint-gated recipe, the player must complete one manual craft before Quick Craft is enabled.

### Crafter

Give a Crafter with `/sw give crafter <player>`. Place it and interact to use the Synthworks crafting interface. Crafter block material and particle presentation are controlled by `settings.crafter` in config. Particle effects are emitted around loaded Crafter locations while players are within the configured range. The placed block appearance remains the configured vanilla block; custom block models need a separate custom-block mechanism.

### Looter profile editor

Use `/sw looter` in game. The general menu creates and pages through profiles. On a profile, left-click edits, right-click gives its placeable item, and shift-right-click deletes it. Tooltips show these actions.

The edit menu configures the in-game display name, maximum occupied slots, chance decrease between later slots, displayed block material/model, restock minutes, and loot entries. Each profile is stored in its own YAML file under `plugins/Synthworks/looters/`, named from its display name; a stable ID inside the file preserves links to deployed blocks. On first load, the old `looters.yml` is migrated and archived as `looters.yml.migrated`. In the loot editor, shift-click items from the player inventory to add them, click an entry to edit its chance, and shift-click an entry to remove it. Search duration is configurable in milliseconds per 0.1 kg; an item without configured weight takes one second. Bukkit scheduling rounds up to its 50 ms tick interval. Slots are chosen randomly. First occupied slot chance is 100%; each later occupied slot loses the configured percentage points, clamped at zero. Placed locations and loot states are saved separately in `looter_states.yml` so looter contents survive restarts.

Nearby looters show a configurable yellow-by-default cube particle outline within five blocks. Only operators see the floating restock timer. Edit the particle color in the looter menu using a hex value such as `#FFAA00`.

### Resource pack and assets

Synthworks generates `plugins/Synthworks/resource-pack.zip` and hosts it on the configured HTTP port. Set `resource-pack.server-ip` to an address players can reach and allow the TCP port through the firewall. `resource-pack.enforcement` accepts `REQUIRED`, `OPTIONAL`, or `NONE`.

| Source directory | Contents |
| --- | --- |
| `resource/textures/` | Item PNG textures; subdirectories become texture paths |
| `resource/textures/models/` | PNG textures referenced by model JSON |
| `resource/models/` | Item model JSON files |
| `resource/equipments/` | Armor/elytra equipment-layer PNGs |

Item PNGs and JSON models are selectable in slot 5. Equipment-layer PNGs are selected in slot 4 on an eligible equipment template. `/sw resource reload` rebuilds the ZIP and requests the pack again for online players. `/sw resource list` reports the regular item textures and models.

### Configuration

`config.yml` supports these main paths:

| Path | Purpose |
| --- | --- |
| `settings.crafter.material` | Placed Crafter block material |
| `settings.crafter.custom-model-data` | Optional custom model data for the Crafter item |
| `settings.crafter.particle`, `particle-interval-ticks`, `particle-count`, `particle-player-range`, `particle-location`, `particle-delta`, `particle-speed` | Crafter particle effect |
| `settings.blueprint.custom-model-data` | Optional blueprint item model data |
| `settings.items.block-placement-default` | Default for newly created items |
| `settings.items.vanilla-crafting-default` | Default for newly created items |
| `settings.weight.overload-threshold-kg` | Weight in kg before exhaustion penalties begin |
| `settings.weight.speed-and-jump-reduction-percent-per-kg` | Speed and jump reduction percentage per kg above the threshold |
| `settings.looter.max-populated-slots` | Default maximum occupied looter slots |
| `settings.looter.slot-chance-decrease` | Default percentage-point reduction per later occupied slot |
| `settings.looter.particle-interval-ticks` | Looter particle refresh interval |
| `settings.looter.particle-color` | Looter cube outline hex color |
| `settings.looter.search-milliseconds-per-0.1kg` | Additional search duration in ms per 0.1 kg |
| `settings.integrations.executable-items.enabled` | Enable ExecutableItems compatibility import |
| `settings.integrations.executable-items.mode` | Compatibility handling mode |
| `resource-pack.server-ip` | Public hostname/IP serving generated pack |
| `resource-pack.web-server-port` | HTTP port for generated pack |
| `resource-pack.enforcement` | `REQUIRED`, `OPTIONAL`, or `NONE` |

## Wiki maintenance

For each change, update the relevant player/admin section, commands table, configuration table, sample files, and version/build instructions in both this English wiki and the Vietnamese wiki. Keep player instructions free of admin-only controls; document permissions and operator workflows in the admin/developer guide.
