package vn.extractionfantasy.synthworks.looter

import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.Particle
import org.bukkit.entity.Display
import org.bukkit.entity.TextDisplay
import org.bukkit.block.Block
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.scheduler.BukkitTask
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import vn.extractionfantasy.synthworks.SynthworksPlugin
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Base64
import kotlin.random.Random

data class LootEntry(var stack: ItemStack, var chance: Double = 100.0)
data class LooterDefinition(
    val id: String,
    var name: String = id,
    var material: Material = Material.BARREL,
    var maxSlots: Int = 3,
    var slotChanceDecrease: Double = 5.0,
    var restockMinutes: Int = 15,
    val loot: MutableList<LootEntry> = mutableListOf()
)

class LooterManager(private val plugin: SynthworksPlugin) {
    private val definitions = linkedMapOf<String, LooterDefinition>()
    private val reservedDraftIds = mutableSetOf<String>()
    private val directory get() = File(plugin.dataFolder, "looters")
    private val legacyFile get() = File(plugin.dataFolder, "looters.yml")
    private val statesFile get() = File(plugin.dataFolder, "looter_states.yml")
    private val states = YamlConfiguration()
    private var particleTask: BukkitTask? = null

    fun load() {
        definitions.clear()
        directory.mkdirs()
        migrateLegacyProfiles()
        directory.walkTopDown().filter { it.isFile && it.extension.equals("yml", true) }.sortedBy { it.path }.forEach { file ->
            val yaml = YamlConfiguration.loadConfiguration(file)
            val id = yaml.getString("id") ?: file.nameWithoutExtension
            val s = yaml
            val material = Material.matchMaterial(s.getString("material", "BARREL") ?: "BARREL")
                ?.takeIf { it.isBlock && !it.isAir } ?: Material.BARREL
            val entries = mutableListOf<LootEntry>()
            s.getMapList("loot").forEach { raw ->
                val encoded = raw["item"] as? String ?: return@forEach
                runCatching { ItemStack.deserializeBytes(Base64.getDecoder().decode(encoded)) }.getOrNull()?.let {
                    entries += LootEntry(it, (raw["chance"] as? Number)?.toDouble()?.coerceIn(0.0, 100.0) ?: 100.0)
                }
            }
            definitions[id] = LooterDefinition(id, s.getString("name", id) ?: id, material,
                s.getInt("max-slots", plugin.config.getInt("settings.looter.max-populated-slots", 3)).coerceIn(1, 27),
                s.getDouble("slot-chance-decrease", plugin.config.getDouble("settings.looter.slot-chance-decrease", 5.0)).coerceIn(0.0, 100.0),
                s.getInt("restock-minutes", 15).coerceAtLeast(0), entries)
        }
        if (!statesFile.exists()) {
            statesFile.parentFile.mkdirs()
            states.save(statesFile)
        }
        states.load(statesFile)
    }

    fun save() {
        directory.mkdirs()
        val activeFiles = mutableSetOf<String>()
        definitions.values.forEach { d ->
            val yaml = YamlConfiguration()
            yaml.set("id", d.id)
            yaml.set("name", d.name)
            yaml.set("material", d.material.name)
            yaml.set("max-slots", d.maxSlots)
            yaml.set("slot-chance-decrease", d.slotChanceDecrease)
            yaml.set("restock-minutes", d.restockMinutes)
            yaml.set("loot", d.loot.map { mapOf("item" to Base64.getEncoder().encodeToString(it.stack.serializeAsBytes()), "chance" to it.chance) })
            val output = profileFile(d.name, d.id)
            yaml.save(output)
            activeFiles += output.canonicalPath
        }
        directory.walkTopDown().filter { it.isFile && it.extension.equals("yml", true) && it.canonicalPath !in activeFiles }
            .forEach { it.delete() }
    }

    private fun profileFile(name: String, id: String? = null): File {
        val safe = name.trim().replace(Regex("[^A-Za-z0-9._ -]"), "_").trim('.', ' ').take(80).ifBlank { "looter" }
        val base = File(directory, "$safe.yml")
        val conflictingId = if (base.isFile) YamlConfiguration.loadConfiguration(base).getString("id") else null
        return if (conflictingId == null || conflictingId == id) base else File(directory, "${safe}_${id ?: "profile"}.yml")
    }

