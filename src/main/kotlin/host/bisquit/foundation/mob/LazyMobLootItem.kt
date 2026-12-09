package host.bisquit.foundation.mob

import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.Holder
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.storage.loot.LootContext
import net.minecraft.world.level.storage.loot.entries.SingleEntryContainerBase
import net.minecraft.world.level.storage.loot.functions.LootItemFunction
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition
import java.util.Optional
import java.util.function.Consumer

/** Resolves items owned by content slices that can be registered independently of the mob feature. */
class LazyMobLootItem(
    private val name: Identifier,
    weight: Int,
    quality: Int,
    condition: Optional<Holder<LootItemCondition>>,
    modifier: Optional<Holder<LootItemFunction>>,
) : SingleEntryContainerBase(weight, quality, condition, modifier) {
    override fun codec() = CODEC

    override fun createItemStack(output: Consumer<ItemStack>, context: LootContext) {
        val item = BuiltInRegistries.ITEM.getValue(name)
        if (item != Items.AIR) output.accept(ItemStack(item))
    }

    companion object {
        val CODEC: MapCodec<LazyMobLootItem> = RecordCodecBuilder.mapCodec { instance ->
            instance.group(Identifier.CODEC.fieldOf("name").forGetter(LazyMobLootItem::name))
                .and(uniformFields(instance)).apply(instance, ::LazyMobLootItem)
        }
    }
}
