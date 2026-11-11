package host.bisquit.space.world.terrain

import host.bisquit.space.BisquitSpace
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.levelgen.feature.Feature
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration

/** GalaxySpace's nickel pockets, including their asteroid-rock envelope and occasional copper cell. */
object NickelDepositFeature : Feature<NoneFeatureConfiguration>(NoneFeatureConfiguration.CODEC) {
    private val matrix = listOf(
        listOf("0000", "0110", "0110", "0000"),
        listOf("0110", "1221", "1321", "0110"),
        listOf("1110", "1210", "1110", "0000"),
        listOf("0100", "1110", "0100", "0000"),
    )

    override fun place(context: FeaturePlaceContext<NoneFeatureConfiguration>): Boolean {
        val random = context.random()
        if (random.nextInt(100) >= 85) return false
        val rock = BuiltInRegistries.BLOCK.get(BisquitSpace.id("asteroid_rock")).defaultBlockState()
        val nickel = BuiltInRegistries.BLOCK.get(BisquitSpace.id("nickel_ore")).defaultBlockState()
        val copper = BuiltInRegistries.BLOCK.get(BisquitSpace.id("copper_ore")).defaultBlockState()
        val level = context.level()
        for (y in matrix.indices) for (x in 0..3) for (z in 0..3) {
            val cell = when (random.nextInt(4)) {
                0 -> matrix[y][x][z]
                1 -> matrix[y][z][x]
                2 -> matrix[y][3 - x][3 - z]
                else -> matrix[y][3 - z][x]
            }
            val mixed = if (random.nextBoolean()) copper else nickel
            val pos = context.origin().offset(x + 6, y, z + 6)
            if (!level.getBlockState(pos).isSolidRender(level, pos)) continue
            val block = when (cell) {
                '1' -> rock
                '2' -> nickel
                '3' -> mixed
                else -> continue
            }
            level.setBlock(pos, block, 2)
        }
        return true
    }
}
