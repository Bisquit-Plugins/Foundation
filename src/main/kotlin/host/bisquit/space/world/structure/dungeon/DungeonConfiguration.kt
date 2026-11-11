package host.bisquit.space.world.structure.dungeon

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.RandomSource
import net.minecraft.world.level.block.state.BlockState

/**
 * Differences between the five legacy generators, stored in the structure JSON rather than subclasses:
 *
 * - palette: wall, floor, ceiling, accent, glass, hanging web and web tip, corridor torch.
 *   Moon/Mars use one brick; Venus uses bricks 1/2; Ceres uses ceres_bricks/top/floor;
 *   Io uses io_dungeon_bricks/top/floor and io_bricks pillars. Glass is futuristic_glass.
 * - layout: Y = 25/30/30/30/30; corridor length = [8,16)/[8,16)/[8,16)/[8,16)/[30,35);
 *   corridor height = 5/7/7/7/7, room height = 6/7/7/7/7; width = 3/3/5/3/8,
 *   entrance width = 3/3/5/3/12, treasure corridor width = 3/3/5/3/6 and height = 3/3/3/3/6.
 *   Room sides = [6,10) except Io [10,14); Ceres separately samples [8,12) spawner/chest rooms.
 *   Galacticraft uses cyclic direction retries and boss chance max(20/(count-10),1), forced after 25;
 *   Asmodeus uses independently biased directions and max(1/(count/55)^2,5), without a forced boss.
 *   Venus/Io alternate spawner rooms; the others sample three room kinds uniformly.
 * - entrance: crater plus 12-high open room for Moon/Mars/Venus; radius-4 shaft with [5,7)
 *   room height for Ceres; radius-18 lava chamber, [15,17) high, starting five blocks lower for Io.
 *   Explicit entrance fields are radius, size, height, floorOffset, craterOffset, craterScale,
 *   craterFactor, craterBottom and corridorAttempts. Crater profiles use scale 20/20/20/10/20,
 *   factor 1/1/1/1/2 and stop at local Y 2/2/2/2/6.
 * - boss: sides [14,20)/24/[20,26)/24/24; height [8,10)/11/[10,12)/11/[12,14);
 *   floor offset 0/0/-2/0/0; decoration lava cage/eggs/dome and webs/ice/glass over lava.
 *   Spawner is at center, Y=1 except Io at half room height. Treasure sides are always [6,10).
 * - contents: cobweb chance .05 except Io 0; torch offset below ceiling 1/1/none/3/none;
 *   lava lights every 4 blocks for Venus, every 8 for Io. Ceres chest Y=2 with ice and a spawner;
 *   other chests Y=1. Each tier supplies its boss spawner, locked chest and chests/dungeon_tier_N loot.
 *   All five sample evolved_spider/creeper/skeleton/zombie with equal probability.
 *
 * Shared rules: ten layout attempts, ten corridor attempts (Io entrance twenty), 200-block extent,
 * boss then short corridor then treasure. Sizes are coordinate differences, so inclusive shells add one block.
 * Placement data is in structure sets: spacing 704/704/704/700/900 blocks, truncated to 44/44/44/43/56
 * chunks with separation zero, matching the old unrestricted random offset within each region.
 */
data class DungeonConfiguration(
    val palette: DungeonPalette,
    val layout: DungeonLayoutRules,
    val entrance: EntranceRules,
    val boss: BossRoomRules,
    val contents: DungeonContents,
) {
    companion object {
        val CODEC: Codec<DungeonConfiguration> = RecordCodecBuilder.create { instance ->
            instance.group(
                DungeonPalette.CODEC.fieldOf("palette").forGetter(DungeonConfiguration::palette),
                DungeonLayoutRules.CODEC.fieldOf("layout").forGetter(DungeonConfiguration::layout),
                EntranceRules.CODEC.fieldOf("entrance").forGetter(DungeonConfiguration::entrance),
                BossRoomRules.CODEC.fieldOf("boss").forGetter(DungeonConfiguration::boss),
                DungeonContents.CODEC.fieldOf("contents").forGetter(DungeonConfiguration::contents),
            ).apply(instance, ::DungeonConfiguration)
        }
    }
}

