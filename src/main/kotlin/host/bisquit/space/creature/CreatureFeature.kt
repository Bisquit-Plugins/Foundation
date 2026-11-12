package host.bisquit.space.creature

import host.bisquit.space.BisquitSpace
import host.bisquit.space.content.Modules
import host.bisquit.space.content.mars.MarsBlocks
import host.bisquit.space.core.Feature
import host.bisquit.space.creature.client.CreatureClient
import host.bisquit.space.creature.test.CreatureGameTests
import net.minecraft.core.registries.Registries
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.animal.Wolf
import net.minecraft.world.entity.npc.AbstractVillager
import net.minecraft.world.level.block.entity.BlockEntityType
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.loading.FMLEnvironment
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent
import net.neoforged.neoforge.registries.DeferredRegister
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent

/** Friendly and tameable creatures: alien villagers, slimelings, the astro wolf. */
object CreatureFeature : Feature {
    private val entities = DeferredRegister.create(Registries.ENTITY_TYPE, BisquitSpace.ID)
    private val blockEntities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, BisquitSpace.ID)
    private val menus = DeferredRegister.create(Registries.MENU, BisquitSpace.ID)
    val alienVillager = entities.register("alien_villager") { ->
        EntityType.Builder.of(::AlienVillager, MobCategory.CREATURE).sized(0.6f, 1.8f).eyeHeight(1.62f)
            .clientTrackingRange(10).build("bisquitspace:alien_villager")
    }
    val slimeling = entities.register("slimeling") { ->
        EntityType.Builder.of(::Slimeling, MobCategory.CREATURE).sized(0.9f, 1.4f).eyeHeight(1.12f)
            .clientTrackingRange(10).build("bisquitspace:slimeling")
    }
    val astroWolf = entities.register("astro_wolf") { ->
        EntityType.Builder.of(::AstroWolf, MobCategory.CREATURE).sized(0.6f, 0.85f)
            .clientTrackingRange(10).build("bisquitspace:astro_wolf")
    }
    val egg = blockEntities.register("slimeling_egg") { ->
        BlockEntityType.Builder.of(::SlimelingEggEntity, MarsBlocks.RED_SLIMELING_EGG.get(),
            MarsBlocks.BLUE_SLIMELING_EGG.get(), MarsBlocks.YELLOW_SLIMELING_EGG.get()).build(null)
    }
    internal val slimelingMenu = menus.register("slimeling_inventory") { ->
        IMenuTypeExtension.create { id, inventory, buffer ->
            CreatureMenu(id, inventory, requireNotNull(inventory.player.level().getEntity(buffer.readVarInt()) as? Slimeling))
        }
    }
    internal val wolfMenu = menus.register("astro_wolf_inventory") { ->
        IMenuTypeExtension.create { id, inventory, buffer ->
            CreatureMenu(id, inventory, requireNotNull(inventory.player.level().getEntity(buffer.readVarInt()) as? AstroWolf))
        }
    }

    override fun register(modBus: IEventBus) {
        entities.register(modBus)
        blockEntities.register(modBus)
        menus.register(modBus)
        if (CreatureEggs !in Modules.all) CreatureEggs.register(modBus)
        modBus.addListener { event: EntityAttributeCreationEvent ->
            event.put(alienVillager.get(), AbstractVillager.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.5).build())
            event.put(slimeling.get(), Slimeling.attributes().build())
            event.put(astroWolf.get(), Wolf.createAttributes().add(Attributes.MAX_HEALTH, 8.0)
                .add(Attributes.ATTACK_DAMAGE, 4.0).add(Attributes.MOVEMENT_SPEED, 0.3).build())
        }
        modBus.addListener(CreatureNetwork::register)
        NeoForge.EVENT_BUS.addListener(::convertWolf)
        if (FMLEnvironment.dist.isClient) CreatureClient.register(modBus)
    }

    override val gameTests = listOf(CreatureGameTests::class.java)

    private fun convertWolf(event: PlayerInteractEvent.EntityInteract) {
        val wolf = event.target as? Wolf ?: return
        if (wolf is AstroWolf || !wolf.isTame || event.level.isClientSide ||
            !event.itemStack.`is`(BuiltInRegistries.ITEM.get(BisquitSpace.id("oxygen_mask")))) return
        val pet = astroWolf.get().create(event.level) ?: return
        pet.ownerUUID = wolf.ownerUUID
        pet.setTame(true, false)
        pet.remainingPersistentAngerTime = wolf.remainingPersistentAngerTime
        pet.persistentAngerTarget = wolf.persistentAngerTarget
        pet.getAttribute(Attributes.MAX_HEALTH)?.baseValue = 30.0
        pet.health = wolf.health
        pet.isOrderedToSit = wolf.isOrderedToSit
        pet.moveTo(wolf.x, wolf.y, wolf.z, wolf.yRot, wolf.xRot)
        if (!event.level.addFreshEntity(pet)) return
        wolf.discard()
        event.isCanceled = true
        event.cancellationResult = InteractionResult.SUCCESS
    }
}
