package host.bisquit.foundation.mob.test

import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.util.ProblemReporter
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.storage.TagValueInput
import net.minecraft.world.level.storage.TagValueOutput

/** The entity's save as a tag, for tests that edit or round-trip it. */
internal fun Entity.savedTag(): CompoundTag =
    TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registryAccess()).also(::saveWithoutId).buildResult()

internal fun Entity.loadTag(tag: CompoundTag) = load(TagValueInput.create(ProblemReporter.DISCARDING, registryAccess(), tag))

internal fun BlockEntity.loadTag(tag: CompoundTag, registries: HolderLookup.Provider) =
    loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag))
