package host.bisquit.foundation.content.gs.blocks

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.decorationLadder
import host.bisquit.foundation.content.core.blocks.decorationShapes
import host.bisquit.foundation.content.core.blocks.ladder
import host.bisquit.foundation.content.core.blocks.ladderOf
import host.bisquit.foundation.content.core.blocks.mineralDrop
import host.bisquit.foundation.content.core.blocks.shapeId
import host.bisquit.foundation.content.core.blocks.slab
import host.bisquit.foundation.content.core.blocks.slabOf
import host.bisquit.foundation.content.core.blocks.stairs
import host.bisquit.foundation.content.core.blocks.stairsOf
import host.bisquit.foundation.content.core.blocks.wall
import host.bisquit.foundation.content.core.blocks.wallOf
import host.bisquit.foundation.content.core.items.dropsRaw
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.Drops
import host.bisquit.foundation.core.registry.Tab
import host.bisquit.foundation.core.registry.ToolLevel
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.data.recipes.RecipeOutput
import net.minecraft.resources.ResourceLocation
import net.minecraft.tags.BlockTags
import net.minecraft.tags.ItemTags
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.HalfTransparentBlock
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.TransparentBlock
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.level.storage.loot.LootPool
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.level.storage.loot.entries.LootItem
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction
import net.minecraft.world.level.storage.loot.predicates.ExplosionCondition
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator
import net.neoforged.neoforge.client.model.generators.BlockStateProvider
import net.neoforged.neoforge.client.model.generators.ItemModelProvider
import net.neoforged.neoforge.common.Tags
import java.util.function.Supplier

/** GalaxySpace ores, metal and decoration blocks with their slabs, stairs and walls, machine frames, surface ices, futuristic glass and dry leaves. */
object GsDecoration : ContentModule("gs_decoration") {
    /** Needs a pickaxe to drop anything. */
    private fun rock(hardness: Float, sound: SoundType = SoundType.STONE) = Properties.of().mapColor(MapColor.STONE)
        .instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(hardness).sound(sound)

    private fun gsItem(id: String) = Supplier { BuiltInRegistries.ITEM.get(Foundation.id(id)) }
    private fun common(path: String) = ResourceLocation.fromNamespaceAndPath("c", path)

    private fun ore(id: String, metal: String) = block(id, rock(2f)).pickaxe(ToolLevel.IRON)
        .tag(Tags.Blocks.ORES, BlockTags.create(common("ores/$metal")))
        .itemTag(Tags.Items.ORES, ItemTags.create(common("ores/$metal")))

    val COBALT_ORE = ore("cobalt_ore", "cobalt").dropsRaw()
    val NICKEL_ORE = ore("nickel_ore", "nickel").dropsRaw()
    val URANIUM_ORE = ore("uranium_ore", "uranium").drops(mineralDrop(gsItem("uranium_fragments")))

    private fun rockBlock(id: String, sound: SoundType = SoundType.STONE) = block(id, rock(1f, sound)).pickaxe(ToolLevel.IRON)

    val COBALT_BLOCK = rockBlock("cobalt_block", SoundType.METAL)
    val NICKEL_BLOCK = rockBlock("nickel_block", SoundType.METAL)
    val MAGNESIUM_BLOCK = rockBlock("magnesium_block", SoundType.METAL)

    val DECORATION_BLOCKS = listOf("cobalt", "magnesium", "nickel", "copper", "aluminum")
        .flatMap { metal -> (1..2).map { rockBlock("${metal}_decoration_block_$it") } }

    val DECORATION_SHAPES = DECORATION_BLOCKS.associateWith { base ->
        listOf(
            block(base.shapeId("slab")) { slabOf(base) }.pickaxe(ToolLevel.IRON).slab(),
            block(base.shapeId("stairs")) { stairsOf(base) }.pickaxe(ToolLevel.IRON).stairs(),
            block(base.shapeId("wall")) { wallOf(base) }.pickaxe(ToolLevel.IRON).wall(),
        )
    }

    val DECORATION_LADDERS = DECORATION_BLOCKS.chunked(2).associateBy { bases ->
        block(bases[0].id.path.replace("block_1", "ladder")) { ladderOf(bases[0]) }.pickaxe(ToolLevel.IRON).ladder()
    }

