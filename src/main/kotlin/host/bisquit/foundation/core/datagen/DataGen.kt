package host.bisquit.foundation.core.datagen

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.Modules
import host.bisquit.foundation.core.registry.Drops
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import net.minecraft.advancements.Advancement
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators
import net.minecraft.client.data.models.ItemModelOutput
import net.minecraft.client.data.models.ModelProvider
import net.minecraft.client.data.models.model.ItemModelUtils
import net.minecraft.client.renderer.item.ClientItem
import net.minecraft.client.renderer.item.ItemModel
import net.minecraft.core.Holder
import net.minecraft.core.HolderLookup
import net.minecraft.core.registries.Registries
import net.minecraft.data.CachedOutput
import net.minecraft.data.DataProvider
import net.minecraft.data.PackOutput
import net.minecraft.data.loot.BlockLootSubProvider
import net.minecraft.data.loot.LootTableProvider
import net.minecraft.data.loot.LootTableSubProvider
import net.minecraft.data.recipes.RecipeProvider
import net.minecraft.data.tags.EntityTypeTagsProvider
import net.minecraft.data.worldgen.BootstrapContext
import net.minecraft.resources.ResourceKey
import net.minecraft.world.flag.FeatureFlags
import net.minecraft.world.item.Item
import net.minecraft.world.item.crafting.Recipe
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.storage.loot.entries.LootItem
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.common.data.BlockTagsProvider
import net.neoforged.neoforge.common.data.ItemTagsProvider
import net.neoforged.neoforge.data.event.GatherDataEvent
import net.neoforged.neoforge.data.event.GatherDataRegistryEntriesEvent
import java.nio.file.Files
import net.minecraft.server.packs.PackType
import net.minecraft.server.packs.resources.ResourceManager
import java.util.concurrent.CompletableFuture
import java.util.stream.Stream

/** Wires every module's entries and hooks into the vanilla data generators. Run with `tools/gradle.sh runData`. */
object DataGen {
    /** The hand-written client resources, for generators that build on or defer to hand-written files. */
    lateinit var existing: ResourceManager
        private set

    fun register(modBus: IEventBus) {
        modBus.addListener(::gather)
        modBus.addListener { event: GatherDataRegistryEntriesEvent ->
            event.gatherFor(Foundation.ID)
                .lootTable(LootTableProvider.SubProviderEntry(::BlockLoot, LootContextParamSets.BLOCK))
                .recipe(::Recipes)
        }
    }

    private fun gather(event: GatherDataEvent.Client) {
        existing = event.getResourceManager(PackType.CLIENT_RESOURCES)
        event.createBlockAndItemTags(::BlockTags) { output, lookup, _ -> ItemTags(output, lookup) }
        event.createProvider(::EntityTags)
        event.createProvider(::Models)
        event.createProvider(::ContentReport)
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

    private class BlockTags(output: PackOutput, lookup: CompletableFuture<HolderLookup.Provider>) :
        BlockTagsProvider(output, lookup, Foundation.ID) {
        override fun addTags(provider: HolderLookup.Provider) {
            Modules.all.flatMap { it.blocks }.forEach { entry -> entry.tags.forEach { tag(it).add(ResourceKey.create(Registries.BLOCK, entry.id)) } }
            ExtraTags.blocks.forEach { (key, ids) -> ids.forEach { tag(key).add(ResourceKey.create(Registries.BLOCK, it)) } }
        }
    }

    private class ItemTags(output: PackOutput, lookup: CompletableFuture<HolderLookup.Provider>) :
        ItemTagsProvider(output, lookup, Foundation.ID) {
        override fun addTags(provider: HolderLookup.Provider) {
            Modules.all.forEach { module ->
                module.blocks.forEach { entry -> if (entry.item != null) entry.itemTags.forEach { tag(it).add(ResourceKey.create(Registries.ITEM, entry.id)) } }
                module.items.forEach { entry -> entry.tags.forEach { tag(it).add(ResourceKey.create(Registries.ITEM, entry.id)) } }
            }
            ExtraTags.items.forEach { (key, ids) -> ids.forEach { tag(key).add(ResourceKey.create(Registries.ITEM, it)) } }
        }
    }

    private class EntityTags(output: PackOutput, lookup: CompletableFuture<HolderLookup.Provider>) :
        EntityTypeTagsProvider(output, lookup, Foundation.ID) {
        override fun addTags(provider: HolderLookup.Provider) {
            ExtraTags.entities.forEach { (key, ids) -> ids.forEach { tag(key).add(ResourceKey.create(Registries.ENTITY_TYPE, it)) } }
        }
    }

    private class BlockLoot(context: LootTableSubProvider.Context) : BlockLootSubProvider(emptySet<Item>(), FeatureFlags.REGISTRY.allFlags(), context) {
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
                is Drops.WithLookup -> add(block, drops.table(block, output))
                is Drops.Ore -> add(block, ore(block, drops))
            }
        }

        private fun ore(block: Block, drops: Drops.Ore) = createSilkTouchDispatchTable(
            block,
            applyExplosionDecay(
                block,
                LootItem.lootTableItem(drops.item.get())
                    .apply(SetItemCountFunction.setCount(ContextIntProviders.between(drops.min, drops.max)))
                    .apply(ApplyBonusCount.addOreBonusCount(enchantments.getOrThrow(Enchantments.FORTUNE))),
            ),
        )
    }

    private class Recipes(recipes: BootstrapContext<Recipe<*>>, advancements: BootstrapContext<Advancement>) :
        RecipeProvider(recipes, advancements, Foundation.ID) {
        override fun buildRecipes() = Modules.all.forEach { it.recipes(output) }
    }

    /**
     * Block states and models from the modules' [host.bisquit.foundation.core.registry.ContentModule.models] hooks.
     * Every item a module does not describe, and that has no hand-written `items/<id>.json`, gets a client item
     * showing the model `item/<id>`.
     */
    private class Models(output: PackOutput) : ModelProvider(output, Foundation.ID) {

        override fun registerModels(blockModels: BlockModelGenerators, itemModels: ItemModelGenerators) {
            val described = mutableSetOf<Item>()
            val output = object : ItemModelOutput by itemModels.itemModelOutput {
                override fun accept(item: Item, model: ItemModel.Unbaked, properties: ClientItem.Properties) {
                    described += item
                    itemModels.itemModelOutput.accept(item, model, properties)
                }
            }
            val blocks = BlockModelGenerators(blockModels.blockStateOutput, output, blockModels.modelOutput)
            Modules.all.forEach { it.models(blocks, ItemModelGenerators(output, itemModels.modelOutput)) }
            Modules.all.flatMap { module -> module.items.map { it.holder } + module.blocks.mapNotNull { it.item } }
                .filter { it.get() !in described && existing.getResource(Foundation.id("items/${it.id.path}.json")).isEmpty }
                .forEach { itemModels.itemModelOutput.accept(it.get(), ItemModelUtils.plainModel(Foundation.id("item/${it.id.path}"))) }
        }

        override fun getKnownBlocks(): Stream<out Holder<Block>> = Stream.empty()
        override fun getKnownItems(): Stream<out Holder<Item>> = Stream.empty()
    }
}
