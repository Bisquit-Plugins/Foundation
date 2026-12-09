package host.bisquit.foundation.vehicle.client

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.QuadInstance
import host.bisquit.foundation.Foundation
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.renderer.texture.SpriteLoader
import net.minecraft.client.resources.model.ModelBaker
import net.minecraft.client.resources.model.ModelDebugName
import net.minecraft.client.resources.model.ResolvableModel
import net.minecraft.client.resources.model.geometry.BakedQuad
import net.minecraft.client.resources.model.sprite.Material
import net.minecraft.client.resources.model.sprite.MaterialBaker
import net.minecraft.client.resources.model.sprite.TextureSlots
import net.minecraft.util.context.ContextMap
import net.neoforged.neoforge.client.event.ModelEvent
import net.neoforged.neoforge.client.model.NeoForgeModelProperties
import net.neoforged.neoforge.client.model.obj.ObjGeometry
import net.neoforged.neoforge.client.model.obj.ObjLoader
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey
import net.neoforged.neoforge.client.model.standalone.UnbakedStandaloneModel
import net.neoforged.neoforge.client.textures.UnitTextureAtlasSprite
import java.util.concurrent.CompletableFuture

/**
 * OBJ models drawn group by group with their own texture, `textures/model/<model>.png` unless the buggy says otherwise.
 * Each model is baked on resource reload as a standalone model, one quad list per group, with UVs spanning the whole
 * texture instead of an atlas sprite.
 */
internal object VehicleObjModels {
    /** Every model drawn here: the ground vehicles, world/travel's landers and both looks of each rocket tier. */
    private val names = listOf("buggy", "mars_rover") + (1..6).map { "lander_t$it" } +
        (1..6).flatMap { listOf("rocket_tier_$it", "rocket_tier_${it}_cargo") }

    private val keys = names.associateWith { StandaloneModelKey<Map<String, List<BakedQuad>>> { "foundation:vehicle/$it" } }

    fun register(event: ModelEvent.RegisterStandalone) = keys.forEach { (name, key) -> event.register(key, Unbaked(name)) }

    private fun parts(model: String): Map<String, List<BakedQuad>> =
        keys[model]?.let { Minecraft.getInstance().modelManager.getStandaloneModel(it) }.orEmpty()

    /** The group names of [model], none before models have loaded. */
    fun groups(model: String): Set<String> = parts(model).keys

    fun draw(model: String, group: String, pose: PoseStack, collector: SubmitNodeCollector, light: Int, translucent: Boolean = false) {
        val quads = parts(model)[group] ?: return
        val texture = Foundation.id("textures/model/${when {
            model != "buggy" -> model
            group.startsWith("Wheel_") -> "buggy_wheels"
            group.startsWith("Cargo") -> "buggy_storage"
            else -> "buggy_main"
        }}.png")
        val renderType = if (translucent) RenderTypes.entityTranslucent(texture) else RenderTypes.entityCutout(texture)
        collector.submitCustomGeometry(pose, renderType) { matrix, buffer ->
            val instance = QuadInstance().apply {
                setColor(-1)
                setLightCoords(light)
                setOverlayCoords(OverlayTexture.NO_OVERLAY)
            }
            for (quad in quads) buffer.putBakedQuad(matrix, quad, instance)
        }
    }

    private class Unbaked(private val name: String) : UnbakedStandaloneModel<Map<String, List<BakedQuad>>> {
        override fun resolveDependencies(resolver: ResolvableModel.Resolver) {}

        override fun bake(baker: ModelBaker, debugName: ModelDebugName): Map<String, List<BakedQuad>> {
            val geometry = ObjLoader.INSTANCE.loadGeometry(ObjGeometry.Settings(Foundation.id("models/obj/$name.obj"), false, true, true, false, null))
            val groups = geometry.configurableComponentNames
            val unit = object : ModelBaker by baker {
                override fun materials() = UnitMaterials
            }
            return groups.associateWith { group ->
                val visible = ContextMap.builder().set(NeoForgeModelProperties.PART_VISIBILITY, groups.associateWith { it == group }).build()
                geometry.bake(TextureSlots.EMPTY, unit, BlockModelRotation.IDENTITY, debugName, visible).all
            }
        }
    }

    /** Every texture of an OBJ group resolves to the unit sprite, since the group is drawn with its own texture. */
    private object UnitMaterials : MaterialBaker(UNIT_ATLAS, UNIT_ATLAS) {
        private val unit = Material.Baked(UnitTextureAtlasSprite.INSTANCE, false)

        override fun resolveSlot(slots: TextureSlots, id: String, name: ModelDebugName) = unit
    }

    private val UNIT_ATLAS = SpriteLoader.Preparations(1, 1, 0, UnitTextureAtlasSprite.INSTANCE, emptyMap(), CompletableFuture.completedFuture<Void>(null))
}
