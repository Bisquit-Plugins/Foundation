package host.bisquit.foundation.beam

import com.google.gson.JsonObject
import host.bisquit.foundation.Foundation
import net.minecraft.core.registries.Registries
import net.minecraft.data.CachedOutput
import net.minecraft.data.DataProvider
import net.minecraft.data.PackOutput
import net.minecraft.resources.ResourceKey
import net.neoforged.neoforge.data.event.GatherDataEvent

internal object BeamDamage {
    val LASER = ResourceKey.create(Registries.DAMAGE_TYPE, Foundation.id("laser_turret"))

    fun generate(event: GatherDataEvent.Client) {
        event.createProvider(::LaserDamageType)
    }

    /** Unscaled damage with the exhaustion of ordinary contact damage. */
    private class LaserDamageType(output: PackOutput) : DataProvider {
        private val types = output.createPathProvider(PackOutput.Target.DATA_PACK, "damage_type")

        override fun run(cache: CachedOutput) = DataProvider.saveStable(cache, JsonObject().apply {
            addProperty("message_id", "foundation.laser_turret")
            addProperty("scaling", "never")
            addProperty("exhaustion", 0.1f)
        }, types.json(LASER.identifier()))

        override fun getName() = "Laser turret damage type"
    }
}
