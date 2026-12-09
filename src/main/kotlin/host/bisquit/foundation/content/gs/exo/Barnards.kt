package host.bisquit.foundation.content.gs.exo

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.core.blocks.ContentLoot
import host.bisquit.foundation.content.core.blocks.mineralDrop
import host.bisquit.foundation.content.burnTime
import host.bisquit.foundation.content.core.items.dropsRaw
import host.bisquit.foundation.core.registry.BlockEntry
import host.bisquit.foundation.core.registry.ContentModule
import host.bisquit.foundation.core.registry.Drops
import host.bisquit.foundation.core.registry.ItemEntry
import host.bisquit.foundation.core.registry.Tab
import host.bisquit.foundation.core.registry.ToolLevel
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.tags.BlockTags
import net.minecraft.tags.ItemTags
import net.minecraft.util.ColorRGBA
import net.minecraft.util.random.WeightedList
import net.minecraft.client.data.models.BlockModelGenerators
import net.minecraft.client.data.models.ItemModelGenerators
import net.minecraft.client.data.models.model.ModelTemplate
import net.minecraft.client.data.models.model.ModelTemplates
import net.minecraft.client.data.models.model.TextureMapping
import net.minecraft.client.data.models.model.TextureSlot
import net.minecraft.client.resources.model.sprite.Material
import net.minecraft.world.food.FoodProperties
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.DoubleHighBlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.Items
import net.minecraft.world.item.PlaceOnWaterBlockItem
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.FarmlandBlock
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.ColoredFallingBlock
import net.minecraft.world.level.block.DoorBlock
import net.minecraft.world.level.block.RotatedPillarBlock
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.TrapDoorBlock
import net.minecraft.world.level.block.grower.TreeGrower
import net.minecraft.world.level.block.state.BlockBehaviour.Properties
import net.minecraft.world.level.block.state.properties.BlockSetType
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.level.material.PushReaction
import net.neoforged.neoforge.common.Tags

val yellowFruitFood: FoodProperties = FoodProperties.Builder().nutrition(4).saturationModifier(0.4f).build()

/** Barnard's Star system: the planet Barnarda C and its moon Barnarda C1 (Barnarda C2 has no blocks of its own). */
object Barnards : ContentModule("gs_exo_barnards") {
    private fun rock() = rockProperties(1f)

    val TREE_JUICE = item("barnarda_c_tree_juice").tag(Tags.Items.SLIME_BALLS)
    val ONYX = item("barnarda_c1_onyx")
    val YELLOW_FRUITS = item("barnarda_c_yellow_fruits", Item.Properties().food(yellowFruitFood))

    val DIRT: BlockEntry<TillableBlock> = block("barnarda_c_dirt") { TillableBlock(FARMLAND, groundProperties(0.5f)) }.shovel()
    val GRASS = block("barnarda_c_grass") { ExoGrassBlock(DIRT, TALL_GRASS, FARMLAND, grass()) }.shovel().drops(host.bisquit.foundation.content.core.blocks.mineralDrop(DIRT))
    val GRASS_1 = block("barnarda_c_grass_1", Tab.WIP) { ExoGrassBlock(DIRT, TALL_GRASS, null, grass()) }.shovel().drops(host.bisquit.foundation.content.core.blocks.mineralDrop(DIRT))
    val DIRT_1 = block("barnarda_c_dirt_1", groundProperties(0.5f), Tab.WIP).shovel()
    val COBBLESTONE = block("barnarda_c_cobblestone", rock()).pickaxe()
    val STONE = block("barnarda_c_stone", rock()).pickaxe().drops(mineralDrop(COBBLESTONE))
    val SANDSTONE = block("barnarda_c_sandstone", rock(), Tab.WIP).pickaxe()
    val STONE_BRICKS = block("barnarda_c_stone_bricks", rock()).pickaxe()
    val PLANKS = block("barnarda_c_oak_planks", blockItem = { block, properties -> BlockItem(block, properties.burnTime(180)) }) {
        Block(Properties.of().mapColor(MapColor.WOOD).strength(1.5f,
            0f).sound(SoundType.WOOD).instrument(NoteBlockInstrument.BASS).requiresCorrectToolForDrops())
    }.axe().tag(BlockTags.PLANKS).itemTag(ItemTags.PLANKS)
    val SAND = block("barnarda_c_sand") { ColoredFallingBlock(ColorRGBA(0x71794a),
        Properties.of().mapColor(MapColor.SAND).strength(0.5f).sound(SoundType.SAND)) }
        .shovel(ToolLevel.STONE).tag(BlockTags.SAND).itemTag(ItemTags.SAND)
    val FARMLAND: BlockEntry<FarmlandBlock> = block("barnarda_c_farmland") { FarmlandBlock(DIRT.get(),
        Properties.ofFullCopy(Blocks.FARMLAND).strength(0.6f)) }.shovel(ToolLevel.STONE).dropsOther(DIRT)

