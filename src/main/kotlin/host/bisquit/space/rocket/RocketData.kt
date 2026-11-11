package host.bisquit.space.rocket

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import host.bisquit.space.BisquitSpace
import net.minecraft.data.CachedOutput
import net.minecraft.data.DataProvider
import net.minecraft.data.PackOutput
import net.neoforged.neoforge.data.event.GatherDataEvent
import java.util.concurrent.CompletableFuture

/** Rocket models for the entity renderer, launch particle definitions and the crash damage type. */
object RocketData {
    val tier3Light = BisquitSpace.id("rocket/tier3_light")
    /** The standalone model the renderer draws for [model]. */
    fun modelId(model: RocketModel) = BisquitSpace.id("rocket/${model.obj}")

    fun gather(event: GatherDataEvent) {
        val output = event.generator.packOutput
        event.generator.addProvider(event.includeClient(), Provider("Rocket models and particles") { cache ->
            val models = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "models")
            val particles = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "particles")
            (RocketTier.entries.map { it.model }.distinct().map { it to modelId(it) } + (RocketTier.TIER_3.model to tier3Light)).map { (model, id) ->
                DataProvider.saveStable(cache, JsonObject().apply {
                    addProperty("loader", "neoforge:obj")
                    addProperty("model", "bisquitspace:models/obj/${model.obj}.obj")
                    addProperty("flip_v", true)
                    addProperty("automatic_culling", false)
                    if (model == RocketTier.TIER_3.model) add("visibility", JsonObject().apply {
                        addProperty("Cube", id == tier3Light)
                        if (id == tier3Light) listOf("NoseCone", "Boosters", "Rocket").forEach { addProperty(it, false) }
                    })
                }, models.json(id))
            } + RocketFeature.particleNames.map { name ->
                val textures = JsonArray().apply { (0..7).forEach { add("minecraft:generic_$it") } }
                DataProvider.saveStable(cache, JsonObject().apply { add("textures", textures) }, particles.json(BisquitSpace.id(name)))
            }
        })
        event.generator.addProvider(event.includeServer(), Provider("Rocket crash damage type") { cache ->
            val types = output.createPathProvider(PackOutput.Target.DATA_PACK, "damage_type")
            listOf(DataProvider.saveStable(cache, JsonObject().apply {
                addProperty("message_id", "spaceship_crash")
                addProperty("scaling", "never")
                addProperty("exhaustion", 0f)
            }, types.json(RocketEntity.CRASH.location())))
        })
    }

    private class Provider(private val title: String, private val write: (CachedOutput) -> List<CompletableFuture<*>>) : DataProvider {
        override fun run(cache: CachedOutput): CompletableFuture<*> = CompletableFuture.allOf(*write(cache).toTypedArray())
        override fun getName() = title
    }
}
