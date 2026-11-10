package host.bisquit.space.mob

import host.bisquit.space.BisquitSpace
import net.minecraft.core.HolderLookup
import net.minecraft.data.tags.EntityTypeTagsProvider
import net.minecraft.tags.EntityTypeTags
import net.neoforged.neoforge.data.event.GatherDataEvent

object MobData {
    fun gather(event: GatherDataEvent) {
        event.generator.addProvider(event.includeServer(), object : EntityTypeTagsProvider(
            event.generator.packOutput, event.lookupProvider, BisquitSpace.ID, event.existingFileHelper,
        ) {
            override fun addTags(lookup: HolderLookup.Provider) {
                tag(EntityTypeTags.ZOMBIES).add(MobEntities.EVOLVED_ZOMBIE.get())
                tag(EntityTypeTags.SKELETONS).add(MobEntities.EVOLVED_SKELETON.get())
                tag(EntityTypeTags.ARTHROPOD).add(MobEntities.EVOLVED_SPIDER.get(), MobEntities.SLUDGELING.get(), MobEntities.JUICER.get())
                tag(EntityTypeTags.CAN_BREATHE_UNDER_WATER).add(MobEntities.SLUDGELING.get(), MobEntities.JUICER.get())
                tag(EntityTypeTags.DISMOUNTS_UNDERWATER).add(MobEntities.EVOLVED_SPIDER.get())
                tag(EntityTypeTags.IMPACT_PROJECTILES).add(MobEntities.ICE_SPIKE.get())
                tag(EntityTypeTags.FALL_DAMAGE_IMMUNE).add(MobEntities.EVOLVED_COLD_BLAZE.get())
            }
        })
    }
}
