package host.bisquit.foundation.machine

import net.minecraft.nbt.CompoundTag
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** A `by saved(...)` property of a [MachineBlockEntity]: saved under its name and synced to open screens as 32 bits. */
sealed class MachineField<T>(initial: T) : ReadWriteProperty<MachineBlockEntity, T> {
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
    abstract fun save(tag: CompoundTag)
    protected abstract fun read(tag: CompoundTag)

    fun load(tag: CompoundTag) {
        if (tag.contains(name)) read(tag)
    }

    class IntField(initial: Int) : MachineField<Int>(initial) {
        override var bits by ::value
        override fun save(tag: CompoundTag) = tag.putInt(name, value)
        override fun read(tag: CompoundTag) {
            value = tag.getInt(name)
        }
    }

    class FloatField(initial: Float) : MachineField<Float>(initial) {
        override var bits: Int
            get() = value.toRawBits()
            set(bits) {
                value = Float.fromBits(bits)
            }

        override fun save(tag: CompoundTag) = tag.putFloat(name, value)
        override fun read(tag: CompoundTag) {
            value = tag.getFloat(name)
        }
    }

    class BooleanField(initial: Boolean) : MachineField<Boolean>(initial) {
        override var bits: Int
            get() = if (value) 1 else 0
            set(bits) {
                value = bits != 0
            }

        override fun save(tag: CompoundTag) = tag.putBoolean(name, value)
        override fun read(tag: CompoundTag) {
            value = tag.getBoolean(name)
        }
    }
}
