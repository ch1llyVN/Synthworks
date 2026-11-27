package vn.extractionfantasy.synthworks.messages

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
import org.bukkit.command.CommandSender
import org.bukkit.configuration.file.YamlConfiguration
import vn.extractionfantasy.synthworks.SynthworksPlugin
import java.util.regex.Pattern

class MessageManager(private val plugin: SynthworksPlugin) {
    private val legacy = LegacyComponentSerializer.legacyAmpersand()
    private var english = YamlConfiguration()

    fun load() {
        val folder = plugin.dataFolder.resolve("lang")
        folder.mkdirs()
        val file = folder.resolve("en.yml")
        if (!file.exists()) plugin.saveResource("lang/en.yml", false)
        english = YamlConfiguration.loadConfiguration(file)
    }

    fun text(key: String, values: Map<String, Any?> = emptyMap()): String {
        var value = english.getString("messages.$key") ?: key
        values.forEach { (name, replacement) -> value = value.replace("{$name}", replacement?.toString() ?: "") }
        return value
    }

    fun component(key: String, values: Map<String, Any?> = emptyMap()): Component = legacy.deserialize(text(key, values))

    fun send(sender: CommandSender, rawMessage: String) = sender.sendMessage(legacy.deserialize(translate(rawMessage)))

    /** Translates GUI text and message templates while retaining the source English as fallback. */
    fun translate(raw: String): String {
        val normalizedRaw = raw.replace('§', '&')
        val entries = english.getConfigurationSection("messages") ?: return raw
        val keys = entries.getKeys(true).filterNot { entries.isConfigurationSection(it) }
        for (key in keys) {
            val source = english.getString("messages.$key") ?: continue
            if (source == normalizedRaw) return source
            val placeholders = Regex("\\{([A-Za-z_][A-Za-z0-9_]*)}").findAll(source).toList()
            if (placeholders.isEmpty()) continue
            val pattern = buildString {
                append('^')
                var offset = 0
                placeholders.forEach { match ->
                    append(Pattern.quote(source.substring(offset, match.range.first)))
                    append("(.*?)")
                    offset = match.range.last + 1
                }
                append(Pattern.quote(source.substring(offset)))
                append('$')
            }
            val match = Regex(pattern).matchEntire(normalizedRaw) ?: continue
            var translated = source
            placeholders.forEachIndexed { index, placeholder ->
                translated = translated.replace("{${placeholder.groupValues[1]}}", match.groupValues[index + 1])
            }
            return translated
        }
        return raw
    }

}
