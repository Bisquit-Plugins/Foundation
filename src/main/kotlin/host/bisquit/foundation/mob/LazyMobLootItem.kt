package host.bisquit.foundation.mob

import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.storage.loot.LootContext
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer
import net.minecraft.world.level.storage.loot.functions.LootItemFunction
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition
import java.util.function.Consumer

/** Resolves items owned by content slices that can be registered independently of the mob feature. */
class LazyMobLootItem(
    private val name: ResourceLocation,
    weight: Int,
    quality: Int,
    conditions: List<LootItemCondition>,
    functions: List<LootItemFunction>,
) : LootPoolSingletonContainer(weight, quality, conditions, functions) {
    override fun getType() = MobLoot.LAZY_ITEM.get()

    override fun createItemStack(output: Consumer<ItemStack>, context: LootContext) {
        val item = BuiltInRegistries.ITEM.get(name)
        if (item != Items.AIR) output.accept(ItemStack(item))
    }

    companion object {
        val CODEC = RecordCodecBuilder.mapCodec { instance ->
            instance.group(ResourceLocation.CODEC.fieldOf("name").forGetter(LazyMobLootItem::name))
                .and(singletonFields(instance)).apply(instance, ::LazyMobLootItem)
        }
    }
}
