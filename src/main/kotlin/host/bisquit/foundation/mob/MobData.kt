package host.bisquit.foundation.mob

import host.bisquit.foundation.core.datagen.ExtraTags
import net.minecraft.tags.EntityTypeTags

object MobData {
    fun registerTags() {
        ExtraTags.entity(EntityTypeTags.ZOMBIES, "evolved_zombie")
        ExtraTags.entity(EntityTypeTags.SKELETONS, "evolved_skeleton")
        ExtraTags.entity(EntityTypeTags.ARTHROPOD, "evolved_spider", "sludgeling", "juicer")
        ExtraTags.entity(EntityTypeTags.CAN_BREATHE_UNDER_WATER, "sludgeling", "juicer")
        ExtraTags.entity(EntityTypeTags.DISMOUNTS_UNDERWATER, "evolved_spider")
        ExtraTags.entity(EntityTypeTags.IMPACT_PROJECTILES, "ice_spike")
        ExtraTags.entity(EntityTypeTags.FALL_DAMAGE_IMMUNE, "evolved_cold_blaze")
    }
}
