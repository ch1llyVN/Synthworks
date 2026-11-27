package vn.extractionfantasy.synthworks.looter

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.block.Block
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.player.AsyncPlayerChatEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import org.bukkit.scheduler.BukkitTask
import vn.extractionfantasy.synthworks.SynthworksPlugin
import java.util.UUID
import kotlin.math.ceil

class LooterHolder(
    val mode: Mode,
    val id: String? = null,
    val page: Int = 0,
    val block: Block? = null,
    val draft: LooterDefinition? = null,
    val creating: Boolean = false,
    var selectedMaterial: Material? = null,
    val lootDraft: MutableList<LootEntry>? = null
) : InventoryHolder {
    lateinit var menu: Inventory
    val slots: MutableList<ItemStack?> = MutableList(27) { null }
    val status: MutableMap<Int, SearchState> = mutableMapOf()
    val tasks: MutableMap<Int, BukkitTask> = mutableMapOf()
    override fun getInventory() = menu
    enum class Mode { ADMIN, EDIT, MODEL, LOOT }
    enum class SearchState { SEARCHING, READY }
}

object LooterGui : Listener {
    private sealed interface ChatPrompt {
        data class Name(val draft: LooterDefinition) : ChatPrompt
        data class Chance(val draft: LooterDefinition, val entries: MutableList<LootEntry>, val entryIndex: Int, val page: Int) : ChatPrompt
        data class ParticleColor(val draft: LooterDefinition, val creating: Boolean) : ChatPrompt
    }
    private val prompts = mutableMapOf<UUID, ChatPrompt>()

    private fun inv(plugin: SynthworksPlugin, holder: LooterHolder, size: Int, title: String): Inventory =
        Bukkit.createInventory(holder, size, plugin.messages.component(title)).also { holder.menu = it }

    private fun item(plugin: SynthworksPlugin, material: Material, title: String, vararg lore: String): ItemStack = ItemStack(material).also { stack ->
        stack.itemMeta = stack.itemMeta.apply {
            displayName(plugin.messages.component(title))
            if (lore.isNotEmpty()) lore(lore.map(plugin.messages::component))
        }
    }

    private fun filler(plugin: SynthworksPlugin): ItemStack = item(plugin, Material.BLACK_STAINED_GLASS_PANE, "&8")

    private fun modelPreview(plugin: SynthworksPlugin, material: Material): ItemStack = ItemStack(material).also { preview ->
        preview.itemMeta = preview.itemMeta.apply {
            displayName(plugin.messages.component("&aSelected: ${material.name}"))
            lore(listOf(plugin.messages.component("&7Click confirm to apply this model")))
        }
    }

    fun openContainer(plugin: SynthworksPlugin, manager: LooterManager, player: Player, location: org.bukkit.Location, definition: LooterDefinition) {
        val holder = LooterHolder(LooterHolder.Mode.LOOT, id = definition.id, block = location.block)
        val menu = inv(plugin, holder, 27, "&8${definition.name}")
        manager.slotItems(location).forEachIndexed { slot, stack ->
            holder.slots[slot] = stack?.clone()
            menu.setItem(slot, if (stack == null) filler(plugin) else item(plugin, Material.GREEN_STAINED_GLASS_PANE, "&aSearch item", "&7Click to search"))
        }
        player.openInventory(menu)
    }

    fun openAdmin(plugin: SynthworksPlugin, player: Player, page: Int = 0) {
        val profiles = plugin.looterManager.all()
        val pages = maxOf(1, ceil(profiles.size / 45.0).toInt())
        val current = page.coerceIn(0, pages - 1)
        val h = LooterHolder(LooterHolder.Mode.ADMIN, page = current)
        val menu = inv(plugin, h, 54, "&8Looters &7(${current + 1}/$pages)")
        profiles.drop(current * 45).take(45).forEachIndexed { index, d ->
            menu.setItem(index, item(plugin, d.material, "&e${d.name}", "&7Model: ${d.material}", "&7Loot entries: ${d.loot.size}", "&aLeft-click: edit", "&bRight-click: give looter", "&cShift-right-click: delete"))
        }
        menu.setItem(45, item(plugin, Material.ARROW, "&ePrevious page"))
        menu.setItem(49, item(plugin, Material.EMERALD_BLOCK, "&aCreate looter", "&7Create a new looter profile"))
        menu.setItem(53, item(plugin, Material.ARROW, "&eNext page"))
        player.openInventory(menu)
    }

