package host.bisquit.foundation.suit

import host.bisquit.foundation.Foundation
import host.bisquit.foundation.beam.Telepad
import host.bisquit.foundation.power.PowerPartBlockEntity
import host.bisquit.foundation.player.GearSlot
import host.bisquit.foundation.player.PlayerFeature
import host.bisquit.foundation.survival.SurvivalFeature
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.ComponentSerialization
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.ProblemReporter
import net.minecraft.util.Prediction
import net.minecraft.resources.Identifier
import net.minecraft.util.Mth
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.effect.MobEffectCategory
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.entity.EntityProcessor
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntitySpawnRequest
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.animal.Animal
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.item.component.TooltipDisplay
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.storage.TagValueOutput
import net.minecraft.world.phys.HitResult
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent
import java.util.function.Consumer
import kotlin.jvm.optionals.getOrNull
import kotlin.math.roundToInt

internal fun item(id: String) = BuiltInRegistries.ITEM.getValue(Foundation.id(id))
internal fun stack(id: String) = ItemStack(item(id))
internal fun data(stack: ItemStack) = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
internal fun update(stack: ItemStack, change: (CompoundTag) -> Unit) = CustomData.update(DataComponents.CUSTOM_DATA, stack, change)
internal fun give(player: Player, stack: ItemStack) {
    player.inventory.placeItemBackInInventory(stack, Prediction.SERVER_ONLY)
}

private fun wearColor(remaining: Float) = Mth.hsvToRgb(remaining.coerceIn(0f, 1f) / 3f, 1f, 1f)

/** The client opens the book's screen when it is used (see `ToolClient`). */
class GuideBookItem : Item(Properties().stacksTo(1)) {
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResult = InteractionResult.SUCCESS
}

class TabletsItem : Item(Properties()) {
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResult {
        val stack = player.getItemInHand(hand)
        val state = player.getData(SurvivalFeature.state)
        if (state.radiation <= 0) {
            if (!level.isClientSide) player.sendSystemMessage(suitText("message.noradiation"))
            return InteractionResult.PASS
        }
        if (!level.isClientSide) {
            player.addEffect(MobEffectInstance(SuitFeature.ANTIRADIATION, 20 * 10))
            stack.shrink(1)
        }
        return InteractionResult.SUCCESS
    }
}

internal class AntiRadiationEffect : MobEffect(MobEffectCategory.BENEFICIAL, 0x0a640a) {
    override fun shouldApplyEffectTickThisTick(duration: Int, amplifier: Int): Boolean {
        val interval = 20 shr amplifier
        return interval <= 0 || duration % interval == 0
    }
    override fun applyEffectTick(level: ServerLevel, entity: LivingEntity, amplifier: Int): Boolean {
        if (entity is Player) {
            val before = entity.getData(SurvivalFeature.state)
            entity.setData(SurvivalFeature.state, before.copy(radiation = (before.radiation - 1).coerceAtLeast(0)))
            return before.radiation > 0
        }
        return true
    }
}

enum class Kit(val contents: List<String>) {
    SCHEMATICS(listOf("schematic_cone", "schematic_body", "schematic_engine", "schematic_booster", "schematic_stabiliser")),
    EMERGENCY(listOf("space_suit_head", "space_suit_chestplate", "space_suit_leggings", "space_suit_feet",
        "thermal_padding_helmet", "thermal_padding_chestplate", "thermal_padding_leggings", "thermal_padding_boots", "emergency_kit")),
    COLONIST(listOf("oxygen_distributor", "oxygen_collector", "oxygen_compressor", "advanced_solar_panel", "advanced_emergency_kit",
        "advanced_solar_panel", "electric_furnace", "terraformer", "deconstructor")),
}

class KitItem(private val kit: Kit) : Item(Properties()) {
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResult {
        val stack = player.getItemInHand(hand)
        if (!level.isClientSide) {
            stack.shrink(1)
            kit.contents.forEach { give(player, stack(it)) }
        }
        return InteractionResult.SUCCESS
    }
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, tooltip: Consumer<Component>, flag: TooltipFlag) {
        if (kit == Kit.SCHEMATICS) tooltip.accept(suitText("schematic_box.desc"))
    }
}

