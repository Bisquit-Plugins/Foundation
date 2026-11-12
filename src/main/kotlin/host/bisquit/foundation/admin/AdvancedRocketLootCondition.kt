package host.bisquit.foundation.admin

import com.mojang.serialization.MapCodec
import host.bisquit.foundation.Foundation
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.storage.loot.LootContext
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType
import net.neoforged.neoforge.registries.DeferredRegister

/** Reads the server option each roll so a loaded dungeon table follows configuration changes. */
object AdvancedRocketLootCondition : LootItemCondition {
    val register = DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, Foundation.ID)
    val TYPE = register.register("advanced_rocket_craft") { -> LootItemConditionType(MapCodec.unit(this)) }

    override fun getType() = TYPE.get()
    override fun test(context: LootContext) = AdminConfig.enableAdvancedRocketCraft.get()
}
