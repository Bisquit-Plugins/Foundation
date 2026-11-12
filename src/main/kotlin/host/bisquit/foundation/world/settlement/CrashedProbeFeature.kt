package host.bisquit.foundation.world.settlement

import com.mojang.serialization.MapCodec
import net.minecraft.core.BlockPos
import net.minecraft.util.RandomSource
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.levelgen.feature.Feature
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration
import net.minecraft.world.level.levelgen.placement.PlacementContext
import net.minecraft.world.level.levelgen.placement.PlacementFilter
import kotlin.math.min

class CrashedProbeFeature : Feature<NoneFeatureConfiguration>(NoneFeatureConfiguration.CODEC) {
    override fun place(context: FeaturePlaceContext<NoneFeatureConfiguration>): Boolean {
        val level = context.level()
        val random = context.random()
        var center = context.origin().offset(-8, 0, -8)
        while (center.y > 5 && level.isEmptyBlock(center)) center = center.below()
        if (center.y <= 4) return false
        val rock = venusRock.toSet()
        val scorched = state("venus_scorched_rock")
        val radius = 5 + random.nextInt(4)
        val radiusSquared = radius * radius
        for (x in -radius..radius) for (y in -radius..min(256 - center.y, 50)) for (z in -radius..radius)
            if (y > 15 && !level.isEmptyBlock(center.offset(x, y, z))) return false
        for (x in -radius - 1..radius + 1) for (y in -radius - 1..256 - center.y) for (z in -radius - 1..radius + 1) {
            val pos = center.offset(x, y, z)
            if (x * x + min(0, y) * min(0, y) + z * z <= radiusSquared) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2)
            else if (y < 0 && level.getBlockState(pos).block in rock && random.nextInt(5) == 0)
                level.setBlock(pos, scorched, 2)
        }
        val pos = center.offset(0, -radius + 1, 0)
        level.setBlock(pos, state("venus_crashed_probe"), 3)
        (level.getBlockEntity(pos) as? CrashedProbeBlockEntity)?.let {
            it.setLootTable(CrashedProbeBlockEntity.LOOT, random.nextLong())
            it.dropCore = true
        }
        return true
    }
    private val venusRock get() = listOf("venus_soft_rock", "venus_hard_rock", "venus_volcanic_rock", "venus_pumice",
        "venus_dungeon_bricks_1", "venus_dungeon_bricks_2", "venus_aluminum_ore", "venus_copper_ore", "venus_galena_ore",
        "venus_quartz_ore", "venus_silicon_ore", "venus_tin_ore", "lead_block", "venus_solar_ore").map(::settlementBlock)
}

class CrashedProbeChance : PlacementFilter() {
    override fun type() = Settlements.PROBE_CHANCE.get()
    override fun shouldPlace(context: PlacementContext, random: RandomSource, pos: BlockPos) = random.nextInt(5) != 0 && random.nextInt(190) == 0
    companion object { val CODEC: MapCodec<CrashedProbeChance> = MapCodec.unit(::CrashedProbeChance) }
}
