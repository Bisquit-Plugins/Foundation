package host.bisquit.foundation.admin

import com.mojang.serialization.MapCodec
import host.bisquit.foundation.Foundation
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.storage.loot.LootContext
import net.minecraft.world.level.storage.loot.ValidationContext
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition
import net.neoforged.neoforge.registries.DeferredRegister

/** Reads the server option each roll so a loaded dungeon table follows configuration changes. */
object AdvancedRocketLootCondition : LootItemCondition {
    private val CODEC: MapCodec<AdvancedRocketLootCondition> = MapCodec.unit(this)
    val register: DeferredRegister<MapCodec<out LootItemCondition>> = DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, Foundation.ID)

    init {
        register.register("advanced_rocket_craft") { -> CODEC }
    }

    override fun codec() = CODEC
    override fun test(context: LootContext) = AdminConfig.enableAdvancedRocketCraft.get()
    override fun constantValue(context: LootItemCondition.ConstantConditionEvaluationContext): Boolean? = null
    override fun validate(context: ValidationContext) {}
}
