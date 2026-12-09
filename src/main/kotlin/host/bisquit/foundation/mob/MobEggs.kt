package host.bisquit.foundation.mob

import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.ItemEntry
import host.bisquit.foundation.core.registry.Tab
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.Mob
import net.minecraft.world.item.SpawnEggItem
import java.util.function.Supplier

object MobEggs : ContentModule("mob_eggs") {
    private val colors = mutableMapOf<ItemEntry<SpawnEggItem>, Pair<Int, Int>>()

    val EVOLVED_ZOMBIE = egg("evolved_zombie", MobEntities.EVOLVED_ZOMBIE, 44975, 7969893)
    val EVOLVED_SKELETON = egg("evolved_skeleton", MobEntities.EVOLVED_SKELETON, 12698049, 4802889)
    val EVOLVED_SPIDER = egg("evolved_spider", MobEntities.EVOLVED_SPIDER, 3419431, 11013646)
    val EVOLVED_CREEPER = egg("evolved_creeper", MobEntities.EVOLVED_CREEPER, 894731, 0)
    val EVOLVED_ENDERMAN = egg("evolved_enderman", MobEntities.EVOLVED_ENDERMAN, 1447446, 0)
    val EVOLVED_WITCH = egg("evolved_witch", MobEntities.EVOLVED_WITCH, 3407872, 5349438)
    val SLUDGELING = egg("sludgeling", MobEntities.SLUDGELING, 0x003200, 0x009600)
    val JUICER = egg("juicer", MobEntities.JUICER, 0xB4B43200.toInt(), 0xFF000200.toInt())
    val EVOLVED_COLD_BLAZE = egg("evolved_cold_blaze", MobEntities.EVOLVED_COLD_BLAZE, -16777216, -8388608)

    val all = listOf(EVOLVED_ZOMBIE, EVOLVED_SKELETON, EVOLVED_SPIDER, EVOLVED_CREEPER, EVOLVED_ENDERMAN, EVOLVED_WITCH, SLUDGELING, JUICER, EVOLVED_COLD_BLAZE)

    private fun egg(id: String, type: Supplier<out EntityType<out Mob>>, shell: Int, spots: Int) =
        item("${id}_spawn_egg", Tab.ITEMS) { SpawnEggs.item(type) }.also { colors[it] = shell to spots }

    override fun models(blocks: BlockModelGenerators, items: ItemModelGenerators) {
        SpawnEggs.model(items)
        colors.forEach { (egg, tint) -> SpawnEggs.tint(items, egg.get(), tint.first, tint.second) }
    }
}

val mobModules = listOf(MobEggs)
