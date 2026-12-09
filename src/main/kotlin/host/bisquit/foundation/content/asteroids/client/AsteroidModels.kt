package host.bisquit.foundation.content.asteroids.client

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.asteroids.AsteroidContent
import host.bisquit.foundation.content.core.blocks.client.decorationLadder
import host.bisquit.foundation.content.core.blocks.client.decorationShapes
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators

fun asteroidModels(blocks: BlockModelGenerators, items: ItemModelGenerators) {
    blocks.decorationShapes(Foundation.id("block/asteroids/asteroid_deco_model"), AsteroidContent.STEEL_DECORATION_STAIRS, AsteroidContent.STEEL_DECORATION_WALL)
    blocks.decorationLadder(AsteroidContent.STEEL_DECORATION_LADDER)
}
