package host.bisquit.foundation.core.test

/**
 * The game test classes the server runs: those named in the `foundation.gameTests` system property by simple name,
 * comma separated, or all when it is unset. `tools/check.sh` sets it from `GAME_TESTS`.
 */
object GameTestSelection {
    private val classes = System.getProperty("foundation.gameTests").orEmpty().split(',').map(String::trim).filter(String::isNotEmpty).toSet()

    @JvmStatic
    fun accepts(type: Class<*>) = classes.isEmpty() || type.simpleName in classes
}