class ShieldControllerItem : Item(Properties().stacksTo(1)) {
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResult {
        val stack = player.getItemInHand(hand)
        val gear = player.getData(PlayerFeature.gear)
        if (!gear[GearSlot.SHIELD_CONTROLLER].isEmpty) return InteractionResult.PASS
        if (!level.isClientSide) gear[GearSlot.SHIELD_CONTROLLER] = stack.split(1)
        return InteractionResult.SUCCESS
    }
    override fun isBarVisible(stack: ItemStack) = stack.has(SurvivalFeature.shieldTime)
    override fun getBarWidth(stack: ItemStack) = (13f * stack.getOrDefault(SurvivalFeature.shieldTime, 600) / 600).roundToInt().coerceIn(0, 13)
    override fun getBarColor(stack: ItemStack) = wearColor(stack.getOrDefault(SurvivalFeature.shieldTime, 600) / 600f)
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, tooltip: Consumer<Component>, flag: TooltipFlag) {
        tooltip.accept(suitText("temp_shield_control.desc"))
        tooltip.accept(suitText("charge").append(" ${stack.getOrDefault(SurvivalFeature.shieldTime, 600)} ").append(suitText("seconds")))
    }
}

class EmergencyTeleportItem : Item(Properties().stacksTo(1)) {
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResult {
        val stack = player.getItemInHand(hand)
        if (!player.isShiftKeyDown) return InteractionResult.PASS
        if (!level.isClientSide) {
            val hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE)
            val machine = if (hit.type == HitResult.Type.BLOCK) level.getBlockEntity(hit.blockPos) else null
            val pad = when (machine) { is Telepad -> machine; is PowerPartBlockEntity -> machine.main?.let { level.getBlockEntity(it) as? Telepad }; else -> null }
            if (pad != null) {
                if (pad.addressValid && pad.energy.stored >= pad.energyUsage && !pad.disabled) {
                    update(stack) {
                        it.putLong("suit_teleport_pos", pad.blockPos.asLong())
                        it.putString("suit_teleport_dimension", level.dimension().identifier().toString())
                    }
                } else player.sendSystemMessage(suitText("message.invalid_teleport_conf"))
            } else update(stack) { it.putBoolean("suit_teleport_enabled", !it.getBooleanOr("suit_teleport_enabled", false)) }
        }
        return InteractionResult.SUCCESS
    }
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, tooltip: Consumer<Component>, flag: TooltipFlag) {
        tooltip.accept(suitText("emergency_portable_teleport.desc"))
        val tag = data(stack)
        val pos = tag.getLong("suit_teleport_pos").map(BlockPos::of).getOrNull()
        tooltip.accept(if (pos != null) {
            suitText("attached.desc").append(" ${tag.getStringOr("suit_teleport_dimension", "")} X:${pos.x} Y:${pos.y} Z:${pos.z}")
        } else suitText("not_attached.desc"))
        if (tag.getBooleanOr("suit_teleport_enabled", false)) tooltip.accept(suitText("enabled.desc"))
    }
}

internal fun tickEmergencyTeleport(player: Player) {
    if (player.isCreative || player.health > 5f) return
    val stack = player.inventory.nonEquipmentItems.firstOrNull { it.item is EmergencyTeleportItem } ?: return
    val tag = data(stack)
    if (!tag.getBooleanOr("suit_teleport_enabled", false) ||
        tag.getStringOr("suit_teleport_dimension", "") != player.level().dimension().identifier().toString()) return
    val pos = BlockPos.of(tag.getLong("suit_teleport_pos").getOrNull() ?: return)
    player.sendSystemMessage(suitText("message.emergency_teleport").append(" X:${pos.x} Y:${pos.y} Z:${pos.z}"))
    player.teleportTo(pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble())
    stack.shrink(1)
}

