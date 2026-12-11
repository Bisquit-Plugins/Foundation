package host.bisquit.foundation.core.client

import net.minecraft.client.core.registries.ClientRegistries
import net.minecraft.client.gui.screens.MenuScreens
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.MenuAccess
import net.minecraft.client.particle.ParticleProvider
import net.minecraft.client.particle.ParticleResources
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.core.Registry
import net.minecraft.core.particles.ParticleOptions
import net.minecraft.core.particles.ParticleType
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.MenuType
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.entity.BlockEntityType
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.RegisterEvent

/**
 * Menu screens, renderers and particle providers live in client registries, each entry under the id of the menu,
 * entity, block entity or particle type it serves. These register them in the shape of the old registration events.
 * A client registry refuses one value under two ids, and Kotlin shares one instance of a lambda that captures
 * nothing, so each entry is wrapped in its own instance.
 */
object ClientRegistration {
    fun screens(bus: IEventBus, block: (Screens) -> Unit) = bus.addListener { event: RegisterEvent ->
        if (event.registryKey == ClientRegistries.MENU_SCREEN) block(Screens(event))
    }

    fun renderers(bus: IEventBus, block: (Renderers) -> Unit) = bus.addListener { event: RegisterEvent ->
        if (event.registryKey == ClientRegistries.ENTITY_RENDERER || event.registryKey == ClientRegistries.BLOCK_ENTITY_RENDERER) block(Renderers(event))
    }

    fun particles(bus: IEventBus, block: (Particles) -> Unit) = bus.addListener { event: RegisterEvent ->
        if (event.registryKey == ClientRegistries.PARTICLE_PROVIDER) block(Particles(event))
    }

    class Screens(private val event: RegisterEvent) {
        fun <M : AbstractContainerMenu, S> register(type: MenuType<M>, constructor: MenuScreens.ScreenConstructor<M, S>) where S : Screen, S : MenuAccess<M> =
            event.register(ClientRegistries.MENU_SCREEN, id(BuiltInRegistries.MENU, type)) {
                MenuScreens.ScreenConstructor<M, S> { menu, inventory, title -> constructor.create(menu, inventory, title) }
            }
    }

    class Renderers(private val event: RegisterEvent) {
        fun <E : Entity> registerEntityRenderer(type: EntityType<out E>, provider: EntityRendererProvider<E>) =
            event.register(ClientRegistries.ENTITY_RENDERER, id(BuiltInRegistries.ENTITY_TYPE, type)) { EntityRendererProvider<E> { provider.create(it) } }

        fun <B : BlockEntity, S : BlockEntityRenderState> registerBlockEntityRenderer(
            type: BlockEntityType<out B>,
            provider: BlockEntityRendererProvider<B, S>,
        ) = event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, id(BuiltInRegistries.BLOCK_ENTITY_TYPE, type)) {
            BlockEntityRendererProvider<B, S> { provider.create(it) }
        }
    }

    class Particles(private val event: RegisterEvent) {
        fun <T : ParticleOptions> registerSpecial(type: ParticleType<T>, provider: ParticleProvider<T>) =
            event.register(ClientRegistries.PARTICLE_PROVIDER, id(BuiltInRegistries.PARTICLE_TYPE, type)) {
                ParticleProvider<T> { options, level, x, y, z, dx, dy, dz, random -> provider.createParticle(options, level, x, y, z, dx, dy, dz, random) }
            }

        fun <T : ParticleOptions> registerSpriteSet(type: ParticleType<T>, registration: ParticleResources.SpriteParticleRegistration<T>) =
            event.register(ClientRegistries.PARTICLE_PROVIDER, id(BuiltInRegistries.PARTICLE_TYPE, type)) {
                ParticleResources.instantiateSpriteParticleRegistration(type, registration)
            }
    }

    private fun <T : Any> id(registry: Registry<in T>, value: T): Identifier =
        registry.getKey(value) ?: error("$value is not registered in ${registry.key()}")
}
