package host.bisquit.foundation.weather

import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.space.celestialBody
import host.bisquit.foundation.weather.client.ClientWeather
import host.bisquit.foundation.weather.test.WeatherGameTests
import host.bisquit.foundation.world.spawning.Meteor
import host.bisquit.foundation.world.spawning.Spawning
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.gamerules.GameRules
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.phys.Vec3
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.ModLoadingContext
import net.neoforged.fml.config.ModConfig
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.player.PlayerEvent
import net.neoforged.neoforge.event.tick.EntityTickEvent
import net.neoforged.neoforge.event.tick.LevelTickEvent
import net.neoforged.neoforge.network.PacketDistributor
import java.util.WeakHashMap

object WeatherFeature : Feature {
    private val lastCycle = WeakHashMap<ServerLevel, Boolean>()

    override val gameTests = listOf(WeatherGameTests::class.java)

    override fun register(modBus: IEventBus) {
        ModLoadingContext.get().activeContainer.registerConfig(ModConfig.Type.SYNCED, WeatherConfig.SPEC, "foundation-weather-server.toml")
        modBus.addListener(WeatherPayload::register)
        NeoForge.EVENT_BUS.addListener(WeatherCommands::register)
        NeoForge.EVENT_BUS.addListener(::beforeLevelTick)
        NeoForge.EVENT_BUS.addListener(::levelTick)
        NeoForge.EVENT_BUS.addListener(::entityTick)
        NeoForge.EVENT_BUS.addListener { event: PlayerEvent.PlayerLoggedInEvent -> sendInitial(event.entity as? ServerPlayer) }
        NeoForge.EVENT_BUS.addListener { event: PlayerEvent.PlayerChangedDimensionEvent -> sendInitial(event.entity as? ServerPlayer) }
        NeoForge.EVENT_BUS.addListener { event: PlayerEvent.PlayerRespawnEvent -> sendInitial(event.entity as? ServerPlayer) }
        if (FMLEnvironment.getDist().isClient) ClientWeather.register()
    }

    private fun beforeLevelTick(event: LevelTickEvent.Pre) {
        val level = event.level as? ServerLevel ?: return
        val profile = weatherProfile(level) ?: return
        if (profile.vanilla) return
        val data = WeatherState.of(level)
        driveWeather(level, effectiveStorms(profile, data.snapshot))
    }

