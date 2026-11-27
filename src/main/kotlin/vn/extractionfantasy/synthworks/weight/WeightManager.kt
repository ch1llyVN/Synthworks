package vn.extractionfantasy.synthworks.weight

import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import com.destroystokyo.paper.event.player.PlayerJumpEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import org.bukkit.scheduler.BukkitTask
import vn.extractionfantasy.synthworks.SynthworksPlugin
import java.util.UUID
import kotlin.math.max

class WeightManager(private val plugin: SynthworksPlugin) : Listener {
    private data class SpeedState(var base: Float, var applied: Float)
    private val speed = mutableMapOf<UUID, SpeedState>()
    private var task: BukkitTask? = null
    private val overloadKg: Double get() = plugin.config.getDouble("settings.weight.overload-threshold-kg", 100.0).coerceAtLeast(0.0)
    private val reductionPerKg: Double get() = plugin.config.getDouble("settings.weight.speed-and-jump-reduction-percent-per-kg", 1.0).coerceIn(0.0, 100.0)

    fun start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, Runnable {
            Bukkit.getOnlinePlayers().forEach(::update)
        }, 1L, 20L)
    }

    fun stop() {
        task?.cancel()
        task = null
        Bukkit.getOnlinePlayers().forEach { player ->
            val state = speed.remove(player.uniqueId) ?: return@forEach
            if (player.walkSpeed == state.applied) player.walkSpeed = state.base
        }
    }

    @EventHandler
    fun onJoin(event: PlayerJoinEvent) = update(event.player)

    @EventHandler
    fun onJump(event: PlayerJumpEvent) {
        val player = event.player
        val weight = totalWeight(player)
        if (weight <= overloadKg) return
        val jumpMultiplier = multiplier(weight).toFloat()
        Bukkit.getScheduler().runTask(plugin, Runnable {
            if (!player.isOnline || jumpMultiplier >= 1.0) return@Runnable
            val velocity = player.velocity
            player.velocity = velocity.setY((velocity.y * jumpMultiplier).toDouble())
        })
    }

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        speed.remove(event.player.uniqueId)
    }

    fun totalWeight(player: Player): Double =
        (player.inventory.storageContents.asSequence() + player.inventory.armorContents.asSequence() + sequenceOf(player.inventory.itemInOffHand))
            .sumOf(::stackWeight)

    fun itemWeight(stack: ItemStack): Double = stackWeight(stack)

    private fun stackWeight(stack: ItemStack?): Double {
        if (stack == null || stack.type.isAir || !stack.hasItemMeta()) return 0.0
        val value = stack.itemMeta.persistentDataContainer.get(plugin.weightKey, PersistentDataType.DOUBLE) ?: return 0.0
        return if (value.isFinite() && value > 0.0) value * stack.amount else 0.0
    }

    private fun update(player: Player) {
        val weight = totalWeight(player)
        if (weight <= overloadKg) {
            speed.remove(player.uniqueId)?.let { state ->
                if (player.walkSpeed == state.applied) player.walkSpeed = state.base
            }
            return
        }

        val state = speed.getOrPut(player.uniqueId) { SpeedState(player.walkSpeed, player.walkSpeed) }
        if (player.walkSpeed != state.applied) state.base = player.walkSpeed
        val multiplier = multiplier(weight)
        val nextSpeed = (state.base * multiplier.toFloat()).coerceIn(-1.0f, 1.0f)
        player.walkSpeed = nextSpeed
        state.applied = nextSpeed
        player.sendActionBar(plugin.messages.component("weight.actionbar", mapOf(
            "weight" to "%.1f".format(java.util.Locale.US, weight),
            "speed" to "%.0f".format(java.util.Locale.US, (1.0 - multiplier) * 100),
            "jump" to "%.0f".format(java.util.Locale.US, (1.0 - multiplier) * 100)
        )))
    }

    private fun multiplier(weight: Double): Double =
        max(0.0, 1.0 - (weight - overloadKg).coerceAtLeast(0.0) * reductionPerKg / 100.0)
}
