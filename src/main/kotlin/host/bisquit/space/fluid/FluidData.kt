package host.bisquit.space.fluid

import com.google.gson.JsonObject
import com.google.gson.JsonArray
import host.bisquit.space.BisquitSpace
import net.minecraft.data.CachedOutput
import net.minecraft.data.DataProvider
import net.minecraft.data.PackOutput
import net.minecraft.SharedConstants
import net.minecraft.network.chat.Component
import net.minecraft.server.packs.PackType
import net.minecraft.server.packs.repository.Pack
import net.minecraft.server.packs.repository.PackSource
import net.neoforged.neoforge.event.AddPackFindersEvent
import net.neoforged.neoforge.data.event.GatherDataEvent
import java.util.concurrent.CompletableFuture

/** Models for the buckets that used Forge's universal bucket in 1.12. */
object FluidData {
    fun packs(event: AddPackFindersEvent) {
        event.addPackFinders(BisquitSpace.id("resourcepacks/fluids"), PackType.CLIENT_RESOURCES,
            Component.literal("Bisquit Space fluids"), PackSource.BUILT_IN, true, Pack.Position.TOP)
    }

    fun gather(event: GatherDataEvent) {
        event.generator.addProvider(event.includeClient(), BucketModels(event.generator.packOutput))
        event.generator.addProvider(event.includeClient(), FluidAtlas(event.generator.packOutput))
        event.generator.addProvider(event.includeServer(), AcidDamageType(event.generator.packOutput))
    }

    private class BucketModels(output: PackOutput) : DataProvider {
        private val models = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "models/item")

        override fun run(cache: CachedOutput): CompletableFuture<*> {
            val tasks = SpaceFluids.all.filter { it.bucket != null }.map { fluid ->
                val model = JsonObject().apply {
                    addProperty("parent", "neoforge:item/bucket")
                    addProperty("loader", "neoforge:fluid_container")
                    addProperty("fluid", "bisquitspace:${fluid.id}")
                }
                DataProvider.saveStable(cache, model, models.json(BisquitSpace.id(requireNotNull(fluid.bucketId))))
            }
            return CompletableFuture.allOf(*tasks.toTypedArray())
        }

        override fun getName() = "Fluid bucket models"
    }

    /** Extends the shared block atlas through an additive built-in pack. */
    private class FluidAtlas(output: PackOutput) : DataProvider {
        private val root = output.outputFolder.resolve("resourcepacks/fluids")

        override fun run(cache: CachedOutput): CompletableFuture<*> {
            val sources = JsonArray()
            SpaceFluids.all.flatMap { listOf(it.still, it.flowingTexture) }.distinct().forEach { texture ->
                sources.add(JsonObject().apply {
                    addProperty("type", "minecraft:single")
                    addProperty("resource", "bisquitspace:$texture")
                })
            }
            val atlas = JsonObject().apply { add("sources", sources) }
            val metadata = JsonObject().apply {
                add("pack", JsonObject().apply {
                    addProperty("description", "Bisquit Space fluid textures")
                    addProperty("pack_format", SharedConstants.getCurrentVersion().getPackVersion(PackType.CLIENT_RESOURCES))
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
            return DataProvider.saveStable(cache, type, types.json(SpaceLiquidBlock.ACID_DAMAGE.location()))
        }

        override fun getName() = "Sulphuric acid damage type"
    }
}
