package host.bisquit.space.content.gs.exo

import host.bisquit.space.core.registry.ContentModule
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.material.MapColor
import net.neoforged.neoforge.client.model.generators.BlockStateProvider
import net.neoforged.neoforge.client.model.generators.ItemModelProvider

object TauCetiTerrain : ContentModule("gs_exo_tau_ceti") {
    val dirt = block("tauceti_f_dirt", Properties.of().mapColor(MapColor.DIRT).strength(0.2f, 0f).sound(SoundType.GRAVEL))
    val grass = block("tauceti_f_grass", Properties.of().mapColor(MapColor.GRASS).strength(0f).sound(SoundType.GRAVEL))
    val stone = block("tauceti_f_stone", Properties.of().mapColor(MapColor.STONE).strength(0f).sound(SoundType.STONE))

    override fun blockStates(provider: BlockStateProvider) {
        listOf(dirt, grass, stone).forEach { entry ->
            provider.simpleBlock(entry.get(), provider.models().getExistingFile(provider.modLoc("block/${entry.id.path}")))
        }
    }

    override fun itemModels(provider: ItemModelProvider) {
        listOf(dirt, grass, stone).forEach { entry ->
            provider.withExistingParent(entry.id.path, provider.modLoc("block/${entry.id.path}"))
        }
    }
}
