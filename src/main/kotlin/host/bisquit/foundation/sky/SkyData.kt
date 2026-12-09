package host.bisquit.foundation.sky

import host.bisquit.foundation.Foundation
import net.minecraft.resources.Identifier
import net.minecraft.world.level.Level
import net.minecraft.world.level.MoonPhase

data class SkyColor(val red: Float, val green: Float, val blue: Float)
data class ColorCurve(
    val color: SkyColor = SkyColor(0f, 0f, 0f),
    val daylight: Float = 1f,
    val night: SkyColor = SkyColor(0f, 0f, 0f),
    val constant: Boolean = false,
    val rainDarkening: Float = 0f,
    val rainyColor: SkyColor? = null,
)

data class Stars(val amplitude: Float = .5f, val base: Float = .3f, val count: Int = 1000, val layers: Int = 5)
data class Sun(
    val size: Float,
    val texture: Identifier = Identifier.withDefaultNamespace("textures/environment/celestial/sun.png"),
    val aura: SkyColor? = rgb(150, 150, 150),
    val expandAura: Float = 0f,
    val smooth: Boolean = true,
    val darken: Float = 1f,
    val daylight: Float = 1f,
    val multiplier: Float = .8f,
    val minimum: Float = .2f,
    val weatherDimming: Boolean = true,
    val hiddenInRain: Boolean = false,
)

enum class Motion { FIXED, DAY, PERIOD, SINE, EARTH_POSITION }
data class Angle(
    val offset: Float = 0f,
    val motion: Motion = Motion.FIXED,
    val multiplier: Float = 1f,
    val period: Float = 1f,
    val divisor: Float = 1f,
)
sealed interface SkyTransform {
    data class Rotate(val angle: Angle, val x: Float, val y: Float, val z: Float) : SkyTransform
    data class Scale(val x: Float, val y: Float = x, val z: Float = x) : SkyTransform
    data class Translate(val x: Float, val y: Float, val z: Float) : SkyTransform
}

enum class ImageLight { CONSTANT, STARS, SUN, STORM, TITAN }

/**
 * How 1.12 blended an image. The GalaxySpace bodies were mostly drawn with blending off and an alpha test, so they are
 * opaque while their alpha is at least 0.1 and gone below it; some were left with the additive function of the sun.
 */
enum class Blend { OPAQUE, ADDITIVE, NORMAL }
enum class SpecialDrawing { NONE, PHOBOS, EUROPA, GANYMEDE, CALLISTO, ENCELADUS, TRITON, PROXIMA, VENUS, OVERWORLD }
data class Atmosphere(val size: Float, val color: SkyColor, val light: ImageLight = ImageLight.CONSTANT, val offset: Float = 0f)
data class SkyImage(
    val texture: Identifier,
    val size: Float,
    val transforms: List<SkyTransform>,
    val body: String? = null,
    val alpha: Float = 1f,
    val light: ImageLight = ImageLight.CONSTANT,
    val tint: Float = 1f,
    val shadow: Float = 0f,
    val atmosphere: Atmosphere? = null,
    val clearWeatherOnly: Boolean = false,
    val blend: Blend = Blend.OPAQUE,
)

enum class Clouds { NONE, VANILLA, BASE, LAYERED }

/** AsmodeusCore's CustomCloudRender: a base layer and one more at each of [levels] (times 5 when fancy), tinted [color]. */
data class CloudLayers(val levels: List<Float> = listOf(1f), val color: SkyColor = rgb(150, 150, 150), val speed: Float = 1f)
enum class Weather { NONE, VANILLA, DUST, TITAN, VENUS }
enum class FogDensity { NONE, MARS, TITAN, PROXIMA, BARNARDA_C1, TAUCETI_F }
data class SkyProfile(
    val skyClass: String,
    val worldClass: String,
    val sun: Sun,
    val sky: ColorCurve = ColorCurve(),
    val fog: ColorCurve = ColorCurve(),
    val stars: Stars = Stars(),
    val images: List<SkyImage> = emptyList(),
    val backgrounds: Boolean = true,
    val alwaysLitBackgrounds: Boolean = false,
    val planetBelow: Boolean = true,
    val atmosphere: Atmosphere? = null,
    val clouds: Clouds = Clouds.NONE,
    val cloudHeight: Float = Float.NaN,
    val cloudLayers: CloudLayers = CloudLayers(),
    val weather: Weather = Weather.NONE,
    val density: FogDensity = FogDensity.NONE,
    val special: SpecialDrawing = SpecialDrawing.NONE,
    val fixedAngle: Float? = null,
    val vanillaSky: Boolean = false,
    val sideSun: Boolean = false,
)