    private val soil = soilOf(GRASS, DIRT)

    val VIOLET_LOG = block("barnarda_c_test_log") { RotatedPillarBlock(logProperties()) }.log(ToolLevel.STONE)
    val GLOWING_LOG = block("barnarda_c_test_glow_log", tab = null) { GlowingLogBlock(VIOLET_LOG, TREE_JUICE, logProperties().lightLevel { 5 }) }
        .log(ToolLevel.STONE)
    val BIRCH_LOG = block("barnarda_c_birch_log", Tab.WIP) { RotatedPillarBlock(logProperties()) }.log(ToolLevel.STONE).dropsOther(VIOLET_LOG)

    private val violetTreeFeature = ResourceKey.create(Registries.FEATURE, Foundation.id("barnarda_c_violet_tree"))
    private val violetTree = TreeGrower("${Foundation.ID}:barnarda_c_violet", WeightedList.of(violetTreeFeature), WeightedList.of(), WeightedList.of(),
        violetTreeFeature)
    val SAPLING = block("barnarda_c_violet_sapling") { ExoSaplingBlock(violetTree, soil, Properties.ofFullCopy(Blocks.OAK_SAPLING).mapColor(MapColor.DIRT)) }
        .dropsNothing()
    val LEAVES = block("barnarda_c_leaves") { ExoLeavesBlock(Properties.ofFullCopy(Blocks.OAK_LEAVES).strength(0.5f)) }
        .hoe().tag(BlockTags.LEAVES).itemTag(ItemTags.LEAVES).drops(leafDrops(SAPLING))
    val CACTUS = block("barnarda_c_cactus") { ExoCactusBlock(Properties.ofFullCopy(Blocks.CACTUS).strength(0.4f).sound(SoundType.WOOL)) }

    val TALL_GRASS: BlockEntry<ExoPlantBlock> = plant("barnarda_c_tall_grass").drops(chanceDrop(Items.WHEAT_SEEDS, 0.1f))
    val HOPPER_FLOWER = plant("barnarda_c_hopper_flower").dropsNothing()
    val GREEN_FERN = plant("barnarda_c_green_fern").dropsNothing()
    val RED_FERN = plant("barnarda_c_red_fern").dropsNothing()
    val TALLGRASS_DARK = plant("barnarda_c_tallgrass_dark").dropsNothing()
    val LIGHT_BALLS = plant("barnarda_c_light_balls", light = 8).drops(chanceDrop(Items.GLOWSTONE_DUST, 0.8f))
    val LEAVES_BALLS = block("barnarda_c_leaves_balls") { ExoPlantBlock(soil, plantProperties().replaceable().lightLevel { 8 }, hanging = true) }
        .drops(chanceDrop(Items.GLOWSTONE_DUST, 0.8f))
    val GLOW_PLANTS = (1..4).map { plant("barnarda_c_glow_plant_$it", light = 5) }
    val DESERT_FLOWER = block("barnarda_c_desert_flower", blockItem = ::DoubleHighBlockItem) { ExoDoublePlantBlock(soilOf(GRASS, DIRT, SAND),
        plantProperties().replaceable(), 0.5f) }
        .dropsNothing()
    val YELLOW_GRASS = block("barnarda_c_yellow_grass", blockItem = ::DoubleHighBlockItem) { ExoDoublePlantBlock(soil,
        plantProperties().replaceable()) }.dropsNothing()