    private fun migrateLegacyProfiles() {
        if (!legacyFile.isFile) return
        val yaml = YamlConfiguration.loadConfiguration(legacyFile)
        yaml.getConfigurationSection("looters")?.getKeys(false)?.forEach { id ->
            val source = yaml.getConfigurationSection("looters.$id") ?: return@forEach
            val profile = YamlConfiguration()
            profile.set("id", id)
            source.getKeys(true).forEach { key -> profile.set(key, source.get(key)) }
            val name = profile.getString("name", id) ?: id
            val target = profileFile(name, id)
            if (!target.exists()) profile.save(target)
        }
        val migrated = File(plugin.dataFolder, "looters.yml.migrated")
        runCatching { Files.move(legacyFile.toPath(), migrated.toPath(), StandardCopyOption.REPLACE_EXISTING) }
            .onFailure { plugin.logger.warning("Could not archive legacy looters.yml: ${it.message}") }
    }

    fun all(): List<LooterDefinition> = definitions.values.toList()
    fun get(id: String): LooterDefinition? = definitions[id]
    fun createDraft(): LooterDefinition {
        var n = 1
        while ("looter_$n" in definitions || "looter_$n" in reservedDraftIds) n++
        val id = "looter_$n"
        reservedDraftIds += id
        return LooterDefinition(id, id, maxSlots = plugin.config.getInt("settings.looter.max-populated-slots", 3).coerceIn(1, 27),
            slotChanceDecrease = plugin.config.getDouble("settings.looter.slot-chance-decrease", 5.0).coerceIn(0.0, 100.0))
    }
    fun copy(source: LooterDefinition): LooterDefinition = source.copy(loot = source.loot.map { LootEntry(it.stack.clone(), it.chance) }.toMutableList())
    fun saveDefinition(definition: LooterDefinition) {
        reservedDraftIds.remove(definition.id)
        definitions[definition.id] = copy(definition)
        save()
    }
    fun releaseDraft(id: String) { reservedDraftIds.remove(id) }
    fun delete(id: String) {
        definitions.remove(id)
        states.getConfigurationSection("placed")?.getKeys(false)?.filter { states.getString("placed.$it") == id }?.forEach { locationKey ->
            locationFromKey(locationKey)?.let { removeTimerDisplay(it, locationKey) }
            states.set("placed.$locationKey", null)
            states.set(locationKey, null)
        }
        saveStates()
        save()
    }

    fun registeredId(location: Location): String? = states.getString("placed.${key(location)}")
    fun definitionAt(location: Location): LooterDefinition? = registeredId(location)?.let(definitions::get)
    fun register(location: Location, id: String) {
        if (id !in definitions) return
        states.set("placed.${key(location)}", id)
        states.set("${key(location)}.restock-at", 0L)
        states.set("${key(location)}.slots", null)
        saveStates()
    }
    fun unregister(location: Location): String? {
        val key = key(location)
        val id = states.getString("placed.$key") ?: return null
        removeTimerDisplay(location, key)
        states.set("placed.$key", null)
        states.set(key, null)
        saveStates()
        return id
    }

    fun createItem(definition: LooterDefinition): ItemStack {
        val stack = ItemStack(definition.material)
        stack.itemMeta = stack.itemMeta.apply {
            displayName(plugin.itemManager.legacy.deserialize("&6${definition.name}"))
            lore(listOf(plugin.itemManager.legacy.deserialize("&7Place to deploy this looter.")))
            persistentDataContainer.set(plugin.looterItemKey, org.bukkit.persistence.PersistentDataType.STRING, definition.id)
        }
        return stack
    }

    fun open(player: Player, block: Block, definition: LooterDefinition) {
        val key = key(block.location)
        val restockAt = states.getLong("$key.restock-at", 0L)
        if (restockAt <= System.currentTimeMillis() || !states.contains("$key.slots")) {
            generate(definition, key)
        }
        LooterGui.openContainer(plugin, this, player, block.location, definition)
    }