data class DungeonPalette(
    val wall: BlockState,
    val floor: BlockState,
    val ceiling: BlockState,
    val accent: BlockState,
    val glass: BlockState,
    val web: BlockState,
    val webTip: BlockState,
    val torch: BlockState,
) {
    companion object {
        val CODEC: Codec<DungeonPalette> = RecordCodecBuilder.create { instance ->
            instance.group(
                BlockState.CODEC.fieldOf("wall").forGetter(DungeonPalette::wall),
                BlockState.CODEC.fieldOf("floor").forGetter(DungeonPalette::floor),
                BlockState.CODEC.fieldOf("ceiling").forGetter(DungeonPalette::ceiling),
                BlockState.CODEC.fieldOf("accent").forGetter(DungeonPalette::accent),
                BlockState.CODEC.fieldOf("glass").forGetter(DungeonPalette::glass),
                BlockState.CODEC.fieldOf("web").forGetter(DungeonPalette::web),
                BlockState.CODEC.fieldOf("web_tip").forGetter(DungeonPalette::webTip),
                BlockState.CODEC.fieldOf("torch").forGetter(DungeonPalette::torch),
            ).apply(instance, ::DungeonPalette)
        }
    }
}

data class DungeonRange(val min: Int, val max: Int) {
    fun sample(random: RandomSource) = if (min == max) min else min + random.nextInt(max - min)

    companion object {
        val CODEC: Codec<DungeonRange> = RecordCodecBuilder.create { instance ->
            instance.group(
                Codec.INT.fieldOf("min").forGetter(DungeonRange::min),
                Codec.INT.fieldOf("max").forGetter(DungeonRange::max),
            ).apply(instance, ::DungeonRange)
        }
    }
}

enum class LayoutStyle { GALACTICRAFT, ASMODEUS }
enum class EntranceStyle { CRATER, SHAFT, LAVA }
enum class BossStyle { LAVA_CAGE, EGGS, WEB_DOME, ICE, LAVA_GLASS }
enum class CorridorStyle { TORCH, LAVA }

data class EntranceRules(
    val radius: Int,
    val size: DungeonRange,
    val height: DungeonRange,
    val floorOffset: Int,
    val craterOffset: Int,
    val craterScale: Double,
    val craterFactor: Double,
    val craterBottom: Int,
    val corridorAttempts: Int,
) {
    companion object {
        val CODEC: Codec<EntranceRules> = RecordCodecBuilder.create { instance ->
            instance.group(
                Codec.INT.fieldOf("radius").forGetter(EntranceRules::radius),
                DungeonRange.CODEC.fieldOf("size").forGetter(EntranceRules::size),
                DungeonRange.CODEC.fieldOf("height").forGetter(EntranceRules::height),
                Codec.INT.fieldOf("floor_offset").forGetter(EntranceRules::floorOffset),
                Codec.INT.fieldOf("crater_offset").forGetter(EntranceRules::craterOffset),
                Codec.DOUBLE.fieldOf("crater_scale").forGetter(EntranceRules::craterScale),
                Codec.DOUBLE.fieldOf("crater_factor").forGetter(EntranceRules::craterFactor),
                Codec.INT.fieldOf("crater_bottom").forGetter(EntranceRules::craterBottom),
                Codec.INT.fieldOf("corridor_attempts").forGetter(EntranceRules::corridorAttempts),
            ).apply(instance, ::EntranceRules)
        }
    }
}

