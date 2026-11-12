package host.bisquit.foundation.display

import host.bisquit.foundation.utility.TelemetryData
import net.minecraft.network.chat.Component

internal object TelemetryText {
    const val COLOR = 0xFFF0D8FF.toInt()

    /** The name and five fixed rows used by GameScreenText; empty rows keep their place. */
    fun lines(data: TelemetryData, time: Long = 0): List<Component> {
        val rows = MutableList<Component>(6) { Component.empty() }
        if (data.name.isEmpty()) {
            rows[1] = text("nolink")
            if (data.unitPresent) return rows
            val clock = ((time + 6000L) % 24000L) * 360 / 100
            rows[3] = Component.literal("%02d:%02d:%02d".format(clock / 3600, clock / 60 % 60, clock % 60))
            return rows
        }
        rows[0] = Component.literal(data.name)
        if (data.fuel >= 0) {
            rows[2] = when {
                data.countdown == 400 -> text("on_launchpad")
                data.countdown > 0 -> label("countdown", (data.countdown / 20).toString())
                else -> text("launched")
            }
            rows[3] = label("height", data.position.y.toInt().toString())
            rows[4] = speed(data.speed)
            rows[5] = label("fuel", "${data.fuel}%")
        } else if (data.healthPercent >= 0) {
            rows[1] = if (data.hurtTime > 0) text("ouch") else Component.empty()
            rows[2] = label("health", "${data.healthPercent}%")
            rows[3] = Component.literal("${data.pulse} ").append(text("bpm"))
            if (data.food >= 0) rows[4] = label("food", "${data.food}%")
            if (data.oxygenLeft >= 0) {
                val oxygen = data.oxygenPacked / 4096 + data.oxygenPacked % 4096
                rows[5] = if (oxygen == 180 || oxygen == 90) label("oxygen", "OK")
                else label("oxygen", "${oxygen * 9 / 20}.${oxygen * 9 % 20 / 2}").append(text("seconds"))
            }
        } else rows[3] = speed(data.speed)
        return rows
    }

    private fun speed(blocksPerTick: Double): Component {
        val hundredths = (blocksPerTick * 2000).toInt()
        return label("speed", "%d.%02d ".format(hundredths / 100, hundredths % 100)).append(text("velocity_unit"))
    }
    private fun label(key: String, value: String) = text(key).append(": ").append(value)
    private fun text(key: String) = Component.translatable("gui.foundation.display.$key")
}
