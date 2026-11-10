package host.bisquit.space.content.gs.exo

import host.bisquit.space.core.registry.ContentModule
import host.bisquit.space.core.registry.ToolLevel
import net.minecraft.world.level.block.RotatedPillarBlock
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.neoforged.neoforge.client.model.generators.BlockStateProvider
import net.neoforged.neoforge.client.model.generators.ItemModelProvider

object ExoplanetLogs : ContentModule("gs_exo_logs") {
    private fun logProperties() = Properties.of().strength(2f, 6f).sound(SoundType.WOOD)

    val violetLog = block("barnarda_c_test_log") { RotatedPillarBlock(logProperties()) }.axe(ToolLevel.STONE)
    val glowingLog = block("barnarda_c_test_glow_log") {
        RotatedPillarBlock(logProperties().lightLevel { 5 })
    }.axe(ToolLevel.STONE)
    val birchLog = block("barnarda_c_birch_log") { RotatedPillarBlock(logProperties()) }
        .axe(ToolLevel.STONE).dropsOther(violetLog)
    val burntLog = block("proxima_b_log_1") { RotatedPillarBlock(logProperties()) }.axe(ToolLevel.IRON)
    val frozenLog = block("proxima_b_log_2") { RotatedPillarBlock(logProperties()) }.axe(ToolLevel.IRON)
    val mushroomLog = block("proxima_b_mushroom_log") { RotatedPillarBlock(logProperties()) }.axe(ToolLevel.IRON)

    override fun blockStates(provider: BlockStateProvider) {
        listOf(violetLog, glowingLog, birchLog, burntLog, frozenLog, mushroomLog).forEach { entry ->
            val model = provider.models().getExistingFile(provider.modLoc("block/${entry.id.path}"))
            provider.axisBlock(entry.get(), model, model)
        }
    }

    override fun itemModels(provider: ItemModelProvider) {
        listOf(violetLog, glowingLog, birchLog, burntLog, frozenLog, mushroomLog).forEach { entry ->
            provider.withExistingParent(entry.id.path, provider.modLoc("block/${entry.id.path}"))
        }
    }
}