    fun slotItems(location: Location): List<ItemStack?> {
        val key = key(location)
        val values = states.getList("$key.slots") ?: return List(27) { null }
        return (0..26).map { index ->
            val raw = values.getOrNull(index) as? String ?: return@map null
            if (raw.isEmpty()) null else runCatching { ItemStack.deserializeBytes(Base64.getDecoder().decode(raw)) }.getOrNull()
        }
    }

    fun saveSlotItems(location: Location, items: List<ItemStack?>) {
        val key = key(location)
        states.set("$key.slots", (0..26).map { i -> items.getOrNull(i)?.takeUnless { it.type.isAir }?.let { Base64.getEncoder().encodeToString(it.serializeAsBytes()) } ?: "" })
        if (!states.contains("$key.restock-at")) {
            val definition = definitionAt(location)
            states.set("$key.restock-at", System.currentTimeMillis() + (definition?.restockMinutes ?: 15) * 60_000L)
        }
        saveStates()
    }

    fun key(location: Location): String = "${location.world?.name}:${location.blockX},${location.blockY},${location.blockZ}"

    private fun generate(definition: LooterDefinition, key: String) {
        val slots = MutableList<String>(27) { "" }
        val max = definition.maxSlots.coerceIn(1, 27)
        val requested = Random.nextInt(1, max + 1)
        var filled = 0
        for (slot in (0 until 27).shuffled()) {
            if (filled >= requested || definition.loot.isEmpty()) break
            val chance = (100.0 - filled * definition.slotChanceDecrease).coerceIn(0.0, 100.0)
            if (Random.nextDouble(100.0) < chance) {
                chooseLoot(definition)?.let { slots[slot] = Base64.getEncoder().encodeToString(it.serializeAsBytes()); filled++ }
            }
        }
        if (filled == 0 && definition.loot.isNotEmpty()) {
            val slot = Random.nextInt(27); chooseLoot(definition)?.let { slots[slot] = Base64.getEncoder().encodeToString(it.serializeAsBytes()) }
        }
        states.set("$key.slots", slots)
        states.set("$key.restock-at", System.currentTimeMillis() + definition.restockMinutes * 60_000L)
        saveStates()
    }

    private fun chooseLoot(definition: LooterDefinition): ItemStack? {
        val entries = definition.loot.filter { it.chance > 0.0 }
        val total = entries.sumOf { it.chance }
        if (total <= 0.0) return null
        var roll = Random.nextDouble(total)
        for (entry in entries) { roll -= entry.chance; if (roll < 0) return entry.stack.clone() }
        return entries.last().stack.clone()
    }

    private fun saveStates() { runCatching { states.save(statesFile) }.onFailure { plugin.logger.severe("Could not save looter states: ${it.message}") } }

    fun startParticles() {
        val interval = plugin.config.getLong("settings.looter.particle-interval-ticks", 20L).coerceAtLeast(1L)
        particleTask = Bukkit.getScheduler().runTaskTimer(plugin, Runnable {
            updateTimerDisplays()
            val nearby = linkedMapOf<String, Location>()
            val placed = states.getConfigurationSection("placed")
            placed?.getKeys(false)?.forEach { locationKey ->
                val blockLocation = locationFromKey(locationKey) ?: return@forEach
                val world = blockLocation.world ?: return@forEach
                if (!world.isChunkLoaded(blockLocation.blockX shr 4, blockLocation.blockZ shr 4)) return@forEach
                if (blockLocation.block.type.isAir || states.getString("placed.$locationKey") !in definitions) return@forEach
                val isNearby = Bukkit.getOnlinePlayers().any { player ->
                    player.world == world && player.location.distanceSquared(blockLocation.clone().add(0.5, 0.5, 0.5)) <= 25.0
                }
                if (isNearby) nearby[locationKey] = blockLocation.clone().add(0.5, 0.5, 0.5)
            }
            val color = parseParticleColor(plugin.config.getString("settings.looter.particle-color", "#FFFF00"))
            val dust = Particle.DustOptions(color, 1.0f)
            nearby.values.forEach { loc ->
                val world = loc.world ?: return@forEach
                val half = 0.51
                val divisions = 16
                for (axis in 0..2) {
                    val sideAxes = (0..2).filter { it != axis }
                    for (firstSign in listOf(-half, half)) for (secondSign in listOf(-half, half)) {
                        for (step in 0..divisions) {
                            val coords = DoubleArray(3)
                            coords[axis] = -half + 2 * half * step / divisions
                            coords[sideAxes[0]] = firstSign
                            coords[sideAxes[1]] = secondSign
                            world.spawnParticle(Particle.DUST, loc.clone().add(coords[0], coords[1], coords[2]), 1, dust)
                        }
                    }
                }
            }
        }, interval, interval)
    }