    private fun openEdit(plugin: SynthworksPlugin, player: Player, draft: LooterDefinition, creating: Boolean) {
        val h = LooterHolder(LooterHolder.Mode.EDIT, draft.id, draft = draft, creating = creating)
        val menu = inv(plugin, h, 27, "&8Looter: ${draft.name}")
        menu.setItem(10, item(plugin, Material.HOPPER, "&eMax slots: ${draft.maxSlots}", "&7Left-click: increase", "&7Right-click: decrease"))
        menu.setItem(12, item(plugin, Material.CLOCK, "&eSlot reduction: ${draft.slotChanceDecrease}%", "&7Left-click: increase by 1%", "&7Right-click: decrease by 1%"))
        menu.setItem(14, item(plugin, Material.BARREL, "&eModel", "&7Current: ${draft.material}", "&aClick to open model menu"))
        menu.setItem(16, item(plugin, Material.CHEST, "&eLoot (${draft.loot.size})", "&aClick to edit loot entries"))
        menu.setItem(20, item(plugin, Material.REPEATER, "&eRestock: ${draft.restockMinutes} minutes", "&7Left-click: increase by 1 minute", "&7Right-click: decrease by 1 minute"))
        val particleColor = plugin.config.getString("settings.looter.particle-color", "#FFFF00") ?: "#FFFF00"
        menu.setItem(18, item(plugin, Material.GLOWSTONE_DUST, "&eParticle color: $particleColor", "&7Click to enter a hex color in chat", "&7Example: #FFAA00"))
        menu.setItem(22, item(plugin, Material.BARRIER, "&cCancel", "&7Discard changes and return"))
        menu.setItem(25, item(plugin, Material.LIME_CONCRETE, "&aSave", if (creating) "&7Enter a name in chat to save" else "&7Save changes"))
        player.openInventory(menu)
    }

    private fun openModel(plugin: SynthworksPlugin, player: Player, draft: LooterDefinition) {
        val h = LooterHolder(LooterHolder.Mode.MODEL, draft.id, draft = draft, selectedMaterial = draft.material)
        val menu = inv(plugin, h, 27, "&8Choose Looter Model")
        for (slot in 0..26) menu.setItem(slot, filler(plugin))
        menu.setItem(13, item(plugin, Material.YELLOW_STAINED_GLASS_PANE, "&eModel: ${draft.material}", "&7Click a block in your inventory to select it", "&7Or hold a block and click this slot"))
        menu.setItem(18, item(plugin, Material.RED_STAINED_GLASS_PANE, "&cCancel"))
        menu.setItem(22, item(plugin, Material.LIME_STAINED_GLASS_PANE, "&aConfirm"))
        menu.setItem(26, item(plugin, Material.BARRIER, "&cCancel"))
        player.openInventory(menu)
    }

