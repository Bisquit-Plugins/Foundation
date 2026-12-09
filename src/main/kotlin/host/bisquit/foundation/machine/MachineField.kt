package host.bisquit.foundation.machine

import com.mojang.serialization.Codec
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** A `by saved(...)` property of a [MachineBlockEntity]: saved under its name and synced to open screens as 32 bits. */
sealed class MachineField<T : Any>(initial: T, private val codec: Codec<T>) : ReadWriteProperty<MachineBlockEntity, T> {
    var value = initial
    lateinit var name: String
    internal var changed: () -> Unit = {}

    override fun getValue(thisRef: MachineBlockEntity, property: KProperty<*>) = value

    override fun setValue(thisRef: MachineBlockEntity, property: KProperty<*>, value: T) {
        if (value == this.value) return
        this.value = value
        changed()
    }

    abstract var bits: Int

    fun save(output: ValueOutput) = output.store(name, codec, value)

    /** Reads the value if [input] holds it, so partial update packets leave other fields alone. */
    fun load(input: ValueInput) {
        input.read(name, codec).ifPresent { value = it }
    }

    class IntField(initial: Int) : MachineField<Int>(initial, Codec.INT) {
        override var bits by ::value
    }

    class FloatField(initial: Float) : MachineField<Float>(initial, Codec.FLOAT) {
        override var bits: Int
            get() = value.toRawBits()
            set(bits) {
                value = Float.fromBits(bits)
            }
    }

    class BooleanField(initial: Boolean) : MachineField<Boolean>(initial, Codec.BOOL) {
        override var bits: Int
            get() = if (value) 1 else 0
            set(bits) {
                value = bits != 0
            }
    }
}
