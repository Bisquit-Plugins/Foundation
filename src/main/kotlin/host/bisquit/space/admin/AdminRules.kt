package host.bisquit.space.admin

import host.bisquit.space.boss.Boss
import net.minecraft.world.entity.ai.attributes.Attributes
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent

internal object AdminRules {
    /** Attribute suppliers are registered before server config loads. Scale each new boss once, before it joins. */
    fun onEntityJoin(event: EntityJoinLevelEvent) {
        val boss = event.entity as? Boss ?: return
        if (event.level.isClientSide || event.loadedFromDisk() || boss.persistentData.getBoolean("bisquitspace:scaled_health")) return
        val health = boss.getAttribute(Attributes.MAX_HEALTH) ?: return
        val fraction = boss.health / boss.maxHealth
        health.baseValue *= AdminConfig.bossHealthMultiplier.get()
        boss.health = boss.maxHealth * fraction
        boss.persistentData.putBoolean("bisquitspace:scaled_health", true)
    }
}