    val BASIC_MACHINE_FRAME = rockBlock("basic_machine_frame")
    val ADVANCED_MACHINE_FRAME = rockBlock("advanced_machine_frame")
    val MODERN_MACHINE_FRAME = rockBlock("modern_machine_frame")

    private fun ice(gas: String, tab: Tab = Tab.BLOCKS) = block("${gas}_ice", tab) {
        HalfTransparentBlock(Properties.of().mapColor(MapColor.ICE).strength(1f).friction(0.8f).sound(SoundType.GLASS).noOcclusion())
    }.pickaxe().drops(host.bisquit.foundation.content.core.blocks.mineralDrop(gsItem("${gas}_ice_crystal")))

    val OXYGEN_ICE = ice("oxygen")
    val NITROGEN_ICE = ice("nitrogen")
    val METHANE_ICE = ice("methane", Tab.WIP)
    val HYDROGEN_ICE = ice("hydrogen", Tab.WIP)
    val DRY_ICE = ice("dry")

    private fun glass(id: String, resistance: Float = 0.2f) = block(id) {
        TransparentBlock(
            Properties.of().instrument(NoteBlockInstrument.HAT).strength(0.2f, resistance).sound(SoundType.GLASS).noOcclusion()
                .isValidSpawn { _, _, _, _ -> false }.isRedstoneConductor { _, _, _ -> false }
                .isSuffocating { _, _, _ -> false }.isViewBlocking { _, _, _ -> false },
        )
    }.dropsWithSilkTouch().tag(Tags.Blocks.GLASS_BLOCKS).itemTag(Tags.Items.GLASS_BLOCKS)

    val FUTURISTIC_GLASS = glass("futuristic_glass", 2f)
    val COLORED_FUTURISTIC_GLASS = listOf(
        "black", "red", "green", "brown", "blue", "purple", "cyan", "light_gray",
        "gray", "pink", "lime", "yellow", "light_blue", "magenta", "orange", "white",
    ).map { glass("${it}_futuristic_glass") }

    /** Drops a stick or two one time in twenty. */
    val DRY_LEAVES = block("dry_leaves") {
        DryLeavesBlock(
            Properties.of().mapColor(MapColor.WOOD).strength(0.2f).sound(SoundType.GRASS).noOcclusion().ignitedByLava()
                .isValidSpawn { _, _, _, _ -> false }.isSuffocating { _, _, _ -> false }.isViewBlocking { _, _, _ -> false },
        )
    }.axe().drops(Drops.Custom {
        LootTable.lootTable().withPool(
            LootPool.lootPool().setRolls(ConstantValue.exactly(1f))
                .`when`(LootItemRandomChanceCondition.randomChance(0.05f)).`when`(ExplosionCondition.survivesExplosion())
                .add(LootItem.lootTableItem(Items.STICK).apply(SetItemCountFunction.setCount(UniformGenerator.between(1f, 2f)))),
        )
    })

    private val fullBlocks get() = blocks - DECORATION_SHAPES.values.flatten().toSet() - DECORATION_LADDERS.keys

    override fun recipes(output: RecipeOutput) {
        DECORATION_SHAPES.forEach { (base, shapes) -> output.decorationShapes(base, *shapes.toTypedArray()) }
        DECORATION_LADDERS.forEach { (ladder, bases) -> output.decorationLadder(ladder, *bases.toTypedArray()) }
    }

    override fun blockStates(provider: BlockStateProvider) {
        fullBlocks.forEach { provider.simpleBlock(it.get(), provider.models().getExistingFile(provider.modLoc("block/${it.id.path}"))) }
        DECORATION_SHAPES.forEach { (base, shapes) -> provider.decorationShapes(provider.modLoc("block/${base.id.path}"), *shapes.toTypedArray()) }
        DECORATION_LADDERS.keys.forEach(provider::decorationLadder)
    }

    override fun itemModels(provider: ItemModelProvider) =
        fullBlocks.forEach { provider.withExistingParent(it.id.path, provider.modLoc("block/${it.id.path}")) }
}
