package host.bisquit.space.crafting

import host.bisquit.space.BisquitSpace
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.ItemStack

data class PageSlot(val index: Int, val x: Int, val y: Int)
data class PageSprite(val x: Int, val y: Int, val u: Int, val v: Int, val width: Int, val height: Int)

/** Everything the shared menu and screen need to display a workbench page. */
data class SchematicPage(
    val name: String,
    val order: Int,
    val texture: String,
    val slots: List<PageSlot>,
    val result: PageSlot?,
    val inventoryX: Int,
    val inventoryY: Int,
    val hotbarY: Int,
    val height: Int,
    val width: Int = 176,
    val textureY: Int = 0,
    val schematic: String? = null,
    val enabled: Boolean = true,
    val decoration: PageSprite? = null,
) {
    val id = BisquitSpace.id(name)
    val unlockedInitially get() = schematic == null
    val title: Component get() = Component.translatable("gui.bisquitspace.crafting.page.$name")
    val galaxySpace get() = width == 191
    val matrixSize get() = (slots.maxOfOrNull { it.index } ?: 0) + 1
}

/** GSConfigCore.enableAdvancedRocketCraft defaults to true: GS tier 2 replaces GC tier 2 and removes GC tier 3. */
object SchematicPages {
    val all: List<SchematicPage> = legacySchematicPages
    val enabled = all.filter { it.enabled }.sortedBy { it.order }
    val first get() = enabled.first()
    val add get() = enabled.last()

    fun find(id: ResourceLocation) = all.find { it.id == id }
    fun forItem(stack: ItemStack) = enabled.find { it.schematic == BuiltInRegistries.ITEM.getKey(stack.item).path &&
        BuiltInRegistries.ITEM.getKey(stack.item).namespace == BisquitSpace.ID }
}
