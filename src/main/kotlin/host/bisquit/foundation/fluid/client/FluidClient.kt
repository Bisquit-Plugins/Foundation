package host.bisquit.foundation.fluid.client

import com.mojang.serialization.MapCodec
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.fluid.CanisterItem
import host.bisquit.foundation.fluid.SpaceFluids
import net.minecraft.client.Camera
import net.minecraft.client.Minecraft
import net.minecraft.client.core.registries.ClientRegistries
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.GameRenderer
import net.minecraft.client.renderer.block.FluidModel
import net.minecraft.client.renderer.fog.FogData
import net.minecraft.client.renderer.fog.environment.FogEnvironment
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty
import net.minecraft.client.renderer.texture.TextureAtlasSprite
import net.minecraft.client.resources.model.sprite.Material
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.ItemOwner
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.ItemStack
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.RegisterEvent
import net.neoforged.neoforge.fluids.FluidStack
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent
import net.neoforged.neoforge.client.extensions.common.IClientFluidExtensions
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent
import org.joml.Vector4f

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
        bus.addListener(::models)
        bus.addListener { event: RegisterEvent ->
            event.register(ClientRegistries.RANGE_SELECT_ITEM_MODEL_PROPERTY_TYPE, Foundation.id("fill")) { CanisterFill.CODEC }
        }
    }

    /** Whether [camera] is inside a liquid with its own fog, which then replaces the sky's fog and the sky itself. */
    fun submerged(camera: Camera): Boolean {
        val level = Minecraft.getInstance().level ?: return false
        val pos = camera.blockPosition()
        val state = level.getFluidState(pos)
        return camera.position().y < pos.y + state.getHeight(level, pos) && fogs.keys.any { it.source.get() == state.type }
    }

    /** The still sprite of [fluid] and its ARGB tint, as the fluid's model shows it in the world. */
    fun still(fluid: FluidStack): Pair<TextureAtlasSprite, Int> {
        val model = Minecraft.getInstance().modelManager.fluidStateModelSet.get(fluid.fluid.defaultFluidState())
        return model.stillMaterial().sprite() to (model.fluidTintSource()?.colorAsStack(fluid) ?: -1)
    }

    /** Every fluid shows its own textures, always translucent, untinted. */
    private fun models(event: RegisterFluidModelsEvent) {
        SpaceFluids.all.forEach { fluid ->
            event.register(fluid.source, FluidModel.Unbaked(Material(Foundation.id(fluid.still), true), Material(Foundation.id(fluid.flowingTexture), true),
                null, null, null))
        }
    }

    private fun extensions(event: RegisterClientExtensionsEvent) {
        fogs.forEach { (fluid, fog) ->
            event.registerFluid(object : IClientFluidExtensions {
                override fun modifyFogColor(camera: Camera, partialTick: Float, level: ClientLevel, renderDistance: Int, darkenWorldAmount: Float,
                    fluidFogColor: Vector4f) {
                    fluidFogColor.set((fog.color shr 16 and 255) / 255f, (fog.color shr 8 and 255) / 255f, (fog.color and 255) / 255f, fluidFogColor.w)
                }

                override fun modifyFogRender(camera: Camera, environment: FogEnvironment?, renderDistance: Float, partialTick: Float, fogData: FogData) {
                    val entity = camera.entity()
                    val vision = if (entity is LivingEntity && entity.hasEffect(MobEffects.NIGHT_VISION))
                        GameRenderer.nightVisionScale(entity, partialTick) else 0f
                    fogData.environmentalStart = 0f
                    fogData.environmentalEnd = fog.distance * (1f + 2f * vision)
                    fogData.skyEnd = fogData.environmentalEnd
                    fogData.cloudEnd = fogData.environmentalEnd
                }
            }, fluid.source.get())
        }
    }

    /** How full a canister is, from 0 to 1, for its item model's `range_dispatch` as `foundation:fill`. */
    private object CanisterFill : RangeSelectItemModelProperty {
        val CODEC: MapCodec<CanisterFill> = MapCodec.unit(this)

        override fun get(stack: ItemStack, level: ClientLevel?, owner: ItemOwner?, seed: Int) = CanisterItem.fillFraction(stack)
        override fun type() = CODEC
    }
}
