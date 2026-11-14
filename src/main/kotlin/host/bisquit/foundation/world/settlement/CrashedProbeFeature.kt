package host.bisquit.foundation.world.settlement

import com.mojang.serialization.MapCodec
import net.minecraft.core.BlockPos
import net.minecraft.util.RandomSource
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.levelgen.Heightmap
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
        val rock = venusRock
        val scorched = state("venus_scorched_rock")
        val radius = 5 + random.nextInt(4)
        val radiusSquared = radius * radius
        for (x in -radius..radius) for (y in 16..min(256 - center.y, 50)) for (z in -radius..radius)
            if (!level.isEmptyBlock(center.offset(x, y, z))) return false
        val cursor = BlockPos.MutableBlockPos()
        // Below the centre: the bowl, and scorched rock around it in the original random order.
        for (x in -radius - 1..radius + 1) for (y in -radius - 1..-1) for (z in -radius - 1..radius + 1) {
            cursor.setWithOffset(center, x, y, z)
            if (x * x + y * y + z * z <= radiusSquared) level.setBlock(cursor, Blocks.AIR.defaultBlockState(), 2)
            else if (level.getBlockState(cursor).block in rock && random.nextInt(5) == 0) level.setBlock(cursor, scorched, 2)
        }
        // Above it: a shaft cleared up to the highest block of each column.
        for (x in -radius..radius) for (z in -radius..radius) if (x * x + z * z <= radiusSquared) {
            val top = level.getHeight(Heightmap.Types.WORLD_SURFACE, center.x + x, center.z + z) - 1 - center.y
            for (y in 0..min(256 - center.y, top)) level.setBlock(cursor.setWithOffset(center, x, y, z), Blocks.AIR.defaultBlockState(), 2)
        }
        val pos = center.offset(0, -radius + 1, 0)
        level.setBlock(pos, state("venus_crashed_probe"), 3)
        (level.getBlockEntity(pos) as? CrashedProbeBlockEntity)?.let {
            it.setLootTable(CrashedProbeBlockEntity.LOOT, random.nextLong())
            it.dropCore = true
        }
        return true
    }
    private val venusRock by lazy { setOf("venus_soft_rock", "venus_hard_rock", "venus_volcanic_rock", "venus_pumice",
        "venus_dungeon_bricks_1", "venus_dungeon_bricks_2", "venus_aluminum_ore", "venus_copper_ore", "venus_galena_ore",
        "venus_quartz_ore", "venus_silicon_ore", "venus_tin_ore", "lead_block", "venus_solar_ore").mapTo(HashSet(), ::settlementBlock) }
}

class CrashedProbeChance : PlacementFilter() {
    override fun type() = Settlements.PROBE_CHANCE.get()
    override fun shouldPlace(context: PlacementContext, random: RandomSource, pos: BlockPos) = random.nextInt(5) != 0 && random.nextInt(190) == 0
    companion object { val CODEC: MapCodec<CrashedProbeChance> = MapCodec.unit(::CrashedProbeChance) }
}