fun rgb(r: Int, g: Int, b: Int, scale: Float = 1f) = SkyColor(r / 255f * scale, g / 255f * scale, b / 255f * scale)

object SkyData {
    val blankSun = texture("gui/celestialbodies/sun_blank.png")
    val whiteSun = texture("gui/celestialbodies/white.png")
    val pumpkinSun = texture("environment/pumkinsun.png")
    val cloudTexture = Identifier.withDefaultNamespace("textures/environment/clouds.png")
    val rainTexture = texture("misc/rain_venus.png")
    val dustTexture = texture("environment/dust_particles.png")

    val backgrounds = listOf(
        background("lmc", 15f, -150f, 20f), background("smc", 5f, 88f, -40f),
        background("andromeda_ac", 3f, -70f, -150f, 20f), background("barnardaloop", 40f, 35f, -120f),
        background("eta_carinae", 20f, 35f, 120f), background("pleiades", 6f, -75f, 120f),
        background("triangulum", 2f, 50f, -160f, -55f),
    )
    val galaxy = (0..5).map { i ->
        SkyImage(texture("environment/background/milky_way/milky_way_${i + 1}.png"),
            if (i == 2 || i == 4) 60.2f else 60f,
            listOf(y(45f), y((-4f + 62f * i + 50f) % 360f), x(-90f)), blend = Blend.ADDITIVE)
    }

