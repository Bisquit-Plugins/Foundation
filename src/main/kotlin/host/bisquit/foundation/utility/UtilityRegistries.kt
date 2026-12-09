package host.bisquit.foundation.utility

import host.bisquit.foundation.Foundation
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension
import net.neoforged.neoforge.registries.DeferredRegister

object UtilityRegistries {
    val entities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Foundation.ID)
    val menus = DeferredRegister.create(Registries.MENU, Foundation.ID)
    val ARC_LAMP = entity("arc_lamp", ::ArcLampBlockEntity)
    val CUBE_ARC_LAMP = entity("cube_arc_lamp", ::CubeArcLampBlockEntity)
    val EMERGENCY_POST = entity("emergency_post", ::EmergencyPostBlockEntity)
    val PLATFORM = entity("hydraulic_platform", ::PlatformBlockEntity)
    val DETECTOR = entity("concealed_detector", ::PlayerDetectorBlockEntity)
    val CRAFTING_TABLE = entity("magnetic_crafting_table", ::MagneticCraftingBlockEntity)
    val CRYOGENIC_CHAMBER = entity("cryogenic_chamber", ::CryogenicBlockEntity)
    val TELEMETRY = entity("telemetry_unit", ::TelemetryBlockEntity)
    val CRAFTING_MENU = menus.register("magnetic_crafting_table") { -> IMenuTypeExtension.create(MagneticCraftingMenu::fromNetwork) }

    @Suppress("TYPE_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    private fun <T : UtilityBlockEntity> entity(id: String, factory: (BlockPos, BlockState) -> T) = entities.register(id) { ->
        BlockEntityType.Builder.of(factory, BuiltInRegistries.BLOCK.getValue(Foundation.id(id))).build(null)
    }
}