    private fun levelTick(event: LevelTickEvent.Post) {
        val level = event.level as? ServerLevel ?: return
        val profile = weatherProfile(level) ?: return
        if (profile.vanilla) return
        val data = WeatherState.of(level)
        val cycle = level.gameRules.get(GameRules.ADVANCE_WEATHER)
        val before = seen(profile, data.snapshot)
        if (level.players().isNotEmpty()) {
            val descriptions = profile.weather.filter { !profile.extraWeather || WeatherConfig.extraWeather.get() }
            for (description in descriptions) {
                val state = data.initialise(description, level.random)
                data[description.kind] = tickStorm(description, state, level.random, cycle = cycle)
            }
        }
        val storms = effectiveStorms(profile, data.snapshot)
        driveWeather(level, storms)
        if (cycle != lastCycle[level] || before != seen(profile, data.snapshot)) sync(level)
        if (level.players().isEmpty()) return
        val meteorsActive = storms[WeatherKind.METEORIC_RAIN]?.active == true && level.gameRules.get(GameRules.ADVANCE_WEATHER)
        val lightning = profile.lightning
        if (!meteorsActive && lightning == null) return
        for (player in level.players()) {
            val eligible = lazy(LazyThreadSafetyMode.NONE) { level.getNearestPlayer(player, 100.0).let { it == null || it.id <= player.id } }
            meteorRequest(meteorsActive, level.random, eligible::value)?.let { request ->
                val meteor = Meteor(Spawning.METEOR.get(), level)
                meteor.meteorSize = request.size
                meteor.blastDivisor = 2
                meteor.leavesBlock = request.fallenBlock
                meteor.setPos(player.x + request.dx, player.y + request.dy, player.z + request.dz)
                meteor.deltaMovement = Vec3(request.motionX, 0.0, request.motionZ)
                level.addFreshEntity(meteor)
            }
            if (lightning == null) continue
            val strikes = lightningRequests(lightning, level.getRainLevel(1f), level.getThunderLevel(1f), level.random)
            if (strikes == 0 || !eligible.value) continue
            repeat(strikes) {
                val pos = BlockPos.containing(player.x + level.random.nextInt(81) - 40, player.y, player.z + level.random.nextInt(81) - 40)
                if (level.hasChunkAt(pos)) {
                    EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.EVENT)?.let { bolt ->
                        val top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos)
                        bolt.setPos(top.x.toDouble(), top.y.toDouble(), top.z.toDouble())
                        level.addFreshEntity(bolt)
                    }
                }
            }
        }
    }

    private fun entityTick(event: EntityTickEvent.Post) {
        val entity = event.entity as? LivingEntity ?: return
        val level = entity.level() as? ServerLevel ?: return
        val time = level.gameTime
        val dustTick = time % 20L == 0L
        val rainTick = time % 15L == 0L && entity is Player
        if (!dustTick && !rainTick || !WeatherConfig.damage.get() || level.players().isEmpty()) return
        val profile = weatherProfile(level) ?: return
        if (profile.vanilla) return
        val dust = effectiveStorms(profile, WeatherState.of(level).snapshot)[WeatherKind.DUST_STORM]?.active == true
        if (dust) {
            if (!dustTick || entity.isInvertedHealAndHarm) return
        } else if (!rainTick || !level.isRaining || level.celestialBody?.key()?.identifier()?.path != "titan") return
        val kind = if (dust) WeatherKind.DUST_STORM else WeatherKind.ACID_RAIN
        val multiplier = if (dust) WeatherConfig.stormDamageRate else WeatherConfig.toxicRainDamageRate
        applyWeatherEffects(entity, kind, true, time, weatherExposed(entity), true, multiplier.get().toFloat())
    }

    private fun sendInitial(player: ServerPlayer?) {
        if (player == null) return
        val level = player.level()
        val profile = weatherProfile(level) ?: return
        if (profile.vanilla) return
        profile.weather.forEach { WeatherState.of(level).initialise(it, level.random) }
        PacketDistributor.sendToPlayer(player, payload(level, profile))
    }

    /**
     * Levels whose rain and thunder this feature drives. Vanilla's weather cycle would otherwise step them toward the
     * Overworld's weather every tick and send that to clients between our own updates, flickering storm-dependent fog.
     */
    @JvmStatic
    fun drivesWeather(level: ServerLevel) = weatherProfile(level)?.vanilla == false

    fun sync(level: ServerLevel) {
        val profile = weatherProfile(level) ?: return
        PacketDistributor.sendToPlayersInDimension(level, payload(level, profile))
    }

    private fun payload(level: ServerLevel, profile: BodyWeather): WeatherPayload {
        val cycle = level.gameRules.get(GameRules.ADVANCE_WEATHER).also { lastCycle[level] = it }
        return WeatherPayload(level.dimension().identifier(), effectiveStorms(profile, WeatherState.of(level).snapshot), cycle)
    }
}

/** What clients cannot work out themselves: countdowns are not shown, and intensity follows its goal on both sides. */
private fun seen(profile: BodyWeather, storms: Map<WeatherKind, StormState>) =
    profile.weather.mapNotNull { description -> storms[description.kind]?.let { description.kind to (it.active to it.intensityGoal(description)) } }

fun weatherProfile(level: Level) = level.celestialBody?.key()?.identifier()?.let(WeatherTable.bodies::get)

private fun effectiveStorms(profile: BodyWeather, storms: Map<WeatherKind, StormState>) =
    if (profile.extraWeather && !WeatherConfig.extraWeather.get()) emptyMap() else storms

/** Secondary dimensions share read-only Overworld weather flags. Strength setters are local to each level. */
fun driveWeather(level: Level, storms: Map<WeatherKind, StormState>) {
    val rain = storms.filterKeys { it != WeatherKind.METEORIC_RAIN && it != WeatherKind.LIGHTNING_STORM }.values.maxOfOrNull { it.intensity } ?: 0f
    level.setRainLevel(rain)
    level.setThunderLevel(storms[WeatherKind.LIGHTNING_STORM]?.intensity ?: 0f)
}

enum class GeneratorKind { SOLAR, WIND, ADVANCED_WIND }

/** Basic wind generators stop during dust storms; advanced wind generators keep running. */
fun stormFactor(level: Level, pos: BlockPos, kind: GeneratorKind): Float {
    if (!level.hasChunkAt(pos)) return 1f
    val state = (level as? ServerLevel)?.let { WeatherState.of(it)[WeatherKind.DUST_STORM] }
    return if (state?.active == true && kind == GeneratorKind.WIND) 0f else 1f
}
