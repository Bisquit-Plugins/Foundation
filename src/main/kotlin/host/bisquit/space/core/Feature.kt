package host.bisquit.space.core

import net.neoforged.bus.api.IEventBus

/**
 * A self-contained system such as energy, oxygen or celestial bodies. Each lives in its own top-level
 * package with a `Feature` object listed in [Features], and wires itself up in [register]: its own
 * registries, event listeners, payloads, attachments and data generators.
 *
 * Client-only classes go in the feature's `client` package and must only be referenced from code
 * guarded by `FMLEnvironment.dist.isClient`, so a dedicated server never loads them.
 */
interface Feature {
    fun register(modBus: IEventBus)

    /** Classes holding this feature's `@GameTest` functions. */
    val gameTests: List<Class<*>> get() = emptyList()
}