/** Holds one animal. In creative mode vanilla passes entity interactions a copy of the held stack, so the animal goes on the held one. */
class AnimalCageItem : Item(Properties().durability(64)) {
    override fun interactLivingEntity(stack: ItemStack, player: Player, target: LivingEntity, hand: InteractionHand): InteractionResult {
        val cage = player.getItemInHand(hand).takeIf { it.`is`(this) } ?: return InteractionResult.PASS
        if (target !is Animal || !target.isAlive || data(cage).contains("entityData") || target.isPassenger || target.isVehicle) return InteractionResult.PASS
        if (!player.level().isClientSide) {
            val entity = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, player.registryAccess())
            if (!target.save(entity)) return InteractionResult.FAIL
            update(cage) { it.put("entityData", entity.buildResult()) }
            target.discard()
        }
        return InteractionResult.SUCCESS
    }
    override fun useOn(context: UseOnContext): InteractionResult {
        val stack = context.itemInHand
        val level = context.level
        val tag = data(stack)
        if (!tag.contains("entityData")) return InteractionResult.PASS
        val player = context.player ?: return InteractionResult.PASS
        if (!level.mayInteract(player, context.clickedPos) || !player.mayUseItemAt(context.clickedPos, context.clickedFace,
            stack)) return InteractionResult.FAIL
        if (!level.isClientSide) {
            val animal = EntityType.loadEntityRecursive(tag.getCompoundOrEmpty("entityData"), level, EntitySpawnRequest(EntitySpawnReason.LOAD, false),
                EntityProcessor.NOP) as? Animal ?: return InteractionResult.FAIL
            val pos = context.clickedPos.above()
            animal.snapTo(pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble(), animal.yRot, animal.xRot)
            if (!level.noCollision(animal) || !level.addFreshEntity(animal)) return InteractionResult.FAIL
            update(stack) { it.remove("entityData") }
            stack.hurtAndBreak(1, player, context.hand.asEquipmentSlot())
        }
        return InteractionResult.SUCCESS
    }
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, tooltip: Consumer<Component>, flag: TooltipFlag) {
        tooltip.accept(suitText("animal_cage.desc"))
        val entity = data(stack).getCompoundOrEmpty("entityData")
        val id = entity.getString("id").getOrNull()?.let(Identifier::tryParse) ?: return
        val line = suitText("animal_cage_stored.desc").append(" ").append(BuiltInRegistries.ENTITY_TYPE.getValue(id).description)
        val name = context.registries()?.let { registries ->
            entity.read("CustomName", ComponentSerialization.CODEC, registries.createSerializationContext(NbtOps.INSTANCE)).getOrNull()
        }
        tooltip.accept(if (name == null) line else line.append(" (").append(name).append(")"))
    }
}

/** Ice buckets are filled by an ordinary bucket. */
internal fun fillIceBucket(event: PlayerInteractEvent.RightClickBlock) {
    if (!event.itemStack.`is`(Items.BUCKET) || !event.level.getBlockState(event.pos).`is`(Blocks.ICE)) return
    val player = event.entity
    if (!event.level.mayInteract(player, event.pos) || !player.mayUseItemAt(event.pos, event.face ?: return, event.itemStack)) return
    if (!event.level.isClientSide) {
        event.level.removeBlock(event.pos, false)
        if (!player.isCreative) event.itemStack.shrink(1)
        give(player, stack("ice_bucket"))
    }
    event.isCanceled = true
    event.cancellationResult = InteractionResult.SUCCESS
}

/** Turbine wear is maintained by the generator in custom data. */
class FanItem(private val life: Int) : Item(Properties().stacksTo(1)) {
    private fun wear(stack: ItemStack) = data(stack).getIntOr("destroyedLvl", 0)
    override fun isBarVisible(stack: ItemStack) = data(stack).contains("destroyedLvl")
    override fun getBarWidth(stack: ItemStack) = (13f * (life - wear(stack)) / life).roundToInt().coerceIn(0, 13)
    override fun getBarColor(stack: ItemStack) = wearColor(1 - wear(stack).toFloat() / life)
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, tooltip: Consumer<Component>, flag: TooltipFlag) {
        tooltip.accept(Component.translatable("item.durability", life - wear(stack), life))
    }
}