    val profiles: Map<String, SkyProfile> = linkedMapOf(
        "moon" to profile("Moon", Sun(6f, whiteSun),
            images = listOf(body("overworld", 14f, listOf(scale(.6f), rotate(Angle(motion = Motion.EARTH_POSITION), 1f, 0f, 0f)),
                atmosphere = Atmosphere(13.2f, rgb(88, 122, 180, .59f)))),
            alwaysLitBackgrounds = true, skyClass = "asmodeuscore.core.astronomy.sky.galacticraft.SkyProviderMoon"),
        "mars" to profile("Mars", Sun(17.5f, smooth = false, hiddenInRain = true),
            sky = ColorCurve(rgb(184, 134, 86)), fog = ColorCurve(rgb(210, 170, 129)), stars = Stars(.5f, .1f),
            images = listOf(
                body("phobos", 3.5f, listOf(scale(.8f), dayZ(), z(80f), x(40f)), light = ImageLight.STORM, blend = Blend.ADDITIVE),
                body("deimos", 1.5f, listOf(scale(.8f), dayZ(), z(80f), x(40f), scale(.8f), x(-80f), z(140f)), light = ImageLight.STORM,
                    blend = Blend.ADDITIVE)),
            density = FogDensity.MARS, weather = Weather.DUST,
            atmosphere = Atmosphere(801f, rgb(160, 120, 120), ImageLight.SUN, -.2f)),
        "venus" to profile("Venus", Sun(30f / .745f, texture("gui/planets/atmosphericsun.png"), rgb(255, 194, 180), smooth = false),
            sky = ColorCurve(rgb(255, 207, 81), night = rgb(118, 89, 21)),
            fog = ColorCurve(rgb(203, 147, 0), night = rgb(131, 108, 46)), stars = Stars(.75f, 0f, 35000, 1),
            backgrounds = false, planetBelow = false, clouds = Clouds.LAYERED, cloudHeight = 128f,
            cloudLayers = CloudLayers(listOf(1f, 4f, 8f), rgb(81, 61, 0), 3f), weather = Weather.VENUS, special = SpecialDrawing.VENUS,
            skyClass = "micdoodle8.mods.galacticraft.planets.venus.client.SkyProviderVenus"),
        "mercury" to profile("Mercury", Sun(20.5f, blankSun, expandAura = 32f, darken = 1.25f),
            images = listOf(body("venus", .5f, listOf(scale(.6f), rotate(-180f, 50f, 1f, 0f), rotate(90f, 190f, 50f, 0f))))),
        "ceres" to profile("Ceres", Sun(4.5f, blankSun), images =
            (0..2).map { i -> SkyImage(texture("environment/background/meteorpole.png"), 80f * i,
                listOf(scale(.8f, .6f, .8f), z(-90f), dayZ()), alpha = .4f, blend = Blend.ADDITIVE) } + listOf(
                body("jupiter", 5f, listOf(scale(.8f, .6f, .8f), x(90f), dayY()), tint = .2f,
                    atmosphere = Atmosphere(4.5f, rgb(120, 110, 120, .3f))),
                body("mars", 1f, listOf(scale(.8f, .6f, .8f), x(30f), dayZ(), z(188f)), tint = .2f))),
        "pluto" to profile("Pluto", Sun(.4f, blankSun, expandAura = -4f, smooth = false, darken = 1.25f, daylight = 1.2f, multiplier = .25f, minimum = 0f,
            weatherDimming = false),
            sky = ColorCurve(rgb(12, 12, 12)), fog = ColorCurve(rgb(32, 32, 32)),
            images = listOf(body("charon", 20f, listOf(scale(.6f), rotate(-180f, 50f, 1f, 0f), x(25f))))),
        "haumea" to profile("Haumea", Sun(.35f, blankSun, expandAura = -4f, smooth = false, darken = 1.25f, daylight = 1.2f, multiplier = .15f,
            minimum = 0f, weatherDimming = false),
            stars = Stars(1f, .4f), images = listOf(SkyImage(texture("gui/celestialbodies/sol/haumea_rings.png"), 500f,
                listOf(scale(.8f, .6f, .8f), x(80f), dayY()), body = "haumea", light = ImageLight.STARS, blend = Blend.ADDITIVE))),
        "phobos" to profile("Phobos", Sun(5.2f, blankSun, darken = 1.25f, daylight = 1.2f, multiplier = .9f, minimum = 0f, weatherDimming = false),
            images = listOf(
                body("overworld", .8f, listOf(y(40f), dayX(-1f)), light = ImageLight.STARS),
                body("deimos", 4f, listOf(dayY(.25f), x(95f), z(10f)), light = ImageLight.STARS),
                body("mars", 60f, listOf(y(90f), x(90f)), shadow = .4f),
                SkyImage(texture("gui/celestialbodies/mars.png"), 0f, listOf(y(90f), x(90f)), body = "mars", alpha = 0f,
                    atmosphere = Atmosphere(52f, rgb(30, 40, 40), ImageLight.STARS, .9f))), special = SpecialDrawing.PHOBOS),
        "io" to profile("Io", Sun(4.5f, blankSun), images = listOf(
            body("europa", 1.5f, listOf(scale(.6f), periodY(.5f), x(-100f))),
            body("ganymede", 1f, listOf(scale(.6f), periodY(1f), x(-95f))),
            body("callisto", .8f, listOf(scale(.6f), y(-44f), periodY(2f), x(-105f))),
            body("jupiter", 80f, listOf(y(-180f), x(95f)), atmosphere = Atmosphere(72f, rgb(120, 110, 120, .8f))))),
        "europa" to profile("Europa", Sun(4.5f, blankSun), stars = Stars(1.5f, .4f), images = listOf(
            body("ganymede", 1.5f, listOf(scale(.8f), periodY(.5f), x(100f))),
            body("callisto", .8f, listOf(scale(.8f), periodY(2f), x(100f))),
            body("jupiter", 60f, listOf(scale(.8f), x(90f)), atmosphere = Atmosphere(52f, rgb(120, 110, 120, .9f))),
            body("io", 2f, listOf(scale(.8f), sineY(40f, 10f), x(100f)))), special = SpecialDrawing.EUROPA),
        "ganymede" to profile("Ganymede", Sun(4.5f, blankSun), images = listOf(
            body("callisto", 1.8f, listOf(scale(.8f), dayY(.5f), x(100f))),
            body("jupiter", 40f, listOf(scale(.8f), x(90f)), atmosphere = Atmosphere(33f, rgb(120, 110, 120, .9f))),
            body("io", 1f, listOf(scale(.8f), sineY(25f, 40f), x(100f))),
            body("europa", 1.5f, listOf(scale(.8f), sineY(25f, 40f, 15f), x(85f)))), special = SpecialDrawing.GANYMEDE),
        "callisto" to profile("Callisto", Sun(4.5f, blankSun), images = listOf(
            body("jupiter", 20f, listOf(x(90f)), light = ImageLight.STARS),
            body("europa", 1f, listOf(sineY(15f, 40f), x(100f)), light = ImageLight.STARS),
            body("ganymede", 1.5f, listOf(sineY(15f, 40f, 15f), x(85f)), light = ImageLight.STARS)), special = SpecialDrawing.CALLISTO),
        "enceladus" to profile("Enceladus", Sun(3f, blankSun), images = listOf(
            body("titan", .5f, listOf(scale(.6f), z(5f), dayY(.5f), x(-110f))),
            body("saturn", 50f, listOf(scale(.6f), x(270f), dayY(-1f, 90f))),
            SkyImage(texture("gui/celestialbodies/sol/saturn_rings.png"), 125f,
                listOf(scale(.6f), x(270f), dayY(-1f, 90f)), body = "saturn", alpha = .6f, blend = Blend.NORMAL)), special = SpecialDrawing.ENCELADUS),
        "titan" to profile("Titan", Sun(4f, aura = rgb(255, 194, 180), smooth = false),
            sky = ColorCurve(rgb(204, 121, 53), rainDarkening = .25f), fog = ColorCurve(rgb(224, 174, 132), constant = true),
            backgrounds = false, images = listOf(
                body("saturn", 20f, listOf(scale(.6f), x(240f), z(330f), dayY(-1f)), light = ImageLight.TITAN, blend = Blend.NORMAL),
                SkyImage(texture("gui/celestialbodies/sol/saturn_rings.png"), 50f,
                    listOf(scale(.6f), x(240f), z(330f), dayY(-1f)), body = "saturn", light = ImageLight.TITAN, blend = Blend.NORMAL)),
            clouds = Clouds.VANILLA, cloudHeight = 180f, weather = Weather.TITAN, density = FogDensity.TITAN),
        "miranda" to profile("Miranda", Sun(3.5f, blankSun, darken = 1.25f, daylight = 1.2f, multiplier = .35f, minimum = 0f, weatherDimming = false),
            images = listOf(
            body("uranus", 40f, listOf(x(100f)), atmosphere = Atmosphere(34f, rgb(120, 160, 180, .9f))),
            SkyImage(texture("gui/celestialbodies/uranus_rings.png"), 106f,
                listOf(scale(.6f, 1f, 1f), x(100f), SkyTransform.Translate(50f, 0f, 13.5f)), body = "uranus"))),
        "triton" to profile("Triton", Sun(1.2f, blankSun, darken = 1.25f, daylight = 1.2f, multiplier = .35f, minimum = 0f, weatherDimming = false),
            fog = ColorCurve(rgb(104, 104, 104)), images = listOf(body("neptune", 10f, listOf(x(100f), y(20f), z(60f)),
                atmosphere = Atmosphere(8.5f, rgb(120, 160, 180, .9f)))), special = SpecialDrawing.TRITON),
        "asteroids" to profile("Asteroids", Sun(4.5f, whiteSun), stars = Stars(0f, 1f), planetBelow = false,
            images = listOf(body("ceres", 4.5f, listOf(scale(.6f), rotate(-170f, 50f, 1f, 0f), rotate(90f, 190f, 50f, 0f), y(80f)))),
            skyClass = "asmodeuscore.core.astronomy.sky.galacticraft.SkyProviderAsteroids", fixedAngle = .25f, sideSun = true),
        "kuiper_belt" to profile("KuiperBelt", Sun(.4f, blankSun, expandAura = -4f, darken = 1.25f, daylight = 1.2f, multiplier = 1f, minimum = 0f,
            weatherDimming = false),
            planetBelow = false, fixedAngle = .22f),
        "proxima_b" to profile("Proxima_B", Sun(8.5f, texture("gui/celestialbodies/proxima/proxima.png"), rgb(255, 121, 0), 25f,
            smooth = false, daylight = 1.2f, minimum = 0f, weatherDimming = false, hiddenInRain = true),
            sky = ColorCurve(rgb(226, 145, 90), .5f), fog = ColorCurve(rgb(226, 145, 90), .7f), stars = Stars(.1f, .1f),
            images = listOf(
                body("centauri_a", 1.2f, listOf(dayZ(), y(-90f), x(182f), z(60f)), light = ImageLight.SUN, clearWeatherOnly = true),
                body("centauri_b", 1f, listOf(dayZ(), y(-90f), x(180f), z(69f)), light = ImageLight.SUN, clearWeatherOnly = true)),
            clouds = Clouds.VANILLA, cloudHeight = 180f, weather = Weather.VANILLA,
            density = FogDensity.PROXIMA, special = SpecialDrawing.PROXIMA),
        "barnarda_c" to barnarda(false),
        "barnarda_c1" to barnarda(true),
        "tauceti_f" to profile("TauCeti_F", Sun(4f, texture("gui/celestialbodies/tauceti/tauceti.png"), rgb(254, 230, 8), smooth = false,
            daylight = 1.2f, minimum = 0f, weatherDimming = false),
            sky = ColorCurve(rgb(101, 146, 205), .8f, rainyColor = rgb(47, 47, 47)), fog = ColorCurve(rgb(140, 167, 207)), stars = Stars(.5f, 0f),
            atmosphere = Atmosphere(801f, rgb(120, 120, 160), ImageLight.SUN, .2f), clouds = Clouds.LAYERED, cloudHeight = 180f,
            weather = Weather.VANILLA, density = FogDensity.TAUCETI_F),
    )

