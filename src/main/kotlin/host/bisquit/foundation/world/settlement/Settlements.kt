package host.bisquit.foundation.world.settlement

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.world.settlement.client.SettlementClient
import host.bisquit.foundation.world.settlement.test.SettlementTests
import net.minecraft.core.registries.Registries
import net.minecraft.world.flag.FeatureFlags
import net.minecraft.world.inventory.MenuType
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.levelgen.placement.PlacementModifierType
import net.minecraft.world.level.levelgen.structure.StructureType
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.registries.DeferredRegister

/** Generated structures other than boss dungeons: Moon villages, abandoned asteroid bases, the Venus crashed probe. */
object Settlements : Feature {
    private val structures = DeferredRegister.create(Registries.STRUCTURE_TYPE, Foundation.ID)
    private val pieces = DeferredRegister.create(Registries.STRUCTURE_PIECE, Foundation.ID)
    private val features = DeferredRegister.create(Registries.FEATURE, Foundation.ID)
    private val blockEntities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Foundation.ID)
    private val menus = DeferredRegister.create(Registries.MENU, Foundation.ID)
    private val placements = DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, Foundation.ID)
    private val entities = DeferredRegister.create(Registries.ENTITY_TYPE, Foundation.ID)
    val PROBE_CHANCE = placements.register("crashed_probe_chance") { -> PlacementModifierType { CrashedProbeChance.CODEC } }
    internal val MOON_VILLAGE = structures.register("moon_village") { -> StructureType { MoonVillage.CODEC } }
    internal val ABANDONED_BASE = structures.register("abandoned_base") { -> StructureType { AbandonedBase.CODEC } }
    val PROBE_FEATURE = features.register("venus_crashed_probe", ::CrashedProbeFeature)
    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    val PROBE = blockEntities.register("crashed_probe") { ->
        BlockEntityType.Builder.of(::CrashedProbeBlockEntity, settlementBlock("venus_crashed_probe")).build(null)
    }
    val PROBE_MENU = menus.register("crashed_probe") { -> MenuType(::CrashedProbeMenu, FeatureFlags.VANILLA_SET) }
    internal val pieceTypes = mapOf<String, (PieceData) -> SettlementPiece>(
        "moon_start" to ::VillageStart, "moon_well" to { VillageWell(it) },
        "moon_house" to ::VillageHouse, "moon_wood_hut" to ::VillageWoodHut,
        "moon_field" to ::VillageField, "moon_field_2" to ::VillageField2,
        "moon_torch" to ::VillageTorch, "moon_path" to ::VillagePath, "moon_road" to { VillageRoad(it) },
        "base_start" to ::BaseStart, "base_deck" to { BaseDeck(it) }, "base_room" to ::BaseRoom,
        "base_hangar" to ::BaseHangar, "base_plate" to ::BasePlate, "base_linking" to ::BaseLinking,
    ).mapValues { (id, factory) -> pieces.register(id) { -> StructurePieceType { _, tag -> factory(PieceData.load(tag)) } } }

    override fun register(modBus: IEventBus) {
        structures.register(modBus)
        pieces.register(modBus)
        features.register(modBus)
        blockEntities.register(modBus)
        menus.register(modBus)
        placements.register(modBus)
        entities.register(modBus)
        if (FMLEnvironment.getDist().isClient) SettlementClient.register(modBus)
    }

    override val gameTests = listOf(SettlementTests::class.java)
}
