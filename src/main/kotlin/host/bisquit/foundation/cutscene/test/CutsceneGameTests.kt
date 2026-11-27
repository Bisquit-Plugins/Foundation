package host.bisquit.foundation.cutscene.test

import com.mojang.authlib.GameProfile
import host.bisquit.foundation.Foundation
import host.bisquit.foundation.core.test.CoreGameTests
import host.bisquit.foundation.cutscene.Cutscene
import host.bisquit.foundation.cutscene.CutsceneFeature
import host.bisquit.foundation.world.travel.ArrivalVehicle
import host.bisquit.foundation.world.travel.Travel
import io.netty.channel.embedded.EmbeddedChannel
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.network.Connection
import net.minecraft.network.PacketSendListener
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.PacketFlow
import net.minecraft.server.level.ClientInformation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.CommonListenerCookie
import net.minecraft.server.network.ServerGamePacketListenerImpl
import net.minecraft.world.entity.Entity
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate
import java.util.UUID

@GameTestHolder(Foundation.ID)
@PrefixGameTestTemplate(false)
object CutsceneGameTests {
    private fun viewer(helper: GameTestHelper): ServerPlayer {
        val level = helper.level
        val profile = GameProfile(UUID.randomUUID(), "viewer")
        val player = ServerPlayer(level.server, level, profile, ClientInformation.createDefault())
        val connection = Connection(PacketFlow.SERVERBOUND).also { EmbeddedChannel(it) }
        object : ServerGamePacketListenerImpl(level.server, connection, player, CommonListenerCookie.createInitial(profile, false)) {
            override fun send(packet: Packet<*>, listener: PacketSendListener?) {}
        }
        player.moveTo(helper.absoluteVec(Vec3(8.5, 8.0, 8.5)))
        level.addNewPlayer(player)
        return player
    }

    private fun leave(player: ServerPlayer) {
        CutsceneFeature.finish(player)
        player.stopRiding()
        player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED)
    }

    @GameTest(template = CoreGameTests.EMPTY, timeoutTicks = 200)
    @JvmStatic
    fun landerHoldsWhileItsRiderWatches(helper: GameTestHelper) {
        val player = viewer(helper)
        val lander = requireNotNull(Travel.lander.get().create(helper.level))
        lander.moveTo(player.position())
        helper.level.addFreshEntity(lander)
        player.startRiding(lander, true)
        CutsceneFeature.play(player, Cutscene.MOON_FLIGHT)
        val start = lander.y
        helper.startSequence()
            .thenIdle(ArrivalVehicle.HOLD_TICKS + 10)
            .thenExecute {
                helper.assertTrue(lander.y == start && lander.tickCount < ArrivalVehicle.HOLD_TICKS,
                    "The lander holds in the sky while its rider watches, at ${lander.y} after ${lander.tickCount} ticks")
                helper.assertTrue(player.isNoGravity, "The viewer floats through the film")
                CutsceneFeature.finish(player)
                helper.assertFalse(player.isNoGravity, "The viewer falls again once the film ends")
            }
            .thenWaitUntil { helper.assertTrue(lander.tickCount > 5, "The lander's hold counts down once the film ends") }
            .thenExecute {
                lander.discard()
                leave(player)
            }
            .thenSucceed()
    }

    @GameTest(template = CoreGameTests.EMPTY)
    @JvmStatic
    fun viewerKeepsTheirOwnWeightlessness(helper: GameTestHelper) {
        val player = viewer(helper)
        try {
            player.isNoGravity = true
            CutsceneFeature.play(player, Cutscene.EARTH_RETURN)
            CutsceneFeature.play(player, Cutscene.MOON_FLIGHT)
            CutsceneFeature.finish(player)
            helper.assertTrue(player.isNoGravity, "A player who floated before the film still floats after it")
            helper.assertFalse(CutsceneFeature.watching(player), "The film is over")
        } finally {
            leave(player)
        }
        helper.succeed()
    }
}