    /** Vanilla's moon in [phase]. */
    fun moonTexture(phase: MoonPhase): Identifier =
        Identifier.withDefaultNamespace("textures/environment/celestial/moon/${phase.serializedName}.png")

    /** The sky of [level], a body dimension named like its profile, or null for dimensions with skies of their own. */
    fun profile(level: Level): SkyProfile? = level.dimension().identifier().takeIf { it.namespace == Foundation.ID }?.let { profiles[it.path] }

    /** AsmodeusCore's SkyProviderOverworld, which drew the Overworld sky at every height: vanilla colors, a smaller sun without auras, the moon, the galaxy at night and the Earth below. */
    val overworld = SkyProfile("asmodeuscore.core.astronomy.sky.galacticraft.SkyProviderOverworld", "WorldProviderSurface",
        Sun(19.5f, aura = null, smooth = false), stars = Stars(.5f, 0f, layers = 2),
        atmosphere = Atmosphere(801f, rgb(120, 120, 160), ImageLight.SUN, .2f), special = SpecialDrawing.OVERWORLD, vanillaSky = true)

    private fun barnarda(moon: Boolean) = profile(if (moon) "Barnarda_C1" else "Barnarda_C",
        Sun(4f, texture("gui/celestialbodies/barnards/barnarda_a.png"), rgb(255, 121, 0), smooth = false,
            daylight = if (moon) 1f else 1.2f, minimum = if (moon) .2f else 0f, weatherDimming = moon),
        sky = if (moon) ColorCurve(rgb(161, 146, 175), .5f) else ColorCurve(rgb(61, 86, 175), .5f, rainyColor = rgb(47, 47, 47)),
        fog = ColorCurve(if (moon) rgb(160, 167, 190) else rgb(140, 167, 207)), stars = Stars(.5f, 0f),
        images = listOf(
            body(if (moon) "barnarda_c" else "barnarda_c1", if (moon) 15.5f else 5.5f,
                listOf(periodZ(1f)), shadow = .55f, clearWeatherOnly = true),
            body("barnarda_c2", 2.5f, listOf(y(10f), x(40f), periodZ(1.2f, 80f)), alpha = .4f, clearWeatherOnly = true),
            SkyImage(texture("gui/celestialbodies/barnards/barnarda_c.png"), 0f,
                listOf(y(-90f), periodX(1f)), body = "barnarda_c", alpha = 0f, clearWeatherOnly = true,
                atmosphere = Atmosphere(if (moon) 15.2f else 5.2f, if (moon) rgb(61, 86, 175, .9f) else rgb(120, 160, 180, .9f)))),
        atmosphere = Atmosphere(801f, if (moon) rgb(161, 146, 175) else rgb(61, 86, 175), ImageLight.STARS, .5f),
        clouds = if (moon) Clouds.NONE else Clouds.BASE, cloudHeight = if (moon) Float.NaN else 180f,
        weather = if (moon) Weather.NONE else Weather.VANILLA,
        density = if (moon) FogDensity.BARNARDA_C1 else FogDensity.NONE)

