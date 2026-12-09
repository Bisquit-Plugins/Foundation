package host.bisquit.foundation.rocket

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import host.bisquit.foundation.Foundation
import net.minecraft.data.CachedOutput
import net.minecraft.data.DataProvider
import net.minecraft.data.PackOutput
import net.neoforged.neoforge.data.event.GatherDataEvent
import java.util.concurrent.CompletableFuture

/** Launch particle definitions and the crash damage type. */
object RocketData {
    fun gather(event: GatherDataEvent.Client) {
        event.createProvider { output ->
            Provider("Rocket particles") { cache ->
                val particles = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "particles")
                RocketFeature.particleNames.map { name ->
                    val textures = JsonArray().apply { (0..7).forEach { add("minecraft:generic_$it") } }
                    DataProvider.saveStable(cache, JsonObject().apply { add("textures", textures) }, particles.json(Foundation.id(name)))
                }
            }
        }
        event.createProvider { output ->
            Provider("Rocket crash damage type") { cache ->
                val types = output.createPathProvider(PackOutput.Target.DATA_PACK, "damage_type")
                listOf(DataProvider.saveStable(cache, JsonObject().apply {
                    addProperty("message_id", "spaceship_crash")
                    addProperty("scaling", "never")
                    addProperty("exhaustion", 0f)
                }, types.json(RocketEntity.CRASH.identifier())))
            }
        }
    }

    private class Provider(private val title: String, private val write: (CachedOutput) -> List<CompletableFuture<*>>) : DataProvider {
        override fun run(cache: CachedOutput): CompletableFuture<*> = CompletableFuture.allOf(*write(cache).toTypedArray())
        override fun getName() = title
    }
}
