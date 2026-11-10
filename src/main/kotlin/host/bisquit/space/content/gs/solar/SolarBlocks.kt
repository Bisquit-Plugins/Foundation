package host.bisquit.space.content.gs.solar

import host.bisquit.space.BisquitSpace
import host.bisquit.space.core.block.FacingBlock
import host.bisquit.space.core.registry.Drops
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.enchantment.EnchantmentHelper
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.LootPool
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.level.storage.loot.entries.DynamicLoot
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape

private val SOLAR_DROP = BisquitSpace.id("solar_drop")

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
        val enchantments = params.level.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
        if (silk && EnchantmentHelper.getItemEnchantmentLevel(enchantments.getHolderOrThrow(Enchantments.SILK_TOUCH), tool) > 0) {
            return listOf(ItemStack(this))
        }
        val random = params.level.random
        val tier = if (fortune) EnchantmentHelper.getItemEnchantmentLevel(enchantments.getHolderOrThrow(Enchantments.FORTUNE), tool) else 0
        val count = if (tier > 0) {
            base * (random.nextInt(tier + 2) - 1).coerceAtLeast(0).inc() + bonus
        } else {
            base + if (randomBonus > 0) random.nextInt(randomBonus + 1) else bonus
        }
        val item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(drop))
        return if (item == net.minecraft.world.item.Items.AIR) emptyList() else listOf(ItemStack(item, count))
    }
}

class SolarCrystalBlock(properties: Properties) : FacingBlock(properties) {
    override fun getDrops(state: BlockState, params: LootParams.Builder) =
        super.getDrops(state, params.withDynamicDrop(SOLAR_DROP) { consumer ->
            consumer.accept(ItemStack(BuiltInRegistries.ITEM.get(BisquitSpace.id("unknow_crystal"))))
        })
}

class SolarTreasureChest(properties: Properties) : FacingBlock(properties) {
    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = SHAPE

    companion object {
        private val SHAPE = box(1.0, 0.0, 1.0, 15.0, 14.0, 15.0)
    }
}

class SolarBossSpawner(properties: Properties) : Block(properties) {
    override fun getRenderShape(state: BlockState) = RenderShape.INVISIBLE
}

class IoAshBlock(properties: Properties) : Block(properties) {
    override fun getCollisionShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = SHAPE

    override fun entityInside(state: BlockState, level: Level, pos: BlockPos, entity: Entity) {
        val movement = entity.deltaMovement
        entity.deltaMovement = movement.multiply(0.4, 1.0, 0.4)
    }

    companion object {
        private val SHAPE = box(0.0, 0.0, 0.0, 16.0, 14.0, 16.0)
    }
}

class EuropaGeyserBlock(properties: Properties, private val lift: Double) : Block(properties) {
    override fun stepOn(level: Level, pos: BlockPos, state: BlockState, entity: Entity) {
        entity.deltaMovement = entity.deltaMovement.add(0.0, lift, 0.0)
    }
}

class IoGeyserBlock(properties: Properties, private val poison: Boolean) : Block(properties) {
    override fun stepOn(level: Level, pos: BlockPos, state: BlockState, entity: Entity) {
        if (poison && entity is Player) entity.addEffect(MobEffectInstance(MobEffects.POISON, 800))
        if (!poison && entity is LivingEntity) entity.igniteForSeconds(5f)
    }
}