data class DungeonLayoutRules(
    val y: Int,
    val length: DungeonRange,
    val hallwayHeight: Int,
    val roomHeight: Int,
    val width: Int,
    val entranceWidth: Int,
    val treasureWidth: Int,
    val treasureHeight: Int,
    val roomSize: DungeonRange,
    val spawnerSize: DungeonRange,
    val chestSize: DungeonRange,
    val style: LayoutStyle,
    val entrance: EntranceStyle,
    val alternatingSpawners: Boolean,
) {
    companion object {
        val CODEC: Codec<DungeonLayoutRules> = RecordCodecBuilder.create { instance ->
            instance.group(
                Codec.INT.fieldOf("y").forGetter(DungeonLayoutRules::y),
                DungeonRange.CODEC.fieldOf("length").forGetter(DungeonLayoutRules::length),
                Codec.INT.fieldOf("hallway_height").forGetter(DungeonLayoutRules::hallwayHeight),
                Codec.INT.fieldOf("room_height").forGetter(DungeonLayoutRules::roomHeight),
                Codec.INT.fieldOf("width").forGetter(DungeonLayoutRules::width),
                Codec.INT.fieldOf("entrance_width").forGetter(DungeonLayoutRules::entranceWidth),
                Codec.INT.fieldOf("treasure_width").forGetter(DungeonLayoutRules::treasureWidth),
                Codec.INT.fieldOf("treasure_height").forGetter(DungeonLayoutRules::treasureHeight),
                DungeonRange.CODEC.fieldOf("room_size").forGetter(DungeonLayoutRules::roomSize),
                DungeonRange.CODEC.fieldOf("spawner_size").forGetter(DungeonLayoutRules::spawnerSize),
                DungeonRange.CODEC.fieldOf("chest_size").forGetter(DungeonLayoutRules::chestSize),
                Codec.STRING.xmap(LayoutStyle::valueOf, LayoutStyle::name).fieldOf("style").forGetter(DungeonLayoutRules::style),
                Codec.STRING.xmap(EntranceStyle::valueOf, EntranceStyle::name).fieldOf("entrance").forGetter(DungeonLayoutRules::entrance),
                Codec.BOOL.fieldOf("alternating_spawners").forGetter(DungeonLayoutRules::alternatingSpawners),
            ).apply(instance, ::DungeonLayoutRules)
        }
    }
}

data class BossRoomRules(val size: DungeonRange, val height: DungeonRange, val floorOffset: Int, val style: BossStyle, val spawnerHalfHeight: Boolean) {
    companion object {
        val CODEC: Codec<BossRoomRules> = RecordCodecBuilder.create { instance ->
            instance.group(
                DungeonRange.CODEC.fieldOf("size").forGetter(BossRoomRules::size),
                DungeonRange.CODEC.fieldOf("height").forGetter(BossRoomRules::height),
                Codec.INT.fieldOf("floor_offset").forGetter(BossRoomRules::floorOffset),
                Codec.STRING.xmap(BossStyle::valueOf, BossStyle::name).fieldOf("style").forGetter(BossRoomRules::style),
                Codec.BOOL.fieldOf("spawner_half_height").forGetter(BossRoomRules::spawnerHalfHeight),
            ).apply(instance, ::BossRoomRules)
        }
    }
}

data class DungeonContents(
    val spawner: BlockState,
    val treasure: BlockState,
    val loot: ResourceLocation,
    val mobs: List<ResourceLocation>,
    val cobwebChance: Float,
    val corridorStyle: CorridorStyle,
    val lightInterval: Int,
    val torchCeilingOffset: Int,
    val chestHeight: Int,
    val iceChest: Boolean,
) {
    companion object {
        val CODEC: Codec<DungeonContents> = RecordCodecBuilder.create { instance ->
            instance.group(
                BlockState.CODEC.fieldOf("spawner").forGetter(DungeonContents::spawner),
                BlockState.CODEC.fieldOf("treasure").forGetter(DungeonContents::treasure),
                ResourceLocation.CODEC.fieldOf("loot").forGetter(DungeonContents::loot),
                ResourceLocation.CODEC.listOf().fieldOf("mobs").forGetter(DungeonContents::mobs),
                Codec.FLOAT.fieldOf("cobweb_chance").forGetter(DungeonContents::cobwebChance),
                Codec.STRING.xmap(CorridorStyle::valueOf, CorridorStyle::name).fieldOf("corridor_style").forGetter(DungeonContents::corridorStyle),
                Codec.INT.fieldOf("light_interval").forGetter(DungeonContents::lightInterval),
                Codec.INT.fieldOf("torch_ceiling_offset").forGetter(DungeonContents::torchCeilingOffset),
                Codec.INT.fieldOf("chest_height").forGetter(DungeonContents::chestHeight),
                Codec.BOOL.fieldOf("ice_chest").forGetter(DungeonContents::iceChest),
            ).apply(instance, ::DungeonContents)
        }
    }
}
