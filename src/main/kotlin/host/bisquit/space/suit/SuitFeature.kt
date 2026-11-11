package host.bisquit.space.suit

import host.bisquit.space.core.Feature
import host.bisquit.space.creature.AstroWolf
import com.mojang.serialization.Codec
import host.bisquit.space.BisquitSpace
import host.bisquit.space.energy.EnergyFeature
import host.bisquit.space.energy.gj
import host.bisquit.space.gsmachine.SuitModule
import host.bisquit.space.oxygen.environment
import host.bisquit.space.player.GearSlot
import host.bisquit.space.player.PlayerFeature
import host.bisquit.space.suit.client.SuitClient
import host.bisquit.space.suit.test.SuitGameTests
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.tags.DamageTypeTags
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.player.Player
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.capabilities.Capabilities
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.common.NeoForgeMod
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import net.neoforged.neoforge.event.tick.EntityTickEvent
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.WeakHashMap

/** GalaxySpace space suit modules, the jetpack and other powered gear. */
object SuitFeature : Feature {
    private val components = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, BisquitSpace.ID)
    private val effects = DeferredRegister.create(Registries.MOB_EFFECT, BisquitSpace.ID)
    val ANTIRADIATION = effects.register<net.minecraft.world.effect.MobEffect>("antiradiation", ::AntiRadiationEffect)
    val ENABLED = components.registerComponentType<Boolean>("suit_enabled") {
        it.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL)
    }
    private val players = WeakHashMap<Player, SuitRuntime>()
    internal fun runtime(player: Player) = players.getOrPut(player, ::SuitRuntime)

    override fun register(modBus: IEventBus) {
        components.register(modBus)
        effects.register(modBus)
        modBus.addListener(SuitKeys::register)
        modBus.addListener(ScanResult::register)
        modBus.addListener { event: RegisterCapabilitiesEvent ->
            BuiltInRegistries.ITEM.forEach { item ->
                if (item is PoweredGear) event.registerItem(Capabilities.EnergyStorage.ITEM, { stack, _ -> GearEnergy(stack, item) }, item)
            }
        }
        NeoForge.EVENT_BUS.addListener { event: PlayerTickEvent.Post ->
            if (!event.entity.level().isClientSide && event.entity.isAlive) tick(event.entity)
        }
        NeoForge.EVENT_BUS.addListener { event: EntityTickEvent.Post ->
            val wolf = event.entity as? AstroWolf
            if (wolf != null && !wolf.level().isClientSide && wolf.isAlive) tickWolfThermal(wolf, wolf.level().environment)
        }
        NeoForge.EVENT_BUS.addListener(::incomingDamage)
        NeoForge.EVENT_BUS.addListener(::protectionDamage)
        NeoForge.EVENT_BUS.addListener(::fillIceBucket)
        if (FMLEnvironment.dist.isClient) SuitClient.register(modBus)
    }

    fun tick(player: Player) {
        val state = runtime(player)
        player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT)?.removeModifier(FLIGHT_PERMISSION)
        if (player.abilities.flying && !player.mayFly()) {
            player.abilities.flying = false
            player.onUpdateAbilities()
        }
        player.getAttribute(Attributes.STEP_HEIGHT)?.removeModifier(Stepassist.MODIFIER)
        var vision = false
        var jump = false
        for (slot in suitSlots) {
            val stack = player.getItemBySlot(slot)
            val suit = stack.item as? SpaceSuitItem ?: continue
            if (energy(stack) > suit.capacity(stack)) stack.set(EnergyFeature.ENERGY, suit.capacity(stack))
            if (!player.isCreative && player.level().environment?.atmosphere?.corrosive == true &&
                player.getData(PlayerFeature.gear)[GearSlot.SHIELD_CONTROLLER].isEmpty) drain(stack, 50)
            for (module in modules(stack)) {
                val effect = moduleEffects.getValue(module)
                val active = (!module.active || enabled(stack)) && energy(stack) >= gj(effect.cost)
                val context = ModuleTick(player, stack, state.input, state)
                effect.tick(context, active)
                if (module == SuitModule.NIGHTVISION && active) vision = true
                if (module == SuitModule.JUMP && active) jump = true
                if (active && enabled(stack) && player.tickCount % 20 == 0 && (module != SuitModule.STEPASSIST || state.input.forward)) consume(stack, effect.cost)
            }
        }
        if (!vision && state.nightvision) Nightvision.tick(ModuleTick(player, net.minecraft.world.item.ItemStack.EMPTY, state.input, state), false)
        if (!jump) state.jumpCharge = 0f
        val chest = player.getItemBySlot(EquipmentSlot.CHEST)
        if (chest.item is JetpackItem) tickFlight(player, chest, state.input.jump)
        tickEmergencyTeleport(player)
    }

    private fun incomingDamage(event: LivingIncomingDamageEvent) {
        val attacker = event.source.entity as? Player
        if (attacker != null && attacker.mainHandItem.item is PlasmaSwordItem && plasmaHeat(attacker.mainHandItem) >= 10f) {
            event.isCanceled = true
            attacker.sendSystemMessage(suitText("message.overheat"))
            return
        }
        val player = event.entity as? Player ?: return
        if (event.source.`is`(DamageTypeTags.BYPASSES_ARMOR)) return
        var absorption = 0f
        for (slot in suitSlots) {
            val stack = player.getItemBySlot(slot)
            when (stack.item) {
                is SpaceSuitItem -> absorption += 0.16f
                is JetpackItem -> absorption += 0.15f
                else -> continue
            }
            consume(stack, minOf(5f, energy(stack) / host.bisquit.space.energy.FE_PER_GJ))
        }
        event.amount *= 1f - absorption
    }

    private fun protectionDamage(event: LivingDamageEvent.Pre) {
        val player = event.entity as? Player ?: return
        val protected = player.armorSlots.count { it.item is SpaceSuitItem && energy(it) > gj(5) && SuitModule.PROTECTION in modules(it) }
        event.newDamage *= 1f - protected * 0.1f
    }

    override val gameTests = listOf(SuitGameTests::class.java)
}
