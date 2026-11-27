package vn.extractionfantasy.synthworks.resource

import com.sun.net.httpserver.HttpServer
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.event.Listener
import org.bukkit.event.EventHandler
import org.bukkit.event.player.PlayerJoinEvent
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import vn.extractionfantasy.synthworks.SynthworksPlugin

class ResourcePackManager(private val plugin: SynthworksPlugin) : Listener {
    data class Asset(val kind: Kind, val name: String, val file: File) {
        enum class Kind { TEXTURE, MODEL }
        val key get() = (if (kind == Kind.TEXTURE) "texture:" else "model:") + name
    }

    private val root get() = File(plugin.dataFolder, "resource")
    private val textures get() = File(root, "textures")
    private val modelTextureDir get() = File(textures, "models")
    private val models get() = File(root, "models")
    private val equipments get() = File(root, "equipments")
    private val packFile get() = File(plugin.dataFolder, "resource-pack.zip")
    private var http: HttpServer? = null
    private var sha1: ByteArray = ByteArray(20)

    @EventHandler
    fun onJoin(event: PlayerJoinEvent) {
        if (plugin.config.getString("resource-pack.enforcement", "REQUIRED").equals("NONE", true)) return
        Bukkit.getScheduler().runTaskLater(plugin, Runnable {
            if (event.player.isOnline) {
                send(event.player)
                refreshItemModels(event.player)
            }
        }, 20L)
    }

