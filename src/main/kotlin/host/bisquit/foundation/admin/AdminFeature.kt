package host.bisquit.foundation.admin

import host.bisquit.foundation.admin.test.AdminGameTests
import host.bisquit.foundation.admin.test.ConfigGameTests
import host.bisquit.foundation.core.Feature
import net.neoforged.bus.api.EventPriority
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.ModLoadingContext
import net.neoforged.fml.config.ModConfig
import net.neoforged.neoforge.common.NeoForge

object AdminFeature : Feature {
    override fun register(modBus: IEventBus) {
        val container = ModLoadingContext.get().activeContainer
        container.registerConfig(ModConfig.Type.SERVER, AdminConfig.SERVER_SPEC)
        container.registerConfig(ModConfig.Type.CLIENT, AdminConfig.CLIENT_SPEC)
        container.registerConfig(ModConfig.Type.COMMON, AdminConfig.COMMON_SPEC)
        MinerCounts.register(modBus)
        QuickCraftingRecipe.register.register(modBus)
        ConfigIngredient.register.register(modBus)
        AdvancedRocketLootCondition.register.register(modBus)
        modBus.addListener(ConfigIngredient::onCreativeContents)
        NeoForge.EVENT_BUS.addListener(AdminCommands::register)
        NeoForge.EVENT_BUS.addListener(AdminCommands::onLogout)
        NeoForge.EVENT_BUS.addListener(GearSaves::onLogin)
        NeoForge.EVENT_BUS.addListener(MinerCounts::onLogin)
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, MinerCounts::onClone)
        NeoForge.EVENT_BUS.addListener(AdminRules::onEntityJoin)
        NeoForge.EVENT_BUS.addListener(AdminRules::onDrops)
        NeoForge.EVENT_BUS.addListener(AdminRules::onSpawns)
        NeoForge.EVENT_BUS.addListener(ChallengeStart::onLogin)
    }

    override val gameTests = listOf(AdminGameTests::class.java, ConfigGameTests::class.java)
}
