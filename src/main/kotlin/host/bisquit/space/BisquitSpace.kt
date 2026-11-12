package host.bisquit.space

import host.bisquit.space.compat.jei.RecipeCoverageGameTests
import host.bisquit.space.content.Modules
import host.bisquit.space.core.Features
import host.bisquit.space.core.datagen.DataGen
import host.bisquit.space.core.registry.CreativeTabs
import host.bisquit.space.core.registry.ModSounds
import host.bisquit.space.core.test.CoreGameTests
import host.bisquit.space.core.test.GapsGameTests
import host.bisquit.space.core.test.PersistenceGameTests
import net.minecraft.resources.ResourceLocation
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.event.RegisterGameTestsEvent
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.Logger
import thedarkcolour.kotlinforforge.neoforge.forge.MOD_BUS

@Mod(BisquitSpace.ID)
object BisquitSpace {
    const val ID = "bisquitspace"
    val LOGGER: Logger = LogManager.getLogger(ID)

    init {
        Modules.all.forEach { it.register(MOD_BUS) }
        CreativeTabs.register(MOD_BUS)
        ModSounds.register(MOD_BUS)
        Features.all.forEach { it.register(MOD_BUS) }
        MOD_BUS.addListener(DataGen::gather)
        MOD_BUS.addListener { event: RegisterGameTestsEvent -> 
            event.register(CoreGameTests::class.java)
            event.register(GapsGameTests::class.java)
            event.register(PersistenceGameTests::class.java)
            event.register(RecipeCoverageGameTests::class.java)
            Features.all.flatMap { it.gameTests }.forEach(event::register)
        }
    }

    fun id(path: String): ResourceLocation = ResourceLocation.fromNamespaceAndPath(ID, path)
}
