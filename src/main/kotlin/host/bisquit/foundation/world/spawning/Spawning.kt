package host.bisquit.foundation.world.spawning

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.admin.AdminConfig
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.sky.SideSun
import host.bisquit.foundation.space.celestialBody
import host.bisquit.foundation.world.spawning.client.MeteorClient
import host.bisquit.foundation.world.spawning.test.SpawningGameTests
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.Mth
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.entity.MobSpawnType
import net.minecraft.world.level.biome.MobSpawnSettings
import net.minecraft.world.phys.Vec3
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent
import net.neoforged.neoforge.event.level.LevelEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import net.neoforged.neoforge.registries.DeferredRegister

object Spawning : Feature {
    private val JUNGLE = ResourceKey.create(Registries.BIOME, Foundation.id("barnarda_c_jungle"))

    private val entities = DeferredRegister.create(Registries.ENTITY_TYPE, Foundation.ID)
    val METEOR = entities.register("meteor") { ->
        EntityType.Builder.of(::Meteor, MobCategory.MISC).sized(1f, 1f).fireImmune()
            .clientTrackingRange(16).updateInterval(1).build(Foundation.id("meteor").toString())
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
        if (FMLEnvironment.dist.isClient) MeteorClient.register(modBus)
    }

    /** Under a side sun, natural monsters spawn only in the shade of something to their west. */
    private fun shadedMonsters(event: MobSpawnEvent.SpawnPlacementCheck) {
        if (event.entityType.category != MobCategory.MONSTER) return
        if (event.spawnType != MobSpawnType.NATURAL && event.spawnType != MobSpawnType.CHUNK_GENERATION) return
        val level = event.level.level
        if (SideSun.shines(level) && SideSun.reaches(level, event.pos)) event.result = MobSpawnEvent.SpawnPlacementCheck.Result.FAIL
    }

    internal fun jungleSpawns(event: LevelEvent.PotentialSpawns) {
        if (event.mobCategory == MobCategory.CREATURE) {
            event.spawnerDataList.filter { it.type == EntityType.OCELOT }.forEach(event::removeSpawnerData)
        } else if (event.mobCategory == MobCategory.MONSTER && event.spawnerDataList.none { it.type == EntityType.OCELOT }) {
            event.addSpawnerData(MobSpawnSettings.SpawnerData(EntityType.OCELOT, 2, 1, 1))
        }
    }

    private fun playerTick(event: PlayerTickEvent.Post) {
        val player = event.entity as? ServerPlayer ?: return
        val level = player.serverLevel()
        val interval = meteorInterval(level.celestialBody?.value()?.environment?.meteorFrequency ?: 0f)
        if (interval == 0) return
        repeat(2) { roll ->
            val size = if (roll == 0) 1 else 6
            val denominator = if (roll == 0) interval else interval * 3
            if (level.random.nextInt(denominator) != 0) return@repeat
            val closest = level.getNearestPlayer(player, 100.0)
            if (closest != null && closest.id > player.id) return@repeat
            val viewDistance = level.server.playerList.viewDistance
            val px = Mth.floor(player.x)
            var dx = level.random.nextInt(20) + 160
            val dz = level.random.nextInt(20) - 10
            val motionX = level.random.nextDouble() * 2 - 2.5
            val motionZ = level.random.nextDouble() * 5 - 2.5
            if (((px + dx) shr 4) - (px shr 4) >= viewDistance) {
                dx = (((px shr 4) + viewDistance) shl 4) - 1 - px
            }
            val meteor = Meteor(METEOR.get(), level)
            meteor.meteorSize = size
            meteor.setPos(player.x + dx, 355.0, player.z + dz)
            meteor.deltaMovement = Vec3(motionX, 0.0, motionZ)
            level.addFreshEntity(meteor)
        }
    }
}

/** Denominator of the per-player, per-tick small meteor roll; zero disables meteors. */
fun meteorInterval(frequency: Float) = if (frequency > 0f &&
    AdminConfig.meteorSpawnMultiplier.get() > 0) (frequency * 750.0 / AdminConfig.meteorSpawnMultiplier.get()).toInt().coerceIn(1, Int.MAX_VALUE / 3) else 0
