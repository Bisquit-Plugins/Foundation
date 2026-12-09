package host.bisquit.foundation.world.spawning

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.sky.SideSun
import host.bisquit.foundation.space.celestialBody
import host.bisquit.foundation.world.spawning.client.MeteorClient
import host.bisquit.foundation.world.spawning.test.SpawningGameTests
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.random.Weighted
import net.minecraft.util.valueproviders.ConstantInt
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.level.biome.MobSpawnSettings
import net.minecraft.world.phys.Vec3
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent
import net.neoforged.neoforge.event.level.LevelEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import net.neoforged.neoforge.registries.DeferredRegister
import kotlin.math.abs
import kotlin.math.sqrt

object Spawning : Feature {
    private val JUNGLE = ResourceKey.create(Registries.BIOME, Foundation.id("barnarda_c_jungle"))

    private val entities = DeferredRegister.create(Registries.ENTITY_TYPE, Foundation.ID)
    val METEOR = entities.register("meteor") { ->
        EntityType.Builder.of(::Meteor, MobCategory.MISC).sized(1f, 1f).fireImmune()
            .clientTrackingRange(16).updateInterval(1).build(ResourceKey.create(Registries.ENTITY_TYPE, Foundation.id("meteor")))
    }

    override val gameTests = listOf(SpawningGameTests::class.java)

    override fun register(modBus: IEventBus) {
        entities.register(modBus)
        NeoForge.EVENT_BUS.addListener(::playerTick)
        NeoForge.EVENT_BUS.addListener { event: LevelEvent.PotentialSpawns ->
            if ((event.mobCategory == MobCategory.CREATURE || event.mobCategory == MobCategory.MONSTER) &&
                event.level.getBiome(event.pos).`is`(JUNGLE)) jungleSpawns(event)
        }
        NeoForge.EVENT_BUS.addListener(::shadedMonsters)
        if (FMLEnvironment.getDist().isClient) MeteorClient.register(modBus)
    }

    /** Under a side sun, natural monsters spawn only in the shade of something to their west. */
    private fun shadedMonsters(event: MobSpawnEvent.SpawnPlacementCheck) {
        if (event.entityType.category != MobCategory.MONSTER) return
        if (event.spawnType != EntitySpawnReason.NATURAL && event.spawnType != EntitySpawnReason.CHUNK_GENERATION) return
        val level = event.level.level
        if (SideSun.shines(level) && SideSun.reaches(level, event.pos)) event.result = MobSpawnEvent.SpawnPlacementCheck.Result.FAIL
    }

    internal fun jungleSpawns(event: LevelEvent.PotentialSpawns) {
        if (event.mobCategory == MobCategory.CREATURE) {
            event.spawnerDataList.filter { it.value().type == EntityTypes.OCELOT }.forEach(event::removeSpawnerData)
        } else if (event.mobCategory == MobCategory.MONSTER && event.spawnerDataList.none { it.value().type == EntityTypes.OCELOT }) {
            event.addSpawnerData(Weighted(MobSpawnSettings.SpawnerData(EntityTypes.OCELOT, ConstantInt.of(1)), 2))
        }
    }

    private fun playerTick(event: PlayerTickEvent.Post) {
        val player = event.entity as? ServerPlayer ?: return
        val level = player.level()
        val interval = meteorInterval(level.celestialBody?.value()?.environment?.meteorFrequency ?: 0f)
        if (interval == 0) return
        repeat(2) { roll ->
            val size = if (roll == 0) 1 else 6
            val denominator = if (roll == 0) interval else interval * 3
            if (level.random.nextInt(denominator) != 0) return@repeat
            val closest = level.getNearestPlayer(player, 100.0)
            if (closest != null && closest.id > player.id) return@repeat
            val offset = Vec3(level.random.nextInt(20) + 160.0, 0.0, level.random.nextInt(20) - 10.0)
            val motion = Vec3(level.random.nextDouble() * 2 - 2.5, 0.0, level.random.nextDouble() * 5 - 2.5)
            val path = meteorPath(offset, motion, 355 - player.y, level.server.playerList.simulationDistance)
            val start = player.position().add(path.first).with(Direction.Axis.Y, 355.0)
            val end = player.position().add(path.second)
            if (!level.isPositionEntityTicking(BlockPos.containing(start)) || !level.isPositionEntityTicking(BlockPos.containing(end))) return@repeat
            val meteor = Meteor(METEOR.get(), level)
            meteor.meteorSize = size
            meteor.setPos(start)
            meteor.deltaMovement = path.third
            level.addFreshEntity(meteor)
        }
    }
}

/**
 * Where a meteor starts and comes down relative to the player, and its motion: one starting at [offset] with [motion]
 * falls [drop] blocks, then the whole path is shrunk toward the player until it lies within [simulationDistance]
 * chunks less one, so it never enters a chunk that does not tick.
 */
internal fun meteorPath(offset: Vec3, motion: Vec3, drop: Double, simulationDistance: Int): Triple<Vec3, Vec3, Vec3> {
    val ticks = (sqrt(0.0004 + 0.08 * drop.coerceAtLeast(0.0)) - 0.02) / 0.04
    val end = offset.add(motion.scale(ticks))
    val reach = (simulationDistance - 1) * 16.0
    val scale = minOf(1.0, reach / maxOf(abs(offset.x), abs(offset.z), abs(end.x), abs(end.z), 1.0))
    return Triple(offset.scale(scale), end.scale(scale), motion.scale(scale))
}

/** Denominator of the per-player, per-tick small meteor roll; zero disables meteors. */
fun meteorInterval(frequency: Float) = if (frequency > 0f &&
    AdminConfig.meteorSpawnMultiplier.get() > 0) (frequency * 750.0 / AdminConfig.meteorSpawnMultiplier.get()).toInt().coerceIn(1, Int.MAX_VALUE / 3) else 0