    private fun openLoot(plugin: SynthworksPlugin, player: Player, draft: LooterDefinition, entries: MutableList<LootEntry>, page: Int = 0) {
        val pages = maxOf(1, ceil(entries.size / 45.0).toInt())
        val current = page.coerceIn(0, pages - 1)
        val h = LooterHolder(LooterHolder.Mode.LOOT, draft.id, page = current, draft = draft, lootDraft = entries)
        val menu = inv(plugin, h, 54, "&8Loot entries &7(${current + 1}/$pages)")
        entries.drop(current * 45).take(45).forEachIndexed { index, entry ->
            val display = entry.stack.clone()
            display.itemMeta = display.itemMeta.apply {
                lore((lore() ?: emptyList()) + listOf(
                    plugin.messages.component("&eChance: ${entry.chance}%"),
                    plugin.messages.component("&aClick: set chance in chat"),
                    plugin.messages.component("&cShift-click: remove entry")
                ))
            }
            menu.setItem(index, display)
        }
        for (slot in 45..53) if (slot !in setOf(45, 47, 49, 51, 53)) menu.setItem(slot, filler(plugin))
        menu.setItem(45, item(plugin, Material.ARROW, "&ePrevious page"))
        menu.setItem(47, item(plugin, Material.RED_STAINED_GLASS_PANE, "&cCancel", "&7Discard loot edits"))
        menu.setItem(49, item(plugin, Material.BOOK, "&ePage ${current + 1} / $pages", "&7Shift-click items in your inventory to add"))
        menu.setItem(51, item(plugin, Material.LIME_STAINED_GLASS_PANE, "&aConfirm", "&7Keep loot edits and return"))
        menu.setItem(53, item(plugin, Material.ARROW, "&eNext page"))
        player.openInventory(menu)
    }

    @EventHandler
    fun onInteract(event: PlayerInteractEvent) {
        if (event.action != Action.RIGHT_CLICK_BLOCK || event.hand != EquipmentSlot.HAND) return
        val block = event.clickedBlock ?: return
        val plugin = event.player.server.pluginManager.plugins.filterIsInstance<SynthworksPlugin>().firstOrNull() ?: return
        val definition = plugin.looterManager.definitionAt(block.location) ?: return
        event.isCancelled = true
        plugin.looterManager.open(event.player, block, definition)
    }

    @EventHandler
    fun onPlace(event: BlockPlaceEvent) {
        val id = event.itemInHand.itemMeta?.persistentDataContainer?.get(event.player.server.pluginManager.plugins.filterIsInstance<SynthworksPlugin>().firstOrNull()?.looterItemKey ?: return, PersistentDataType.STRING) ?: return
        val plugin = event.player.server.pluginManager.plugins.filterIsInstance<SynthworksPlugin>().firstOrNull() ?: return
        val definition = plugin.looterManager.get(id) ?: return
        if (event.blockPlaced.type != definition.material) return
        plugin.looterManager.register(event.blockPlaced.location, id)
    }

