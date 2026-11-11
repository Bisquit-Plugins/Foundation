package host.bisquit.space.dungeon

import host.bisquit.space.core.Feature
import net.neoforged.bus.api.IEventBus
import host.bisquit.space.BisquitSpace
import host.bisquit.space.dungeon.client.DungeonClient
import host.bisquit.space.dungeon.test.DungeonGameTests
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.block.entity.BlockEntityType
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.registries.DeferredRegister

/** Dungeon boss spawners and locked treasure chests. */
object DungeonFeature : Feature {
    private val entities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, BisquitSpace.ID)
    val SPAWNER = entities.register("dungeon_spawner") { ->
        BlockEntityType.Builder.of(::DungeonSpawnerBlockEntity, *DungeonTier.entries.map { it.spawnerBlock }.toTypedArray()).build(null)
    }
    val CHEST = entities.register("dungeon_treasure_chest") { ->
        BlockEntityType.Builder.of(::DungeonChestBlockEntity, *DungeonTier.entries.map { it.chestBlock }.toTypedArray()).build(null)
    }
    override val gameTests = listOf(DungeonGameTests::class.java)

    override fun register(modBus: IEventBus) {
        entities.register(modBus)
        if (FMLEnvironment.dist.isClient) DungeonClient.register(modBus)
    }
}
