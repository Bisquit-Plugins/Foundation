package host.bisquit.foundation.content.gs.blocks.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.client.decorationLadder
import host.bisquit.foundation.content.core.blocks.client.decorationShapes
import host.bisquit.foundation.content.core.blocks.client.horizontalBlock
import host.bisquit.foundation.content.core.blocks.client.simpleBlock
import host.bisquit.foundation.content.gs.blocks.ActivePadBlock
import host.bisquit.foundation.content.gs.blocks.GsDecoration
import host.bisquit.foundation.content.gs.blocks.GsMachines
import host.bisquit.foundation.content.gs.blocks.LandingPadPartBlock
import host.bisquit.foundation.content.gs.blocks.StorageModuleBlock
import host.bisquit.foundation.core.registry.BlockEntry
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.BlockModelGenerators.ROTATION_HORIZONTAL_FACING
import net.minecraft.client.data.models.BlockModelGenerators.createBooleanModelDispatch
import net.minecraft.client.data.models.BlockModelGenerators.plainVariant
import net.minecraft.client.data.models.ItemModelGenerators
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator
import net.minecraft.client.data.models.blockstates.PropertyDispatch
import net.minecraft.client.data.models.model.ModelLocationUtils
import net.minecraft.client.data.models.model.ModelTemplate
import net.minecraft.client.data.models.model.TextureMapping
import net.minecraft.client.data.models.model.TextureSlot
import net.minecraft.client.resources.model.sprite.Material
import java.util.Optional

private fun model(name: String) = Foundation.id("block/$name")

fun gsMachineModels(blocks: BlockModelGenerators, items: ItemModelGenerators) = with(GsMachines) {
    facingMachines.forEach { blocks.horizontalBlock(it.get(), model(it.id.path)) }
    listOf(HYDROPONIC_FARM, SINGLE_SOLAR_PANEL, MODERN_SINGLE_SOLAR_PANEL, ADVANCED_LANDING_PAD, ADVANCED_LANDING_PAD_FULL)
        .forEach { blocks.simpleBlock(it.get(), model(it.id.path)) }

    listOf(GRAVITATION_MODULE, ENERGY_PAD).forEach { pad ->
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(pad.get()).with(createBooleanModelDispatch(ActivePadBlock.ACTIVE,
            plainVariant(model("${pad.id.path}_on")), plainVariant(model(pad.id.path)))))
    }

    mapOf(MODERN_STORAGE_MODULE to "module_t3", ADVANCED_OXYGEN_STORAGE_MODULE to "oxmodule_t2").forEach { (module, texture) ->
        val front = ModelTemplate(Optional.of(model("${module.id.path}_base")), Optional.empty(), TextureSlot.NORTH, TextureSlot.SOUTH)
        val levels = PropertyDispatch.initial(StorageModuleBlock.FILL).generate { fill ->
            val face = Material(model("overworld/storage_module/${texture}_$fill"))
            plainVariant(front.createWithSuffix(module.get(), "_$fill", TextureMapping().put(TextureSlot.NORTH, face).put(TextureSlot.SOUTH, face),
                blocks.modelOutput))
        }
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(module.get()).with(levels).with(ROTATION_HORIZONTAL_FACING))
    }

    blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(ADVANCED_LANDING_PAD_PART.get()).with(createBooleanModelDispatch(
        LandingPadPartBlock.EDGE, plainVariant(model("advanced_landing_pad_part_edge")), plainVariant(model("advanced_landing_pad")))))

    val full = setOf<BlockEntry<*>>(MODERN_STORAGE_MODULE, ADVANCED_OXYGEN_STORAGE_MODULE)
    val panelTops = mapOf<BlockEntry<*>, String>(MODERN_SOLAR_PANEL to "modern_solarpanel_top", SOLAR_WIND_PANEL to "solarwind_top")
    GsMachines.blocks.filter { it.item != null }.forEach { entry ->
        val id = entry.id.path
        val parent = model(if (entry in full) "${id}_16" else id)
        val item = panelTops[entry]?.let { top ->
            ModelTemplate(Optional.of(parent), Optional.empty(), TextureSlot.UP).create(ModelLocationUtils.getModelLocation(entry.asItem()),
                TextureMapping().put(TextureSlot.UP, Material(model("overworld/$top"))), blocks.modelOutput)
        } ?: parent
        blocks.registerSimpleItemModel(entry.get(), item)
    }
}

fun gsDecorationModels(blocks: BlockModelGenerators, items: ItemModelGenerators) {
    GsDecoration.fullBlocks.forEach { entry ->
        val model = model(entry.id.path)
        blocks.simpleBlock(entry.get(), model)
        blocks.registerSimpleItemModel(entry.get(), model)
    }
    GsDecoration.DECORATION_SHAPES.forEach { (base, shapes) -> blocks.decorationShapes(model(base.id.path), *shapes.toTypedArray()) }
    GsDecoration.DECORATION_LADDERS.keys.forEach(blocks::decorationLadder)
}
