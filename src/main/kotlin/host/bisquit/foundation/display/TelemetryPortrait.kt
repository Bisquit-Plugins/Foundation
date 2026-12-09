package host.bisquit.foundation.display

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import net.minecraft.core.UUIDUtil
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import java.util.UUID

internal data class TelemetryPortrait(val type: Identifier, val id: UUID, val baby: Boolean, val pitch: Float) {
    companion object {
        val CODEC: Codec<TelemetryPortrait> = RecordCodecBuilder.create { instance ->
            instance.group(
                Identifier.CODEC.fieldOf("Type").forGetter(TelemetryPortrait::type),
                UUIDUtil.CODEC.fieldOf("Id").forGetter(TelemetryPortrait::id),
                Codec.BOOL.optionalFieldOf("Baby", false).forGetter(TelemetryPortrait::baby),
                Codec.FLOAT.optionalFieldOf("Pitch", 0f).forGetter(TelemetryPortrait::pitch),
            ).apply(instance, ::TelemetryPortrait)
        }

        fun of(entity: Entity) = TelemetryPortrait(BuiltInRegistries.ENTITY_TYPE.getKey(entity.type), entity.uuid,
            (entity as? LivingEntity)?.isBaby == true, entity.xRot)
    }
}
