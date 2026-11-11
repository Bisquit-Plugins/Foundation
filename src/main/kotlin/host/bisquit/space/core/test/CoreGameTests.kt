package host.bisquit.space.core.test

import host.bisquit.space.BisquitSpace
import host.bisquit.space.content.Modules
import host.bisquit.space.core.registry.Drops
import net.minecraft.gametest.framework.GameTest
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.item.Items
import net.minecraft.world.level.storage.loot.LootTable
import net.neoforged.neoforge.gametest.GameTestHolder
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate

/**
 * Game tests run by `./gradlew runGameTestServer`. Register further test classes in BisquitSpace.kt.
 * Use the [EMPTY] template (data/bisquitspace/structure/empty.nbt), a 16x16x16 box of air, for tests that need no
 * blocks placed in advance. Tests run side by side, so keep what a test places and spawns within x and z 0..15 of its
 * origin: anything further out lands in a neighbouring test.
 */
@GameTestHolder(BisquitSpace.ID)
@PrefixGameTestTemplate(false)
object CoreGameTests {
    const val EMPTY = "empty"

    @GameTest(template = EMPTY)
    @JvmStatic
    fun everyBlockHasItsLootTable(helper: GameTestHelper) {
        val tables = helper.level.server.reloadableRegistries()
        val missing = Modules.all.flatMap { it.blocks }
            .filter { it.drops != Drops.Nothing && tables.getLootTable(it.get().lootTable) === LootTable.EMPTY }
            .map { it.id.path }
        helper.assertTrue(missing.isEmpty(), "Blocks without a loot table (run ./gradlew runData): $missing")
        helper.succeed()
    }

    /** Drops that name another group's item by id resolve to air when the id is wrong. */
    @GameTest(template = EMPTY)
    @JvmStatic
    fun everyDropReferenceResolves(helper: GameTestHelper) {
        val broken = Modules.all.flatMap { it.blocks }.filter { entry ->
            when (val drops = entry.drops) {
                is Drops.Ore -> drops.item.get().asItem() === Items.AIR
                is Drops.Other -> drops.item.get().asItem() === Items.AIR
                else -> false
            }
        }.map { it.id.path }
        helper.assertTrue(broken.isEmpty(), "Blocks whose drop item does not exist: $broken")
        helper.succeed()
    }
}
