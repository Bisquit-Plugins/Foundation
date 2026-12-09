package host.bisquit.foundation.content.gs.solar

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.registry.Drops
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.Identifier
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.InsideBlockEffectApplier
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.LootPool
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.level.storage.loot.entries.DynamicLoot
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape

private val SOLAR_DROP = Foundation.id("solar_drop")

/** Keeps the loot table editable while resolving cross-module items and fixed ore bonuses at runtime. */
internal val solarDrops = Drops.Custom {
    LootTable.lootTable().withPool(LootPool.lootPool().add(DynamicLoot.dynamicEntry(SOLAR_DROP)))
}

/** Resolves cross-module drops after every content module has registered its items. */
class SolarDropBlock(
    properties: Properties,
    private val drop: String,
    private val base: Int = 1,
    private val bonus: Int = 0,
    private val fortune: Boolean = false,
    private val randomBonus: Int = 0,
    private val silk: Boolean = true,
) : Block(properties) {
    override fun getDrops(state: BlockState, params: LootParams.Builder): MutableList<ItemStack> =
        super.getDrops(state, params.withDynamicDrop(SOLAR_DROP) { consumer -> drops(params).forEach(consumer) })

    private fun drops(params: LootParams.Builder): List<ItemStack> {
        val tool = params.getOptionalParameter(LootContextParams.TOOL) ?: ItemStack.EMPTY
        val enchantments = params.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
        if (silk && tool.getEnchantmentLevel(enchantments.getOrThrow(Enchantments.SILK_TOUCH)) > 0) {
            return listOf(ItemStack(this))
        }
        val random = params.level.random
        val tier = if (fortune) tool.getEnchantmentLevel(enchantments.getOrThrow(Enchantments.FORTUNE)) else 0
        val count = if (tier > 0) {
            base * (random.nextInt(tier + 2) - 1).coerceAtLeast(0).inc() + bonus
        } else {
            base + if (randomBonus > 0) random.nextInt(randomBonus + 1) else bonus
        }
        val item = BuiltInRegistries.ITEM.getValue(Identifier.parse(drop))
        return if (item == Items.AIR) emptyList() else listOf(ItemStack(item, count))
    }
}

class IoAshBlock(properties: Properties) : Block(properties) {
    override fun getCollisionShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = SHAPE

    override fun entityInside(state: BlockState, level: Level, pos: BlockPos, entity: Entity, effects: InsideBlockEffectApplier, isPrecise: Boolean) {
        val movement = entity.deltaMovement
        entity.deltaMovement = movement.multiply(0.4, 1.0, 0.4)
    }

    companion object {
        private val SHAPE = box(0.0, 0.0, 0.0, 16.0, 14.0, 16.0)
    }
}