    private fun profile(
        name: String, sun: Sun, sky: ColorCurve = ColorCurve(), fog: ColorCurve = ColorCurve(), stars: Stars = Stars(),
        images: List<SkyImage> = emptyList(), backgrounds: Boolean = true, alwaysLitBackgrounds: Boolean = false,
        planetBelow: Boolean = true, atmosphere: Atmosphere? = null, clouds: Clouds = Clouds.NONE, cloudHeight: Float = Float.NaN,
        cloudLayers: CloudLayers = CloudLayers(), weather: Weather = Weather.NONE, density: FogDensity = FogDensity.NONE,
        special: SpecialDrawing = SpecialDrawing.NONE, skyClass: String = "SkyProvider$name", fixedAngle: Float? = null, sideSun: Boolean = false,
    ) = SkyProfile(skyClass, "WorldProvider$name" + if (name in setOf("Mars", "Haumea", "Europa", "Enceladus", "Triton", "Proxima_B", "Barnarda_C",
        "Barnarda_C1", "TauCeti_F")) "_WE" else "",
        sun, sky, fog, stars, images, backgrounds, alwaysLitBackgrounds,
        planetBelow, atmosphere, clouds, cloudHeight, cloudLayers, weather, density, special, fixedAngle, sideSun = sideSun)