    fun start() {
        listOf(textures, modelTextureDir, models, equipments).forEach { it.mkdirs() }
        rebuild()
        val port = plugin.config.getInt("resource-pack.web-server-port", 5000).coerceIn(1, 65535)
        try {
            http = HttpServer.create(InetSocketAddress("0.0.0.0", port), 0).also { server ->
                server.createContext("/synthworks.zip") { exchange ->
                    val bytes = runCatching { Files.readAllBytes(packFile.toPath()) }.getOrElse { ByteArray(0) }
                    exchange.responseHeaders.add("Content-Type", "application/zip")
                    exchange.responseHeaders.add("Cache-Control", "no-cache")
                    exchange.sendResponseHeaders(if (bytes.isEmpty()) 404 else 200, bytes.size.toLong())
                    exchange.responseBody.use { it.write(bytes) }
                }
                server.executor = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "Synthworks-pack-http").apply { isDaemon = true } }
                server.start()
            }
            Bukkit.getOnlinePlayers().forEach { player -> send(player); refreshItemModels(player) }
        } catch (exception: Exception) {
            plugin.logger.severe("Could not start resource pack HTTP server: ${exception.message}")
        }
    }

    fun stop() { http?.stop(0); http = null }

    fun assets(): List<Asset> {
        val found = mutableListOf<Asset>()
        fun collect(dir: File, kind: Asset.Kind, ext: String) {
            if (!dir.isDirectory) return
            dir.walkTopDown().filter { it.isFile && it.extension.equals(ext, true) }.sortedBy { it.path }.forEach { file ->
                val name = file.relativeTo(dir).invariantSeparatorsPath.removeSuffix(".${file.extension}").lowercase(Locale.ROOT)
                if (name.split('/').all { it.matches(Regex("[a-z0-9._-]+")) }) found += Asset(kind, name, file)
            }
        }
        collect(textures, Asset.Kind.TEXTURE, "png")
        collect(models, Asset.Kind.MODEL, "json")
        return found
    }

    fun previewItem(asset: Asset): ItemStack {
        val material = if (asset.kind == Asset.Kind.TEXTURE) Material.CLAY_BALL else Material.WOODEN_SWORD
        return ItemStack(material).also { stack -> setItemModel(stack, NamespacedKey("synthworks", "preview/${asset.kind.name.lowercase()}/${asset.name}")) }
    }

    fun setItemModel(stack: ItemStack, key: NamespacedKey) {
        runCatching { stack.itemMeta.also { meta -> meta.setItemModel(key); stack.itemMeta = meta } }
            .onFailure { plugin.logger.warning("Could not assign custom item model $key: ${it.message}") }
    }

    fun applySelectedModel(stack: ItemStack, itemId: String, selection: String?) {
        if (selection.isNullOrBlank()) return
        setItemModel(stack, NamespacedKey("synthworks", "custom/${itemId.replace(':', '_')}"))
    }

    fun findTexture(filename: String): File? = equipments.walkTopDown()
        .filter { it.isFile && it.extension.equals("png", true) && it.name.equals(filename, true) }
        .singleOrNull()

    fun applySelectedEquipment(stack: ItemStack, itemId: String, selection: String?) {
        val type = selection?.substringBefore(':') ?: return
        val slot = when (type) {
            "elytra", "chestplate" -> EquipmentSlot.CHEST
            "helmet" -> EquipmentSlot.HEAD
            "leggings" -> EquipmentSlot.LEGS
            "boots" -> EquipmentSlot.FEET
            else -> return
        }
        runCatching {
            val meta = stack.itemMeta
            val component = meta.equippable
            component.slot = slot
            component.model = NamespacedKey("synthworks", "custom/${itemId.replace(':', '_')}")
            meta.setEquippable(component)
            stack.itemMeta = meta
        }.onFailure { plugin.logger.warning("Could not assign equipment model to $itemId: ${it.message}") }
    }

    fun rebuildAndSend(forceSend: Boolean = false) {
        val previousHash = sha1.clone()
        rebuild()
        if (forceSend || !previousHash.contentEquals(sha1)) {
            if (packUrl() != null) Bukkit.getOnlinePlayers().forEach(::send)
        }
        Bukkit.getOnlinePlayers().forEach(::refreshItemModels)
    }

    fun packUrl(): String? {
        val policy = plugin.config.getString("resource-pack.enforcement", "REQUIRED")?.uppercase() ?: "REQUIRED"
        if (policy == "NONE") return null
        val host = plugin.config.getString("resource-pack.server-ip", "127.0.0.1")?.trim().orEmpty()
        if (host.isBlank() || host == "127.0.0.1" || host == "localhost") {
            plugin.logger.warning("Set resource-pack.server-ip to a publicly reachable server address so players can download the pack.")
        }
        return "http://$host:${plugin.config.getInt("resource-pack.web-server-port", 5000)}/synthworks.zip"
    }

    fun send(player: Player) {
        val url = packUrl() ?: return
        val required = plugin.config.getString("resource-pack.enforcement", "REQUIRED").equals("REQUIRED", true)
        runCatching {
            player.setResourcePack(url, sha1, net.kyori.adventure.text.Component.text("Synthworks custom items"), required)
        }.onFailure { plugin.logger.warning("Could not send resource pack to ${player.name}: ${it.message}") }
    }

    private fun refreshItemModels(player: Player) {
        fun apply(stack: ItemStack?): ItemStack? {
            val id = plugin.itemManager.itemId(stack) ?: return stack
            val definition = plugin.itemManager.definition(id) ?: return stack
            applySelectedModel(stack!!, id, definition.resourceModel)
            applySelectedEquipment(stack, id, definition.equipmentModel)
            return stack
        }
        player.inventory.contents.forEachIndexed { index, stack -> player.inventory.setItem(index, apply(stack)) }
        player.inventory.armorContents = player.inventory.armorContents.map(::apply).toTypedArray()
        player.inventory.setItemInOffHand(apply(player.inventory.itemInOffHand))
    }

    @Synchronized
    fun rebuild() {
        listOf(textures, modelTextureDir, models, equipments).forEach { it.mkdirs() }
        val files = linkedMapOf<String, ByteArray>()
        files["pack.mcmeta"] = """{"pack":{"pack_format":75,"description":"Synthworks custom items"}}""".toByteArray()
        assets().filter { it.kind == Asset.Kind.TEXTURE }.forEach { asset ->
            val path = "assets/synthworks/textures/item/${asset.name}.png"
            files[path] = Files.readAllBytes(asset.file.toPath())
        }
        assets().filter { it.kind == Asset.Kind.MODEL }.forEach { asset ->
            files["assets/synthworks/models/custom/${asset.name}.json"] = normalizeModel(Files.readString(asset.file.toPath())).toByteArray()
            addItemDefinition(files, "preview/model/${asset.name}", "synthworks:custom/${asset.name}")
        }
        assets().filter { it.kind == Asset.Kind.TEXTURE }.forEach { asset ->
            val texture = "synthworks:item/${asset.name}"
            files["assets/synthworks/models/generated/${asset.name}.json"] = """{"parent":"minecraft:item/generated","textures":{"layer0":"$texture"}}""".toByteArray()
            addItemDefinition(files, "preview/texture/${asset.name}", "synthworks:generated/${asset.name}")
        }
        plugin.itemManager.allDefinitions().forEach { definition ->
            val selection = definition.resourceModel ?: return@forEach
            val parts = selection.split(':', limit = 2)
            if (parts.size != 2) return@forEach
            val target = when (parts[0]) {
                "texture" -> "synthworks:generated/${parts[1]}"
                "model" -> "synthworks:custom/${parts[1]}"
                else -> return@forEach
            }
            if (parts[0] == "texture") {
                val asset = assets().firstOrNull { it.kind == Asset.Kind.TEXTURE && it.name == parts[1] } ?: return@forEach
                val texture = "synthworks:item/${asset.name}"
                files.putIfAbsent("assets/synthworks/models/generated/${asset.name}.json", """{"parent":"minecraft:item/generated","textures":{"layer0":"$texture"}}""".toByteArray())
            } else if (assets().none { it.kind == Asset.Kind.MODEL && it.name == parts[1] }) return@forEach
            addItemDefinition(files, "custom/${definition.id.replace(':', '_')}", target)
        }
        plugin.itemManager.allDefinitions().forEach { definition ->
            val selection = definition.equipmentModel ?: return@forEach
            val parts = selection.split(':', limit = 2)
            if (parts.size != 2) return@forEach
            val textureFile = findTexture(parts[1]) ?: return@forEach
            val itemId = definition.id.replace(':', '_')
            val layer = when (parts[0]) {
                "elytra" -> "wings"
                "leggings" -> "humanoid_leggings"
                "helmet", "chestplate", "boots" -> "humanoid"
                else -> return@forEach
            }
            val textureId = "custom/$itemId"
            files["assets/synthworks/textures/entity/equipment/$layer/$textureId.png"] = Files.readAllBytes(textureFile.toPath())
            files["assets/synthworks/equipment/$textureId.json"] = """{"layers":{"$layer":[{"texture":"synthworks:$textureId"}]}}""".toByteArray()
        }
        runCatching {
            packFile.parentFile.mkdirs()
            ZipOutputStream(packFile.outputStream().buffered()).use { zip -> files.forEach { (path, bytes) -> zip.putNextEntry(ZipEntry(path)); zip.write(bytes); zip.closeEntry() } }
            sha1 = MessageDigest.getInstance("SHA-1").digest(Files.readAllBytes(packFile.toPath()))
        }.onFailure { plugin.logger.severe("Could not generate resource pack: ${it.message}") }
    }

    private fun addItemDefinition(files: MutableMap<String, ByteArray>, path: String, model: String) {
        files["assets/synthworks/items/$path.json"] = """{"model":{"type":"minecraft:model","model":"$model"}}""".toByteArray()
    }

    private fun normalizeModel(json: String): String = Regex("\"textures\"\\s*:\\s*\\{([^}]*)}").replace(json) { match ->
        val body = Regex("(\"[^\"]+\"\\s*:\\s*\")([^\"]+)(\")").replace(match.groupValues[1]) { texture ->
            val value = texture.groupValues[2]
            val resource = when {
                value.startsWith("#") -> value
                value.startsWith("synthworks:") && !value.startsWith("synthworks:item/") -> "synthworks:item/${value.removePrefix("synthworks:")}"
                ':' in value -> value
                else -> "synthworks:item/$value"
            }
            texture.groupValues[1] + resource + texture.groupValues[3]
        }
        "\"textures\":{$body}"
    }
}
