package host.bisquit.foundation.display

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import java.util.UUID

internal data class TelemetryPortrait(val type: ResourceLocation, val id: UUID, val baby: Boolean, val pitch: Float) {
    fun save() = CompoundTag().apply {
        putString("Type", this@TelemetryPortrait.type.toString())
        putUUID("Id", this@TelemetryPortrait.id)
        putBoolean("Baby", baby)
        putFloat("Pitch", pitch)
    }

    companion object {
        fun of(entity: Entity) = TelemetryPortrait(BuiltInRegistries.ENTITY_TYPE.getKey(entity.type), entity.uuid,
            (entity as? LivingEntity)?.isBaby == true, entity.xRot)

        fun load(tag: CompoundTag): TelemetryPortrait? {
            val type = ResourceLocation.tryParse(tag.getString("Type")) ?: return null
            if (!tag.hasUUID("Id")) return null
            return TelemetryPortrait(type, tag.getUUID("Id"), tag.getBoolean("Baby"), tag.getFloat("Pitch"))
        }
    }
}
