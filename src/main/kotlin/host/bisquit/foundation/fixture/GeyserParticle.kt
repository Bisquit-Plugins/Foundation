package host.bisquit.foundation.fixture

import com.mojang.serialization.Codec
import com.mojang.serialization.codecs.RecordCodecBuilder
import host.bisquit.foundation.Foundation
import net.minecraft.core.particles.ParticleOptions
import net.minecraft.core.particles.ParticleType
import net.minecraft.core.registries.Registries
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.util.ExtraCodecs
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredRegister
import org.joml.Vector3f

data class GeyserParticle(val texture: Int, val age: Int, val gravity: Boolean, val color: Vector3f, val scale: Float, val speed: Float = 1f,
    val acid: Boolean = false) : ParticleOptions {
    override fun getType() = FixtureParticles.GAS.get()
    companion object {
        val CODEC = RecordCodecBuilder.mapCodec { instance ->
            instance.group(
                Codec.INT.fieldOf("texture").forGetter(GeyserParticle::texture),
                Codec.INT.fieldOf("age").forGetter(GeyserParticle::age),
                Codec.BOOL.fieldOf("gravity").forGetter(GeyserParticle::gravity),
                ExtraCodecs.VECTOR3F.xmap({ Vector3f(it) }, { it }).fieldOf("color").forGetter(GeyserParticle::color),
                Codec.FLOAT.fieldOf("scale").forGetter(GeyserParticle::scale),
                Codec.FLOAT.optionalFieldOf("speed", 1f).forGetter(GeyserParticle::speed),
                Codec.BOOL.optionalFieldOf("acid", false).forGetter(GeyserParticle::acid),
            ).apply(instance, ::GeyserParticle)
        }
        val STREAM_CODEC = object : StreamCodec<RegistryFriendlyByteBuf, GeyserParticle> {
            override fun decode(buffer: RegistryFriendlyByteBuf) = GeyserParticle(buffer.readVarInt(), buffer.readVarInt(), buffer.readBoolean(),
                Vector3f(buffer.readFloat(), buffer.readFloat(), buffer.readFloat()), buffer.readFloat(), buffer.readFloat(), buffer.readBoolean())
            override fun encode(buffer: RegistryFriendlyByteBuf, value: GeyserParticle) {
                buffer.writeVarInt(value.texture)
                buffer.writeVarInt(value.age)
                buffer.writeBoolean(value.gravity)
                buffer.writeFloat(value.color.x)
                buffer.writeFloat(value.color.y)
                buffer.writeFloat(value.color.z)
                buffer.writeFloat(value.scale)
                buffer.writeFloat(value.speed)
                buffer.writeBoolean(value.acid)
            }
        }
    }
}

object FixtureParticles {
    private val particles = DeferredRegister.create(Registries.PARTICLE_TYPE, Foundation.ID)
    val GAS = particles.register("geyser_gas") { -> object : ParticleType<GeyserParticle>(false) {
        override fun codec() = GeyserParticle.CODEC
        override fun streamCodec() = GeyserParticle.STREAM_CODEC
    } }
    fun register(bus: IEventBus) = particles.register(bus)
}