    @EventHandler
    fun onBreak(event: BlockBreakEvent) {
        val plugin = event.player.server.pluginManager.plugins.filterIsInstance<SynthworksPlugin>().firstOrNull() ?: return
        val id = plugin.looterManager.registeredId(event.block.location) ?: return
        val definition = plugin.looterManager.get(id) ?: return
        plugin.looterManager.unregister(event.block.location)
        event.isDropItems = false
        val crate = plugin.looterManager.createItem(definition)
        val leftovers = event.player.inventory.addItem(crate)
        leftovers.values.forEach { event.block.world.dropItemNaturally(event.block.location, it) }
    }

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        synchronized(prompts) { prompts.remove(event.player.uniqueId) }
        val plugin = event.player.server.pluginManager.plugins.filterIsInstance<SynthworksPlugin>().firstOrNull() ?: return
        val holder = event.player.openInventory.topInventory.holder as? LooterHolder ?: return
        holder.draft?.let { if (plugin.looterManager.get(it.id) == null) plugin.looterManager.releaseDraft(it.id) }
    }

    @EventHandler
    fun onChat(event: AsyncPlayerChatEvent) {
        val prompt = synchronized(prompts) { prompts.remove(event.player.uniqueId) } ?: return
        event.isCancelled = true
        val input = event.message.trim()
        Bukkit.getScheduler().runTask(Bukkit.getPluginManager().plugins.filterIsInstance<SynthworksPlugin>().first(), Runnable {
            val plugin = Bukkit.getPluginManager().plugins.filterIsInstance<SynthworksPlugin>().firstOrNull() ?: return@Runnable
            when (prompt) {
                is ChatPrompt.Name -> {
                    if (input.equals("cancel", true) || input.isBlank()) {
                        plugin.messages.send(event.player, "&cSave cancelled.")
                        openEdit(plugin, event.player, prompt.draft, creating = true)
                    } else {
                        prompt.draft.name = input
                        plugin.looterManager.saveDefinition(prompt.draft)
                        plugin.messages.send(event.player, "&aLooter '${prompt.draft.name}' saved.")
                        openAdmin(plugin, event.player)
                    }
                }
                is ChatPrompt.Chance -> {
                    if (!input.equals("cancel", true)) {
                        val chance = input.toDoubleOrNull()
                        val entry = prompt.entries.getOrNull(prompt.entryIndex)
                        if (chance == null || chance !in 0.0..100.0) plugin.messages.send(event.player, "&cEnter a chance from 0 to 100, or type cancel.")
                        else if (entry != null) entry.chance = chance
                    }
                    openLoot(plugin, event.player, prompt.draft, prompt.entries, prompt.page)
                }
                is ChatPrompt.ParticleColor -> {
                    val hex = input.removePrefix("#")
                    if (input.equals("cancel", true)) {
                        openEdit(plugin, event.player, prompt.draft, prompt.creating)
                    } else if (!hex.matches(Regex("[0-9a-fA-F]{6}"))) {
                        plugin.messages.send(event.player, "&cEnter a valid hex color such as #FFAA00, or type cancel.")
                        synchronized(prompts) { prompts[event.player.uniqueId] = prompt }
                    } else {
                        plugin.config.set("settings.looter.particle-color", "#$hex")
                        plugin.saveConfig()
                        plugin.messages.send(event.player, "&aLooter particle color updated to #$hex.")
                        openEdit(plugin, event.player, prompt.draft, prompt.creating)
                    }
                }
            }
        })
    }

    @EventHandler
    fun onClick(event: InventoryClickEvent) {
        val h = event.view.topInventory.holder as? LooterHolder ?: return
        val player = event.whoClicked as? Player ?: return
        val plugin = Bukkit.getPluginManager().plugins.filterIsInstance<SynthworksPlugin>().firstOrNull() ?: return
        val slot = event.rawSlot

        if (h.mode == LooterHolder.Mode.LOOT && h.block != null) {
            handleContainerClick(event, plugin, player, h, slot)
            return
        }
        if (h.mode == LooterHolder.Mode.LOOT && slot >= 54 && event.isShiftClick) {
            event.isCancelled = true
            val stack = event.currentItem?.takeUnless { it.type.isAir } ?: return
            val entry = stack.clone()
            h.lootDraft?.add(LootEntry(entry))
            player.inventory.setItem(event.slot, null)
            h.draft?.let { openLoot(plugin, player, it, h.lootDraft!!, h.page) }
            return
        }
        if (h.mode == LooterHolder.Mode.LOOT && slot !in 0 until 54) return
        if (h.mode == LooterHolder.Mode.MODEL && slot >= event.view.topInventory.size) {
            event.isCancelled = true
            val selected = event.currentItem?.type ?: return
            if (selected.isBlock && !selected.isAir) {
                h.selectedMaterial = selected
                h.menu.setItem(13, modelPreview(plugin, selected))
            }
            return
        }
        event.isCancelled = true

        if (h.mode == LooterHolder.Mode.LOOT) {
            val entries = h.lootDraft ?: return
            val draft = h.draft ?: return
            when (slot) {
                45 -> openLoot(plugin, player, draft, entries, h.page - 1)
                47 -> openEdit(plugin, player, draft, creating = plugin.looterManager.get(draft.id) == null)
                49 -> Unit
                51 -> { draft.loot.clear(); draft.loot.addAll(entries.map { LootEntry(it.stack.clone(), it.chance) }); openEdit(plugin, player, draft, creating = plugin.looterManager.get(draft.id) == null) }
                53 -> openLoot(plugin, player, draft, entries, h.page + 1)
                in 0..44 -> {
                    val index = h.page * 45 + slot
                    val entry = entries.getOrNull(index) ?: return
                    if (event.isShiftClick) {
                        entries.removeAt(index)
                        openLoot(plugin, player, draft, entries, h.page)
                    } else {
                        synchronized(prompts) { prompts[player.uniqueId] = ChatPrompt.Chance(draft, entries, index, h.page) }
                        player.closeInventory()
                        plugin.messages.send(player, "&eEnter drop chance from 0 to 100 for ${entry.stack.type}. Type cancel to keep the current value.")
                    }
                }
            }
            return
        }

        if (!plugin.hasAdminPermission(player)) return
        when (h.mode) {
            LooterHolder.Mode.ADMIN -> {
                val profiles = plugin.looterManager.all()
                when (slot) {
                    49 -> openEdit(plugin, player, plugin.looterManager.createDraft(), creating = true)
                    45 -> openAdmin(plugin, player, h.page - 1)
                    53 -> openAdmin(plugin, player, h.page + 1)
                    in 0..44 -> {
                        val definition = profiles.getOrNull(h.page * 45 + slot) ?: return
                        when {
                            event.isShiftClick && event.click.isRightClick -> {
                                plugin.looterManager.delete(definition.id)
                                openAdmin(plugin, player, h.page)
                            }
                            event.click.isRightClick -> give(player, plugin.looterManager.createItem(definition))
                            event.click.isLeftClick -> openEdit(plugin, player, plugin.looterManager.copy(definition), creating = false)
                        }
                    }
                }
            }
            LooterHolder.Mode.EDIT -> {
                val draft = h.draft ?: return
                when (slot) {
                    10 -> { draft.maxSlots = (draft.maxSlots + if (event.click.isRightClick) -1 else 1).coerceIn(1, 27); openEdit(plugin, player, draft, h.creating) }
                    12 -> { draft.slotChanceDecrease = (draft.slotChanceDecrease + if (event.click.isRightClick) -1.0 else 1.0).coerceIn(0.0, 100.0); openEdit(plugin, player, draft, h.creating) }
                    14 -> openModel(plugin, player, draft)
                    16 -> openLoot(plugin, player, draft, draft.loot.map { LootEntry(it.stack.clone(), it.chance) }.toMutableList())
                    18 -> {
                        synchronized(prompts) { prompts[player.uniqueId] = ChatPrompt.ParticleColor(draft, h.creating) }
                        player.closeInventory()
                        plugin.messages.send(player, "&eEnter a hex color for looter particles, such as #FFAA00, or type cancel.")
                    }
                    20 -> { draft.restockMinutes = (draft.restockMinutes + if (event.click.isRightClick) -1 else 1).coerceIn(0, 1440); openEdit(plugin, player, draft, h.creating) }
                    22 -> {
                        if (h.creating) plugin.looterManager.releaseDraft(draft.id)
                        openAdmin(plugin, player)
                    }
                    25 -> if (h.creating) {
                        synchronized(prompts) { prompts[player.uniqueId] = ChatPrompt.Name(draft) }
                        player.closeInventory()
                        plugin.messages.send(player, "&eEnter a name for this looter in chat, or type cancel.")
                    } else {
                        plugin.looterManager.saveDefinition(draft)
                        plugin.messages.send(player, "&aLooter '${draft.name}' saved.")
                        openAdmin(plugin, player)
                    }
                }
            }
            LooterHolder.Mode.MODEL -> {
                val draft = h.draft ?: return
                when (slot) {
                    13 -> {
                        val cursor = event.cursor.type
                        val held = if (cursor.isBlock && !cursor.isAir) cursor else player.inventory.itemInMainHand.type
                        if (held.isBlock && !held.isAir) {
                            h.selectedMaterial = held
                            h.menu.setItem(13, modelPreview(plugin, held))
                        }
                    }
                    18, 26 -> openEdit(plugin, player, draft, creating = plugin.looterManager.get(draft.id) == null)
                    22 -> { h.selectedMaterial?.let { draft.material = it }; openEdit(plugin, player, draft, creating = plugin.looterManager.get(draft.id) == null) }
                }
            }
            LooterHolder.Mode.LOOT -> Unit
        }
    }

    @EventHandler
    fun onMenuDrag(event: org.bukkit.event.inventory.InventoryDragEvent) {
        val holder = event.view.topInventory.holder as? LooterHolder ?: return
        if (event.rawSlots.none { it < event.view.topInventory.size }) return
        event.isCancelled = true
        if (holder.mode != LooterHolder.Mode.MODEL || 13 !in event.rawSlots) return
        val type = event.oldCursor.type
        if (!type.isBlock || type.isAir) return
        holder.selectedMaterial = type
        val plugin = Bukkit.getPluginManager().plugins.filterIsInstance<SynthworksPlugin>().firstOrNull() ?: return
        holder.menu.setItem(13, modelPreview(plugin, type))
    }

    @EventHandler
    fun onClose(event: InventoryCloseEvent) {
        val h = event.inventory.holder as? LooterHolder ?: return
        if (h.mode == LooterHolder.Mode.LOOT && h.block != null) {
            val plugin = Bukkit.getPluginManager().plugins.filterIsInstance<SynthworksPlugin>().firstOrNull() ?: return
            h.tasks.values.forEach(BukkitTask::cancel)
            save(plugin, h)
        }
    }

    private fun startSearch(plugin: SynthworksPlugin, player: Player, h: LooterHolder, slot: Int) {
        val stack = h.slots[slot] ?: return
        h.status[slot] = LooterHolder.SearchState.SEARCHING
        h.menu.setItem(slot, item(plugin, Material.YELLOW_STAINED_GLASS_PANE, "&eSearching..."))
        val kg = plugin.weightManager.itemWeight(stack)
        val configuredMsPerTenthKg = plugin.config.getLong("settings.looter.search-milliseconds-per-0.1kg", 10L).coerceAtLeast(1L)
        val durationMs = if (kg <= 0.0) 1000L else ceil(kg * 10.0).toLong() * configuredMsPerTenthKg
        val ticks = ceil(durationMs / 50.0).toLong().coerceAtLeast(1L)
        h.tasks[slot] = Bukkit.getScheduler().runTaskLater(plugin, Runnable {
            if (!player.isOnline || player.openInventory.topInventory.holder !== h) return@Runnable
            h.status[slot] = LooterHolder.SearchState.READY
            val display = stack.clone()
            display.itemMeta = display.itemMeta.apply { displayName(Component.text("Ready to loot", NamedTextColor.GREEN)) }
            h.menu.setItem(slot, display)
        }, ticks)
    }

    private fun handleContainerClick(event: InventoryClickEvent, plugin: SynthworksPlugin, player: Player, h: LooterHolder, slot: Int) {
        if (slot !in 0 until 27) {
            if (event.isShiftClick && slot >= 27) {
                event.isCancelled = true
                val source = event.currentItem?.takeUnless { it.type.isAir } ?: return
                val empty = h.slots.indexOfFirst { it == null }
                if (empty < 0) return
                h.slots[empty] = source.clone()
                player.inventory.setItem(event.slot, null)
                h.menu.setItem(empty, filler(plugin))
                save(plugin, h)
            }
            return
        }
        event.isCancelled = true
        val stored = h.slots[slot]
        if (stored == null) {
            val cursor = event.cursor
            if (!cursor.type.isAir) {
                h.slots[slot] = cursor.clone()
                h.menu.setItem(slot, filler(plugin))
                player.setItemOnCursor(null)
                save(plugin, h)
            }
            return
        }
        when (h.status[slot]) {
            LooterHolder.SearchState.READY -> {
                give(player, stored.clone())
                h.slots[slot] = null
                h.status.remove(slot)
                h.menu.setItem(slot, filler(plugin))
                save(plugin, h)
            }
            LooterHolder.SearchState.SEARCHING -> Unit
            null -> startSearch(plugin, player, h, slot)
        }
    }

    private fun save(plugin: SynthworksPlugin, h: LooterHolder) { h.block?.let { plugin.looterManager.saveSlotItems(it.location, h.slots) } }

    private fun give(player: Player, stack: ItemStack) {
        player.inventory.addItem(stack).values.forEach { player.world.dropItemNaturally(player.location, it) }
    }
}