    private fun updateTimerDisplays() {
        val placed = states.getConfigurationSection("placed") ?: return
        for (locationKey in placed.getKeys(false)) {
            val id = states.getString("placed.$locationKey") ?: continue
            if (id !in definitions) continue
            val blockLocation = locationFromKey(locationKey) ?: continue
            val world = blockLocation.world ?: continue
            if (!world.isChunkLoaded(blockLocation.blockX shr 4, blockLocation.blockZ shr 4)) continue
            val displayLocation = blockLocation.clone().add(0.5, 1.35, 0.5)
            val display = world.getNearbyEntities(displayLocation, 0.7, 1.1, 0.7)
                .filterIsInstance<TextDisplay>()
                .firstOrNull { it.persistentDataContainer.get(plugin.looterDisplayKey, org.bukkit.persistence.PersistentDataType.STRING) == locationKey }
                ?: world.spawn(displayLocation, TextDisplay::class.java).also {
                    it.persistentDataContainer.set(plugin.looterDisplayKey, org.bukkit.persistence.PersistentDataType.STRING, locationKey)
                    it.billboard = Display.Billboard.CENTER
                    it.isSeeThrough = true
                    it.isShadowed = true
                    it.isPersistent = true
                }
            val remainingSeconds = ((states.getLong("$locationKey.restock-at", 0L) - System.currentTimeMillis() + 999L) / 1000L).coerceAtLeast(0L)
            val text = if (remainingSeconds == 0L) "Ready" else "Restock: ${remainingSeconds / 60}:${(remainingSeconds % 60).toString().padStart(2, '0')}"
            display.text(Component.text(text, if (remainingSeconds == 0L) NamedTextColor.GREEN else NamedTextColor.GOLD))
            Bukkit.getOnlinePlayers().forEach { player ->
                if (player.isOp) player.showEntity(plugin, display) else player.hideEntity(plugin, display)
            }
        }
    }

    private fun parseParticleColor(value: String?): org.bukkit.Color {
        val hex = value.orEmpty().removePrefix("#")
        if (!hex.matches(Regex("[0-9a-fA-F]{6}"))) return org.bukkit.Color.YELLOW
        val rgb = hex.toInt(16)
        return org.bukkit.Color.fromRGB((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF)
    }

    private fun removeTimerDisplay(location: Location, locationKey: String) {
        val world = location.world ?: return
        if (!world.isChunkLoaded(location.blockX shr 4, location.blockZ shr 4)) return
        val center = location.clone().add(0.5, 1.35, 0.5)
        world.getNearbyEntities(center, 0.7, 1.1, 0.7).filterIsInstance<TextDisplay>()
            .filter { it.persistentDataContainer.get(plugin.looterDisplayKey, org.bukkit.persistence.PersistentDataType.STRING) == locationKey }
            .forEach { it.remove() }
    }

    private fun locationFromKey(locationKey: String): Location? {
        val worldName = locationKey.substringBeforeLast(':', "")
        val coords = locationKey.substringAfterLast(':', "").split(',')
        if (worldName.isBlank() || coords.size != 3) return null
        val world = Bukkit.getWorld(worldName) ?: return null
        val x = coords[0].toIntOrNull() ?: return null
        val y = coords[1].toIntOrNull() ?: return null
        val z = coords[2].toIntOrNull() ?: return null
        return Location(world, x.toDouble(), y.toDouble(), z.toDouble())
    }

    fun stop() { particleTask?.cancel(); particleTask = null }
}