    val VIOLET_REEDS: ItemEntry<BlockItem> = item("barnarda_c_violet_reeds", Tab.BLOCKS) { BlockItem(REEDS.get(), Item.Properties()) }
    val REEDS: BlockEntry<ReedsBlock> = block("barnarda_c_reeds", tab = null, blockItem = null) { ReedsBlock(soil, YELLOW_FRUITS, VIOLET_REEDS,
        plantProperties().randomTicks()) }
        .dropsOther(VIOLET_REEDS)
    val WATER_GRASS = block("barnarda_c_water_grass", Tab.BLOCKS, ::PlaceOnWaterBlockItem) {
        WaterGrassBlock(Properties.of().mapColor(MapColor.PLANT).instabreak().sound(SoundType.GRASS).noCollision().noOcclusion()
            .pushReaction(PushReaction.POPPED))
    }.dropsNothing()

    val VIOLET_DOOR = block("barnarda_c_violet_door", blockItem = ::DoubleHighBlockItem) { DoorBlock(BlockSetType.OAK, Properties.ofFullCopy(Blocks.OAK_DOOR)) }
        .axe().drops(doorDrops).tag(BlockTags.WOODEN_DOORS).itemTag(ItemTags.WOODEN_DOORS)
    val VIOLET_TRAPDOOR = block("barnarda_c_violet_trapdoor") { TrapDoorBlock(BlockSetType.OAK, Properties.ofFullCopy(Blocks.OAK_TRAPDOOR).strength(3f)) }
        .axe().tag(BlockTags.WOODEN_TRAPDOORS).itemTag(ItemTags.WOODEN_TRAPDOORS)

    val COAL_ORE = ore("coal", ToolLevel.ANY).dropsOre({ Items.COAL })
    val IRON_ORE = ore("iron", ToolLevel.STONE).dropsRaw()
    val GOLD_ORE = ore("gold", ToolLevel.IRON).dropsRaw()
    val REDSTONE_ORE = ore("redstone", ToolLevel.IRON).drops(Drops.WithLookup { block, lookup ->
        ContentLoot(lookup).bonusOre(block, Items.REDSTONE, 2)
    })
    val LAPIS_ORE = ore("lapis", ToolLevel.STONE).drops(Drops.WithLookup { block, lookup ->
        ContentLoot(lookup).bonusOre(block, Items.LAPIS_LAZULI, 2)
    })
    val DIAMOND_ORE = ore("diamond", ToolLevel.IRON).dropsOre({ Items.DIAMOND })
    val SILICON_ORE = ore("silicon", ToolLevel.IRON).drops(Drops.WithLookup { block, lookup ->
        ContentLoot(lookup).bonusOre(block, RAW_SILICON.get(), 1)
    })
    val COPPER_ORE = ore("copper", ToolLevel.STONE).dropsRaw()
    val TIN_ORE = ore("tin", ToolLevel.STONE).dropsRaw()
    val ALUMINUM_ORE = ore("aluminum", ToolLevel.ANY).dropsRaw()
    val QUARTZ_ORE = ore("quartz", ToolLevel.IRON).dropsOre({ Items.QUARTZ })
    val COBALT_ORE = ore("cobalt", ToolLevel.IRON).dropsRaw()
    val NICKEL_ORE = ore("nickel", ToolLevel.IRON).dropsRaw()

