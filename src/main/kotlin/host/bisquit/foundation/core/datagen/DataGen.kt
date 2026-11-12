package host.bisquit.foundation.core.datagen

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.Modules
import host.bisquit.foundation.core.registry.Drops
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.Registries
import net.minecraft.data.CachedOutput
import net.minecraft.data.DataProvider
import net.minecraft.data.PackOutput
import net.minecraft.data.loot.BlockLootSubProvider
import net.minecraft.data.loot.LootTableProvider
import net.minecraft.data.recipes.RecipeOutput
import net.minecraft.data.recipes.RecipeProvider
import net.minecraft.data.tags.EntityTypeTagsProvider
import net.minecraft.data.tags.ItemTagsProvider
import net.minecraft.resources.ResourceKey
import net.minecraft.tags.TagKey
import net.minecraft.world.flag.FeatureFlags
import net.minecraft.world.item.Item
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.storage.loot.entries.LootItem
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator
import net.neoforged.neoforge.client.model.generators.BlockStateProvider
import net.neoforged.neoforge.client.model.generators.ItemModelProvider
import net.neoforged.neoforge.common.data.BlockTagsProvider
import net.neoforged.neoforge.common.data.ExistingFileHelper
import net.neoforged.neoforge.data.event.GatherDataEvent
import java.nio.file.Files
import java.util.concurrent.CompletableFuture

/** Wires every module's entries and hooks into the vanilla data generators. Run with `tools/gradle.sh runData`. */
object DataGen {
    fun gather(event: GatherDataEvent) {
        val output = event.generator.packOutput
        val lookup = event.lookupProvider
        val files = event.existingFileHelper

        val blockTags = event.generator.addProvider(event.includeServer(), BlockTags(output, lookup, files))
        event.generator.addProvider(event.includeServer(), ItemTags(output, lookup, blockTags.contentsGetter(), files))
        event.generator.addProvider(
            event.includeServer(),
            LootTableProvider(output, emptySet(), listOf(LootTableProvider.SubProviderEntry(::BlockLoot, LootContextParamSets.BLOCK)), lookup),
        )
        event.generator.addProvider(event.includeServer(), EntityTags(output, lookup, files))
        event.generator.addProvider(event.includeServer(), Recipes(output, lookup))
        event.generator.addProvider(event.includeClient(), BlockStates(output, files))
        event.generator.addProvider(event.includeClient(), ItemModels(output, files))
        event.generator.addProvider(true, ContentReport(output))
    }

    /** Lists every registered block and item per module in src/generated/content-report.json, for tools/validate_assets.py. */
    private class ContentReport(private val output: PackOutput) : DataProvider {
        override fun run(cache: CachedOutput): CompletableFuture<*> {
            val report = JsonObject()
            Modules.all.forEach { module ->
                val blocks = JsonArray()
                module.blocks.forEach { entry ->
                    blocks.add(JsonObject().apply {
                        addProperty("id", entry.id.path)
                        addProperty("item", entry.item != null)
                        addProperty("loot", entry.drops != Drops.Nothing)
                    })
                }
                val items = JsonArray()
                module.items.forEach { items.add(it.id.path) }
                report.add(module.name, JsonObject().apply { add("blocks", blocks); add("items", items) })
            }
            Files.writeString(output.outputFolder.resolveSibling("content-report.json"), GsonBuilder().setPrettyPrinting().create().toJson(report))
            return CompletableFuture.completedFuture(null)
        }

        override fun getName() = "Content report"
    }

    private class BlockTags(output: PackOutput, lookup: CompletableFuture<HolderLookup.Provider>, files: ExistingFileHelper) :
        BlockTagsProvider(output, lookup, Foundation.ID, files) {
        override fun addTags(provider: HolderLookup.Provider) {
            Modules.all.flatMap { it.blocks }.forEach { entry -> entry.tags.forEach { tag(it).add(entry.get()) } }
            ExtraTags.blocks.forEach { (key, ids) -> ids.forEach { tag(key).add(ResourceKey.create(Registries.BLOCK, it)) } }
        }
    }

    private class ItemTags(
        output: PackOutput,
        lookup: CompletableFuture<HolderLookup.Provider>,
        blockTags: CompletableFuture<TagLookup<Block>>,
        files: ExistingFileHelper,
    ) : ItemTagsProvider(output, lookup, blockTags, Foundation.ID, files) {
        override fun addTags(provider: HolderLookup.Provider) {
            val tagged: List<Pair<Item, List<TagKey<Item>>>> = Modules.all.flatMap { module ->
                module.blocks.filter { it.item != null }.map { it.asItem() to it.itemTags } + module.items.map { it.get() to it.tags }
            }
            tagged.forEach { (item, tags) -> tags.forEach { tag(it).add(item) } }
            ExtraTags.items.forEach { (key, ids) -> ids.forEach { tag(key).add(ResourceKey.create(Registries.ITEM, it)) } }
        }
    }

    private class EntityTags(output: PackOutput, lookup: CompletableFuture<HolderLookup.Provider>, files: ExistingFileHelper) :
        EntityTypeTagsProvider(output, lookup, Foundation.ID, files) {
        override fun addTags(provider: HolderLookup.Provider) {
            ExtraTags.entities.forEach { (key, ids) -> ids.forEach { tag(key).add(ResourceKey.create(Registries.ENTITY_TYPE, it)) } }
        }
    }

    private class BlockLoot(private val lookup: HolderLookup.Provider) : BlockLootSubProvider(emptySet<Item>(), FeatureFlags.REGISTRY.allFlags(), lookup) {
        private val entries = Modules.all.flatMap { it.blocks }.filter { it.drops != Drops.Nothing }

        override fun getKnownBlocks(): Iterable<Block> = entries.map { it.get() }

        override fun generate() = entries.forEach { entry ->
            val block = entry.get()
            when (val drops = entry.drops) {
                Drops.Self -> dropSelf(block)
                Drops.Nothing -> Unit
                is Drops.Other -> dropOther(block, drops.item.get())
                Drops.SilkTouchOnly -> dropWhenSilkTouch(block)
                is Drops.Custom -> add(block, drops.table(block))
                is Drops.WithLookup -> add(block, drops.table(block, lookup))
                is Drops.Ore -> add(block, ore(block, drops))
            }
        }

        private fun ore(block: Block, drops: Drops.Ore) = createSilkTouchDispatchTable(
            block,
            applyExplosionDecay(
                block,
                LootItem.lootTableItem(drops.item.get())
                    .apply(SetItemCountFunction.setCount(UniformGenerator.between(drops.min, drops.max)))
                    .apply(ApplyBonusCount.addOreBonusCount(lookup.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE))),
            ),
        )
    }

    private class Recipes(output: PackOutput, lookup: CompletableFuture<HolderLookup.Provider>) : RecipeProvider(output, lookup) {
        override fun buildRecipes(output: RecipeOutput) = Modules.all.forEach { it.recipes(output) }
    }

    private class BlockStates(output: PackOutput, files: ExistingFileHelper) : BlockStateProvider(output, Foundation.ID, files) {
        override fun registerStatesAndModels() = Modules.all.forEach { it.blockStates(this) }
    }

    private class ItemModels(output: PackOutput, files: ExistingFileHelper) : ItemModelProvider(output, Foundation.ID, files) {
        override fun registerModels() = Modules.all.forEach { it.itemModels(this) }
    }
}
