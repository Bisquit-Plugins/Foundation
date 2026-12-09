package host.bisquit.foundation.creature

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.content.Modules
import host.bisquit.foundation.core.Feature
import host.bisquit.foundation.creature.client.CreatureClient
import host.bisquit.foundation.creature.test.CreatureGameTests
import net.minecraft.core.registries.Registries
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.resources.ResourceKey
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.animal.wolf.Wolf
import net.minecraft.world.entity.npc.villager.AbstractVillager
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent

object CreatureFeature : Feature {
    private val entities = DeferredRegister.create(Registries.ENTITY_TYPE, Foundation.ID)
    private val menus = DeferredRegister.create(Registries.MENU, Foundation.ID)
    val alienVillager = entities.register("alien_villager") { id ->
        EntityType.Builder.of(::AlienVillager, MobCategory.CREATURE).sized(0.6f, 1.8f).eyeHeight(1.62f)
            .clientTrackingRange(10).build(ResourceKey.create(Registries.ENTITY_TYPE, id))
    }
    val astroWolf = entities.register("astro_wolf") { id ->
        EntityType.Builder.of(::AstroWolf, MobCategory.CREATURE).sized(0.6f, 0.85f)
            .clientTrackingRange(10).build(ResourceKey.create(Registries.ENTITY_TYPE, id))
    }
    internal val wolfMenu = menus.register("astro_wolf_inventory") { ->
        IMenuTypeExtension.create { id, inventory, buffer ->
            CreatureMenu(id, inventory, requireNotNull(inventory.player.level().getEntity(buffer.readVarInt()) as? AstroWolf))
        }
    }

    override fun register(modBus: IEventBus) {
        entities.register(modBus)
        menus.register(modBus)
        if (CreatureEggs !in Modules.all) CreatureEggs.register(modBus)
        modBus.addListener { event: EntityAttributeCreationEvent ->
            event.put(alienVillager.get(), AbstractVillager.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.5).build())
            event.put(astroWolf.get(), Wolf.createAttributes().add(Attributes.MAX_HEALTH, 8.0)
                .add(Attributes.ATTACK_DAMAGE, 4.0).add(Attributes.MOVEMENT_SPEED, 0.3).build())
        }
        NeoForge.EVENT_BUS.addListener(::convertWolf)
        if (FMLEnvironment.getDist().isClient) CreatureClient.register(modBus)
    }

    override val gameTests = listOf(CreatureGameTests::class.java)

    private fun convertWolf(event: PlayerInteractEvent.EntityInteract) {
        val wolf = event.target as? Wolf ?: return
        if (wolf is AstroWolf || !wolf.isTame || event.level.isClientSide ||
            !event.itemStack.`is`(BuiltInRegistries.ITEM.getValue(Foundation.id("oxygen_mask")))) return
        val pet = astroWolf.get().create(event.level, EntitySpawnReason.CONVERSION) ?: return
        pet.ownerReference = wolf.ownerReference
        pet.setTame(true, false)
        pet.persistentAngerEndTime = wolf.persistentAngerEndTime
        pet.persistentAngerTarget = wolf.persistentAngerTarget
        pet.getAttribute(Attributes.MAX_HEALTH)?.baseValue = 30.0
        pet.health = wolf.health
        pet.isOrderedToSit = wolf.isOrderedToSit
        pet.snapTo(wolf.x, wolf.y, wolf.z, wolf.yRot, wolf.xRot)
        if (!event.level.addFreshEntity(pet)) return
        wolf.discard()
        event.isCanceled = true
        event.cancellationResult = InteractionResult.SUCCESS
    }
}
