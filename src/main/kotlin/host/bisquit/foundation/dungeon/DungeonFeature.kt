package host.bisquit.foundation.dungeon

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.dungeon.client.DungeonClient
import host.bisquit.foundation.dungeon.test.DungeonGameTests
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.block.entity.BlockEntityType
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.registries.DeferredRegister

object DungeonFeature : Feature {
    private val entities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Foundation.ID)
    val SPAWNER = entities.register("dungeon_spawner") { ->
        BlockEntityType(::DungeonSpawnerBlockEntity, DungeonTier.entries.mapTo(mutableSetOf()) { it.spawnerBlock })
    }
    val CHEST = entities.register("dungeon_treasure_chest") { ->
        BlockEntityType(::DungeonChestBlockEntity, DungeonTier.entries.mapTo(mutableSetOf()) { it.chestBlock })
    }
    override val gameTests = listOf(DungeonGameTests::class.java)

    override fun register(modBus: IEventBus) {
        entities.register(modBus)
        if (FMLEnvironment.getDist().isClient) DungeonClient.register(modBus)
    }
}
