package host.bisquit.foundation.tool

/** Sound transmission multiplier; non-positional audio and the wearer's receiver bypass the atmosphere. */
fun soundVolume(volume: Float, atmosphericVolume: Float, frequencyModule: Boolean, positional: Boolean = true, bothInAir: Boolean = false) =
    if (frequencyModule || !positional || bothInAir) volume else volume * atmosphericVolume