    private fun body(id: String, size: Float, transforms: List<SkyTransform>, alpha: Float = 1f, light: ImageLight = ImageLight.CONSTANT,
        tint: Float = 1f, shadow: Float = 0f, atmosphere: Atmosphere? = null, clearWeatherOnly: Boolean = false, blend: Blend = Blend.OPAQUE) =
        SkyImage(bodyTexture(id), size, transforms, id, alpha, light, tint, shadow, atmosphere, clearWeatherOnly, blend)

    fun bodyTexture(id: String): Identifier = texture("gui/celestialbodies/" + when (id) {
        "overworld" -> "earth"
        "sun", "moon", "mars", "venus", "saturn", "uranus", "neptune" -> id
        "centauri_a", "centauri_b" -> "acentauri/$id"
        "barnarda_c", "barnarda_a" -> "barnards/$id"
        "barnarda_c1", "barnarda_c2" -> "barnards/moons/$id"
        "proxima_b" -> "proxima/$id"
        "tauceti_f" -> "tauceti/$id"
        "phobos", "deimos", "io", "europa", "ganymede", "callisto", "titan", "enceladus", "miranda", "triton", "charon" -> "sol/moons/$id"
        else -> "sol/$id"
    } + ".png")

    private fun background(id: String, size: Float, yaw: Float, pitch: Float, roll: Float = 0f) =
        SkyImage(texture("environment/background/$id.png"), size, listOf(y(yaw), x(pitch), z(roll)), blend = Blend.ADDITIVE)
    private fun texture(path: String) = Foundation.id("textures/$path")
    private fun scale(x: Float, y: Float = x, z: Float = x) = SkyTransform.Scale(x, y, z)
    private fun rotate(angle: Float, x: Float, y: Float, z: Float) = rotate(Angle(angle), x, y, z)
    private fun rotate(angle: Angle, x: Float, y: Float, z: Float) = SkyTransform.Rotate(angle, x, y, z)
    private fun x(angle: Float) = rotate(angle, 1f, 0f, 0f)
    private fun y(angle: Float) = rotate(angle, 0f, 1f, 0f)
    private fun z(angle: Float) = rotate(angle, 0f, 0f, 1f)
    private fun dayX(multiplier: Float = 1f) = rotate(Angle(motion = Motion.DAY, multiplier = multiplier), 1f, 0f, 0f)
    private fun dayY(multiplier: Float = 1f, offset: Float = 0f) = rotate(Angle(offset, Motion.DAY, multiplier), 0f, 1f, 0f)
    private fun dayZ() = rotate(Angle(motion = Motion.DAY), 0f, 0f, 1f)
    private fun periodX(period: Float) = rotate(Angle(motion = Motion.PERIOD, period = period), 1f, 0f, 0f)
    private fun periodY(period: Float) = rotate(Angle(motion = Motion.PERIOD, period = period), 0f, 1f, 0f)
    private fun periodZ(period: Float, offset: Float = 0f) = rotate(Angle(offset, Motion.PERIOD, period = period), 0f, 0f, 1f)
    private fun sineY(amplitude: Float, divisor: Float, offset: Float = 0f) = rotate(Angle(offset, Motion.SINE, amplitude, divisor = divisor), 0f, 1f, 0f)
}
