package host.bisquit.foundation.fluid.client

import com.mojang.blaze3d.shaders.FogShape
import com.mojang.blaze3d.systems.RenderSystem
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.fluid.SpaceFluids
import net.minecraft.client.Camera
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.FogRenderer
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.client.renderer.ItemBlockRenderTypes
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.item.ItemProperties
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.LivingEntity
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent
import org.joml.Vector3f

object FluidClient {
    /** The view from inside a liquid: its texture's average [color], closing in fully [distance] blocks away. */
    private class Fog(val color: Int, val distance: Float)

    private val fogs = mapOf(
        SpaceFluids.OIL to Fog(0x020202, 3f),
        SpaceFluids.BACTERIAL_SLUDGE to Fog(0x073F0A, 4f),
        SpaceFluids.FUEL to Fog(0x807B13, 5f),
        SpaceFluids.SULPHURIC_ACID to Fog(0x6DF42E, 6f),
        SpaceFluids.LIQUID_ETHANE_METHANE to Fog(0x310A00, 6f),
        SpaceFluids.HELIUM_HYDROGEN to Fog(0xFFA59C, 10f),
        SpaceFluids.HELIUM_3 to Fog(0xAFAFAF, 16f),
        SpaceFluids.ETHANE to Fog(0xBAE5F1, 16f),
    )

    fun register(bus: IEventBus) {
        bus.addListener(::extensions)
        bus.addListener(::setup)
    }

    /** Whether [camera] is inside a liquid with its own fog, which then replaces the sky's fog and the sky itself. */
    fun submerged(camera: Camera): Boolean {
        val level = Minecraft.getInstance().level ?: return false
        val pos = camera.blockPosition
        val state = level.getFluidState(pos)
        return camera.position.y < pos.y + state.getHeight(level, pos) && fogs.keys.any { it.type.get() == state.fluidType }
    }

    private fun extensions(event: RegisterClientExtensionsEvent) {
        SpaceFluids.all.forEach { fluid ->
            val fog = fogs[fluid]
            val still = Foundation.id(fluid.still)
            val flowing = Foundation.id(fluid.flowingTexture)
            event.registerFluidType(object : IClientFluidTypeExtensions {
                override fun getStillTexture() = still
                override fun getFlowingTexture() = flowing
                override fun getTintColor() = -1

                override fun modifyFogColor(camera: Camera, partialTick: Float, level: ClientLevel, renderDistance: Int, darkenWorldAmount: Float,
                    fluidFogColor: Vector3f) =
                    fog?.run { Vector3f((color shr 16 and 255) / 255f, (color shr 8 and 255) / 255f, (color and 255) / 255f) } ?: fluidFogColor

                override fun modifyFogRender(camera: Camera, mode: FogRenderer.FogMode, renderDistance: Float, partialTick: Float,
                    nearDistance: Float, farDistance: Float, shape: FogShape) {
                    val distance = fog?.distance ?: return
                    val entity = camera.entity
                    val vision = if (entity is LivingEntity && entity.hasEffect(MobEffects.NIGHT_VISION))
                        GameRenderer.getNightVisionScale(entity, partialTick) else 0f
                    RenderSystem.setShaderFogStart(0f)
                    RenderSystem.setShaderFogEnd(distance * (1f + 2f * vision))
                    RenderSystem.setShaderFogShape(FogShape.SPHERE)
                }
            }, fluid.type.get())
        }
    }

    private fun setup(event: FMLClientSetupEvent) {
        event.enqueueWork {
            SpaceFluids.all.forEach { fluid ->
                ItemBlockRenderTypes.setRenderLayer(fluid.source.get(), RenderType.translucent())
                ItemBlockRenderTypes.setRenderLayer(fluid.flowing.get(), RenderType.translucent())
                fluid.canisterId?.let { id ->
                    ItemProperties.register(BuiltInRegistries.ITEM.getValue(Foundation.id(id)), Foundation.id("fill")) { stack, _, _,
                        _ -> CanisterItem.fillFraction(stack) }
                }
            }
        }
    }
}
