package host.bisquit.foundation

import host.bisquit.foundation.compat.jei.JeiRecipes
import host.bisquit.foundation.compat.jei.RecipeCoverageGameTests
import host.bisquit.foundation.content.Modules
import host.bisquit.foundation.core.Features
import host.bisquit.foundation.core.datagen.DataGen
import host.bisquit.foundation.core.registry.CreativeTabs
import host.bisquit.foundation.core.registry.ModSounds
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.core.test.GameTests
import host.bisquit.foundation.core.test.GapsGameTests
import host.bisquit.foundation.core.test.PersistenceGameTests
import net.minecraft.resources.Identifier
import net.neoforged.fml.common.Mod
import net.neoforged.fml.loading.FMLEnvironment
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.Logger
import thedarkcolour.kotlinforforge.neoforge.forge.MOD_BUS

@Mod(Foundation.ID)
object Foundation {
    const val ID = "foundation"
    val LOGGER: Logger = LogManager.getLogger(ID)

    init {
        Modules.all.forEach { it.register(MOD_BUS) }
        CreativeTabs.register(MOD_BUS)
        ModSounds.register(MOD_BUS)
        Features.all.forEach { it.register(MOD_BUS) }
        JeiRecipes.register()
        if (FMLEnvironment.getDist().isClient) DataGen.register(MOD_BUS)
        GameTests.register(
            MOD_BUS,
            listOf(CoreGameTests::class.java, GapsGameTests::class.java, PersistenceGameTests::class.java, RecipeCoverageGameTests::class.java) +
                Modules.gameTests + Features.all.flatMap { it.gameTests },
        )
    }

    fun id(path: String): Identifier = Identifier.fromNamespaceAndPath(ID, path)
}