    val C1_SNOWY_SURFACE = block("barnarda_c1_snowy_surface", groundProperties(1f, SoundType.SNOW)).shovel()
    val C1_SNOWY_SUBSURFACE = block("barnarda_c1_snowy_subsurface", groundProperties(1f, SoundType.SNOW)).shovel()
    val C1_ICY_SUBSURFACE = block("barnarda_c1_icy_subsurface", Properties.of().mapColor(MapColor.ICE).strength(1f, 0f).sound(SoundType.GLASS)).pickaxe()
    val C1_STONE = block("barnarda_c1_stone", rock()).pickaxe()
    val C1_ONYX_ORE = block("barnarda_c1_onyx_ore", rock()).pickaxe(ToolLevel.IRON).dropsOre(ONYX)
    val C1_IRON_ORE = block("barnarda_c1_iron_ore", rock()).pickaxe(ToolLevel.IRON).dropsRaw()
    val C1_COPPER_ORE = block("barnarda_c1_copper_ore", rock()).pickaxe(ToolLevel.IRON).dropsRaw()
    val C1_TIN_ORE = block("barnarda_c1_tin_ore", rock()).pickaxe(ToolLevel.IRON).dropsRaw()
    val C1_DRIPSTONES = listOf("base", "large", "medium", "small", "thin").map { size ->
        block("barnarda_c1_dripstone_$size") {
            IcicleBlock(soilOf(C1_ICY_SUBSURFACE),
                Properties.of().mapColor(MapColor.STONE).instabreak().sound(SoundType.STONE).noOcclusion().requiresCorrectToolForDrops())
        }.pickaxe().dropsWithSilkTouch()
    }

    private fun grass() = Properties.of().mapColor(MapColor.GRASS).strength(0.8f).sound(SoundType.GRASS).randomTicks()

    private fun plant(id: String, light: Int = 0) =
        block(id) { ExoPlantBlock(soil, plantProperties().replaceable().lightLevel { light }) }

    private fun ore(name: String, level: ToolLevel) = block("barnarda_c_${name}_ore", rock()).pickaxe(level)

    override fun models(blocks: BlockModelGenerators, items: ItemModelGenerators) {
        fun texture(name: String) = Material(Foundation.id("block/barnardssystem/barnarda_c/$name"))
        val door = VIOLET_DOOR.get()
        val doorTextures = TextureMapping().put(TextureSlot.TOP, texture("violet_door_upper")).put(TextureSlot.BOTTOM, texture("violet_door_lower"))
        fun doorModel(template: ModelTemplate) =
            BlockModelGenerators.plainVariant(template.create(door, doorTextures, blocks.modelOutput))
        blocks.blockStateOutput.accept(BlockModelGenerators.createDoor(door,
            doorModel(ModelTemplates.DOOR_BOTTOM_LEFT), doorModel(ModelTemplates.DOOR_BOTTOM_LEFT_OPEN),
            doorModel(ModelTemplates.DOOR_BOTTOM_RIGHT), doorModel(ModelTemplates.DOOR_BOTTOM_RIGHT_OPEN),
            doorModel(ModelTemplates.DOOR_TOP_LEFT), doorModel(ModelTemplates.DOOR_TOP_LEFT_OPEN),
            doorModel(ModelTemplates.DOOR_TOP_RIGHT), doorModel(ModelTemplates.DOOR_TOP_RIGHT_OPEN)))
        items.generateFlatItem(door.asItem(), Foundation.id("item/barnarda/violet_door"), ModelTemplates.FLAT_ITEM)

        val trapdoor = VIOLET_TRAPDOOR.get()
        val trapdoorTexture = TextureMapping.defaultTexture(texture("violet_trapdoor"))
        val bottom = ModelTemplates.TRAPDOOR_BOTTOM.create(trapdoor, trapdoorTexture, blocks.modelOutput)
        blocks.blockStateOutput.accept(BlockModelGenerators.createTrapdoor(trapdoor,
            BlockModelGenerators.plainVariant(ModelTemplates.TRAPDOOR_TOP.create(trapdoor, trapdoorTexture, blocks.modelOutput)),
            BlockModelGenerators.plainVariant(bottom),
            BlockModelGenerators.plainVariant(ModelTemplates.TRAPDOOR_OPEN.create(trapdoor, trapdoorTexture, blocks.modelOutput))))
        blocks.registerSimpleItemModel(trapdoor, bottom)
    }
}
