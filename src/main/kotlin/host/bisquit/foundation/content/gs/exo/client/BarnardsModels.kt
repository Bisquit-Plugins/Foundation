package host.bisquit.foundation.content.gs.exo.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.gs.exo.Barnards
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators
import net.minecraft.client.data.models.model.ModelTemplate
import net.minecraft.client.data.models.model.ModelTemplates
import net.minecraft.client.data.models.model.TextureMapping
import net.minecraft.client.data.models.model.TextureSlot
import net.minecraft.client.resources.model.sprite.Material

fun barnardsModels(blocks: BlockModelGenerators, items: ItemModelGenerators) {
    fun texture(name: String) = Material(Foundation.id("block/barnardssystem/barnarda_c/$name"))
    val door = Barnards.VIOLET_DOOR.get()
    val doorTextures = TextureMapping().put(TextureSlot.TOP, texture("violet_door_upper")).put(TextureSlot.BOTTOM, texture("violet_door_lower"))
    fun doorModel(template: ModelTemplate) =
        BlockModelGenerators.plainVariant(template.create(door, doorTextures, blocks.modelOutput))
    blocks.blockStateOutput.accept(BlockModelGenerators.createDoor(door,
        doorModel(ModelTemplates.DOOR_BOTTOM_LEFT), doorModel(ModelTemplates.DOOR_BOTTOM_LEFT_OPEN),
        doorModel(ModelTemplates.DOOR_BOTTOM_RIGHT), doorModel(ModelTemplates.DOOR_BOTTOM_RIGHT_OPEN),
        doorModel(ModelTemplates.DOOR_TOP_LEFT), doorModel(ModelTemplates.DOOR_TOP_LEFT_OPEN),
        doorModel(ModelTemplates.DOOR_TOP_RIGHT), doorModel(ModelTemplates.DOOR_TOP_RIGHT_OPEN)))
    items.generateFlatItem(door.asItem(), Foundation.id("item/barnarda/violet_door"), ModelTemplates.FLAT_ITEM)

    val trapdoor = Barnards.VIOLET_TRAPDOOR.get()
    val trapdoorTexture = TextureMapping.defaultTexture(texture("violet_trapdoor"))
    val bottom = ModelTemplates.TRAPDOOR_BOTTOM.create(trapdoor, trapdoorTexture, blocks.modelOutput)
    blocks.blockStateOutput.accept(BlockModelGenerators.createTrapdoor(trapdoor,
        BlockModelGenerators.plainVariant(ModelTemplates.TRAPDOOR_TOP.create(trapdoor, trapdoorTexture, blocks.modelOutput)),
        BlockModelGenerators.plainVariant(bottom),
        BlockModelGenerators.plainVariant(ModelTemplates.TRAPDOOR_OPEN.create(trapdoor, trapdoorTexture, blocks.modelOutput))))
    blocks.registerSimpleItemModel(trapdoor, bottom)
}
