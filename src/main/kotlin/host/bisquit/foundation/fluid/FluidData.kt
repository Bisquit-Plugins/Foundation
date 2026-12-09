package host.bisquit.foundation.fluid

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import host.bisquit.foundation.Foundation
import net.minecraft.SharedConstants
import net.minecraft.data.CachedOutput
import net.minecraft.data.DataProvider
import net.minecraft.data.PackOutput
import net.minecraft.network.chat.Component
import net.minecraft.server.packs.PackType
import net.minecraft.server.packs.repository.Pack
import net.minecraft.server.packs.repository.PackSource
import net.neoforged.neoforge.data.event.GatherDataEvent
import net.neoforged.neoforge.event.AddPackFindersEvent
import java.util.concurrent.CompletableFuture

object FluidData {
    fun packs(event: AddPackFindersEvent) {
        event.addPackFinders(Foundation.id("resourcepacks/fluids"), PackType.CLIENT_RESOURCES,
            Component.literal("Foundation fluids"), PackSource.BUILT_IN, true, Pack.Position.TOP)
    }

    fun gather(event: GatherDataEvent.Client) {
        event.createProvider(::BucketModels)
        event.createProvider(::FluidAtlas)
        event.createProvider(::AcidDamageType)
    }

    /** The client items of the buckets registered here: NeoForge's fluid container model, a bucket showing its fluid. */
    private class BucketModels(output: PackOutput) : DataProvider {
        private val items = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "items")

        override fun run(cache: CachedOutput): CompletableFuture<*> {
            val tasks = SpaceFluids.all.filter { it.bucket != null }.map { fluid ->
                val model = JsonObject().apply {
                    addProperty("type", "neoforge:fluid_container")
                    add("textures", JsonObject().apply {
                        addProperty("base", "minecraft:item/bucket")
                        addProperty("fluid", "neoforge:item/mask/bucket_fluid")
                    })
                    addProperty("fluid", "foundation:${fluid.id}")
                }
                DataProvider.saveStable(cache, JsonObject().apply { add("model", model) }, items.json(Foundation.id(requireNotNull(fluid.bucketId))))
            }
            return CompletableFuture.allOf(*tasks.toTypedArray())
        }

        override fun getName() = "Fluid bucket items"
    }

    /** Extends the shared block atlas through an additive built-in pack. */
    private class FluidAtlas(output: PackOutput) : DataProvider {
        private val root = output.outputFolder.resolve("resourcepacks/fluids")

        override fun run(cache: CachedOutput): CompletableFuture<*> {
            val sources = JsonArray()
            SpaceFluids.all.flatMap { listOf(it.still, it.flowingTexture) }.distinct().forEach { texture ->
                sources.add(JsonObject().apply {
                    addProperty("type", "minecraft:single")
                    addProperty("resource", "foundation:$texture")
                })
            }
            val atlas = JsonObject().apply { add("sources", sources) }
            val metadata = JsonObject().apply {
                val format = SharedConstants.getCurrentVersion().packVersion(PackType.CLIENT_RESOURCES)
                add("pack", JsonObject().apply {
                    addProperty("description", "Foundation fluid textures")
                    add("min_format", JsonArray().apply { add(format.major); add(format.minor) })
                    add("max_format", JsonArray().apply { add(format.major); add(format.minor) })
                })
            }
            return CompletableFuture.allOf(
                DataProvider.saveStable(cache, atlas, root.resolve("assets/minecraft/atlases/blocks.json")),
                DataProvider.saveStable(cache, metadata, root.resolve("pack.mcmeta")),
            )
        }

        override fun getName() = "Fluid atlas textures"
    }

    private class AcidDamageType(output: PackOutput) : DataProvider {
        private val types = output.createPathProvider(PackOutput.Target.DATA_PACK, "damage_type")

        override fun run(cache: CachedOutput): CompletableFuture<*> {
            val type = JsonObject().apply {
                addProperty("message_id", "sulphuric_acid")
                addProperty("scaling", "never")
                addProperty("exhaustion", 0.1f)
            }
            return DataProvider.saveStable(cache, type, types.json(SpaceLiquidBlock.ACID_DAMAGE.identifier()))
        }

        override fun getName() = "Sulphuric acid damage type"
    }
}
