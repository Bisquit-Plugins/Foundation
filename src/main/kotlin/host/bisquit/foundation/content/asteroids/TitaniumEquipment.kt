package host.bisquit.foundation.content.asteroids

import host.bisquit.foundation.content.armorMaterial
import host.bisquit.foundation.content.repairsArmor
import host.bisquit.foundation.content.toolMaterial
import net.minecraft.tags.BlockTags

internal val titaniumTools = toolMaterial(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 760, 14f, 4f, 16)
internal val titaniumAxeTools = toolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 768, 5f, 2f, 8)
internal val titaniumArmor = armorMaterial("titanium", 26, listOf(5, 10, 7, 5), 20, toughness = 1f, repair = repairsArmor("titanium"))
