package host.bisquit.foundation.world.structure.dungeon

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.RandomSource
import net.minecraft.world.level.block.state.BlockState

/**
 * Dungeon rules are stored in structure JSON. Sizes are coordinate differences, so inclusive shells add one block.
 * Layouts end with a boss room, short corridor and treasure room. Structure sets use unrestricted random offsets
 * within each region, with separation zero.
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
