package host.bisquit.foundation.beam

import host.bisquit.foundation.Foundation
import net.minecraft.core.registries.Registries
import net.minecraft.data.CachedOutput
import net.minecraft.data.DataProvider
import net.minecraft.data.PackOutput
import net.minecraft.resources.ResourceKey
import net.minecraft.world.damagesource.DamageScaling
import net.minecraft.world.damagesource.DamageType
import net.minecraft.world.damagesource.DamageTypes
import net.neoforged.neoforge.data.event.GatherDataEvent

internal object BeamDamage {
    val LASER = ResourceKey.create(Registries.DAMAGE_TYPE, Foundation.id("laser_turret"))

    fun generate(event: GatherDataEvent) {
        val path = event.generator.packOutput.createPathProvider(PackOutput.Target.DATA_PACK, "damage_type").json(LASER.identifier())
        event.generator.addProvider(event.includeServer(), object : DataProvider {
            override fun getName() = "Beam damage"
            override fun run(output: CachedOutput) = event.lookupProvider.thenCompose { registries ->
                val ordinary = registries.lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DamageTypes.CACTUS).value()
                DataProvider.saveStable(output, registries, DamageType.DIRECT_CODEC, DamageType("foundation.laser_turret", DamageScaling.NEVER,
                    ordinary.exhaustion()), path)
            }
        })
    }
}
