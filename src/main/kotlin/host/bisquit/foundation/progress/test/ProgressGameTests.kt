package host.bisquit.foundation.progress.test

import com.mojang.authlib.GameProfile
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.progress.ProgressTriggers
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.server.level.ClientInformation
import net.minecraft.server.level.ServerPlayer
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import java.util.UUID

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object ProgressGameTests {
    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun everyConvertedAdvancementLoadsWithItsParent(helper: GameTestHelper) {
        val manager = helper.level.server.advancements
        for ((id, parent) in convertedAdvancements) {
            val holder = requireNotNull(manager.get(Foundation.id(id))) { "Advancement $id did not load" }
            val expectedParent = parent?.let(Foundation::id)
            helper.assertTrue(holder.value().parent().orElse(null) == expectedParent, "$id has the wrong parent")
            helper.assertTrue(manager.tree().get(holder) != null, "$id is missing from the advancement tree")
            if (expectedParent != null) {
                helper.assertTrue(manager.get(expectedParent) != null, "$id has an unloaded parent: $parent")
            }
        }
        helper.succeed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun customTriggersGrantTheirAdvancements(helper: GameTestHelper) {
        val manager = helper.level.server.advancements
        val player = ServerPlayer(
            helper.level.server, helper.level,
            GameProfile(UUID.randomUUID(), "progress-test"), ClientInformation.createDefault(),
        )
        val triggers = listOf(
            "galacticraft/launch_rocket" to ProgressTriggers::rocketLaunched,
            "galacticraft/moon_dungeon" to ProgressTriggers::moonBossFound,
            "galacticraft/create_space_station" to ProgressTriggers::spaceStationCreated,
        )
        try {
            for ((id, fire) in triggers) {
                val holder = requireNotNull(manager.get(Foundation.id(id))) { "Advancement $id did not load" }
                helper.assertTrue(!player.advancements.getOrStartProgress(holder).isDone, "$id was already granted")
                fire(player)
                helper.assertTrue(player.advancements.getOrStartProgress(holder).isDone, "Custom trigger did not grant $id")
            }
        } finally {
            player.advancements.stopListening()
        }
        helper.succeed()
    }
}
