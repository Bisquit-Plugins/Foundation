package host.bisquit.space.suit

import host.bisquit.space.BisquitSpace
import host.bisquit.space.beam.Telepad
import host.bisquit.space.beam.TelepadPart
import host.bisquit.space.player.GearSlot
import host.bisquit.space.player.PlayerFeature
import host.bisquit.space.survival.SurvivalFeature
import host.bisquit.space.suit.client.GuideBookScreen
import net.neoforged.fml.loading.FMLEnvironment
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.util.Mth
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.effect.MobEffectCategory
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.animal.Animal
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.HitResult
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent
import kotlin.math.roundToInt

internal fun item(id: String) = BuiltInRegistries.ITEM.get(BisquitSpace.id(id))
internal fun stack(id: String) = ItemStack(item(id))
internal fun data(stack: ItemStack) = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
internal fun update(stack: ItemStack, change: (CompoundTag) -> Unit) = CustomData.update(DataComponents.CUSTOM_DATA, stack, change)
internal fun give(player: Player, stack: ItemStack) {
    if (!player.inventory.add(stack)) player.drop(stack, false)
}

private fun wearColor(remaining: Float) = Mth.hsvToRgb(remaining.coerceIn(0f, 1f) / 3f, 1f, 1f)

class GuideBookItem : Item(Properties().stacksTo(1)) {
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
        if (level.isClientSide && FMLEnvironment.dist.isClient) net.minecraft.client.Minecraft.getInstance().setScreen(GuideBookScreen())
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide)
    }
}

class TabletsItem : Item(Properties()) {
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
        val stack = player.getItemInHand(hand)
        val state = player.getData(SurvivalFeature.state)
        if (state.radiation <= 0 && !player.hasEffect(SurvivalFeature.radiation)) {
            if (!level.isClientSide) player.sendSystemMessage(suitText("message.noradiation"))
            return InteractionResultHolder.pass(stack)
        }
        if (!level.isClientSide) {
            player.removeEffect(SurvivalFeature.radiation)
            player.addEffect(MobEffectInstance(SuitFeature.ANTIRADIATION, 20 * 10, 0, false, false, false))
            stack.shrink(1)
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide)
    }
}

internal class AntiRadiationEffect : MobEffect(MobEffectCategory.HARMFUL, 0x0a640a) {
    override fun shouldApplyEffectTickThisTick(duration: Int, amplifier: Int) = duration % 20 == 0
    override fun applyEffectTick(entity: LivingEntity, amplifier: Int): Boolean {
        if (entity is Player && !entity.level().isClientSide) {
            val before = entity.getData(SurvivalFeature.state)
            entity.setData(SurvivalFeature.state, before.copy(radiation = (before.radiation - 1).coerceAtLeast(0)))
            entity.removeEffect(SurvivalFeature.radiation)
            return before.radiation > 1
        }
        return true
    }
}

enum class Kit(val contents: List<String>) {
    SCHEMATICS(listOf("schematic_cone", "schematic_body", "schematic_engine", "schematic_booster", "schematic_stabiliser")),
    EMERGENCY(listOf("space_suit_head", "space_suit_chest", "space_suit_legs", "space_suit_feet",
        "thermal_padding_helmet", "thermal_padding_chestplate", "thermal_padding_leggings", "thermal_padding_boots", "emergency_kit")),
    COLONIST(listOf("oxygen_distributor", "oxygen_collector", "oxygen_compressor", "advanced_solar_panel", "advanced_emergency_kit",
        "advanced_solar_panel", "electric_furnace", "terraformer", "deconstructor")),
}

class KitItem(private val kit: Kit) : Item(Properties()) {
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
        val stack = player.getItemInHand(hand)
        if (!level.isClientSide) {
            stack.shrink(1)
            kit.contents.forEach { give(player, stack(it)) }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide)
    }
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
        if (kit == Kit.SCHEMATICS) tooltip += suitText("schematic_box.desc")
    }
}

class ShieldControllerItem : Item(Properties().stacksTo(1)) {
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
        val stack = player.getItemInHand(hand)
        val gear = player.getData(PlayerFeature.gear)
        if (!gear[GearSlot.SHIELD_CONTROLLER].isEmpty) return InteractionResultHolder.pass(stack)
        if (!level.isClientSide) gear[GearSlot.SHIELD_CONTROLLER] = stack.split(1)
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide)
    }
    override fun isBarVisible(stack: ItemStack) = stack.has(SurvivalFeature.shieldTime)
    override fun getBarWidth(stack: ItemStack) = (13f * stack.getOrDefault(SurvivalFeature.shieldTime, 600) / 600).roundToInt().coerceIn(0, 13)
    override fun getBarColor(stack: ItemStack) = wearColor(stack.getOrDefault(SurvivalFeature.shieldTime, 600) / 600f)
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
        tooltip += suitText("temp_shield_control.desc")
        tooltip += suitText("charge").append(" ${stack.getOrDefault(SurvivalFeature.shieldTime, 600)} ").append(suitText("seconds"))
    }
}

class EmergencyTeleportItem : Item(Properties().stacksTo(1)) {
    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
        val stack = player.getItemInHand(hand)
        if (!player.isShiftKeyDown) return InteractionResultHolder.pass(stack)
        if (!level.isClientSide) {
            val hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE)
            val machine = if (hit.type == HitResult.Type.BLOCK) level.getBlockEntity(hit.blockPos) else null
            val pad = when (machine) { is Telepad -> machine; is TelepadPart -> machine.pad(); else -> null }
            if (pad != null) {
                if (pad.addressValid && pad.energy.stored >= pad.energyUsage && !pad.disabled) {
                    update(stack) {
                        it.putLong("suit_teleport_pos", pad.blockPos.asLong())
                        it.putString("suit_teleport_dimension", level.dimension().location().toString())
                    }
                } else player.sendSystemMessage(suitText("message.invalid_teleport_conf"))
            } else update(stack) { it.putBoolean("suit_teleport_enabled", !it.getBoolean("suit_teleport_enabled")) }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide)
    }
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
        tooltip += suitText("emergency_portable_teleport.desc")
        val tag = data(stack)
        if (tag.contains("suit_teleport_pos")) {
            val pos = BlockPos.of(tag.getLong("suit_teleport_pos"))
            tooltip += suitText("attached.desc").append(" ${tag.getString("suit_teleport_dimension")} X:${pos.x} Y:${pos.y} Z:${pos.z}")
        } else tooltip += suitText("not_attached.desc")
        if (tag.getBoolean("suit_teleport_enabled")) tooltip += suitText("enabled.desc")
    }
}

internal fun tickEmergencyTeleport(player: Player) {
    if (player.isCreative || player.health > 5f) return
    val stack = player.inventory.items.firstOrNull { it.item is EmergencyTeleportItem } ?: return
    val tag = data(stack)
    if (!tag.getBoolean("suit_teleport_enabled") || !tag.contains("suit_teleport_pos") ||
        tag.getString("suit_teleport_dimension") != player.level().dimension().location().toString()) return
    val pos = BlockPos.of(tag.getLong("suit_teleport_pos"))
    player.sendSystemMessage(suitText("message.emergency_teleport").append(" X:${pos.x} Y:${pos.y} Z:${pos.z}"))
    player.teleportTo(pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble())
    stack.shrink(1)
}

class AnimalCageItem : Item(Properties().stacksTo(1)) {
    override fun interactLivingEntity(stack: ItemStack, player: Player, target: LivingEntity, hand: InteractionHand): InteractionResult {
        if (target !is Animal || !target.isAlive || data(stack).contains("entityData") || target.isPassenger || target.isVehicle) return InteractionResult.PASS
        if (!player.level().isClientSide) {
            val entity = CompoundTag()
            if (!target.save(entity)) return InteractionResult.FAIL
            update(stack) { it.put("entityData", entity) }
            target.discard()
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide)
    }
    override fun useOn(context: UseOnContext): InteractionResult {
        val stack = context.itemInHand
        val level = context.level
        val tag = data(stack)
        if (!tag.contains("entityData")) return InteractionResult.PASS
        val player = context.player ?: return InteractionResult.PASS
        if (!level.mayInteract(player, context.clickedPos) || !player.mayUseItemAt(context.clickedPos, context.clickedFace, stack)) return InteractionResult.FAIL
        if (!level.isClientSide) {
            val animal = EntityType.loadEntityRecursive(tag.getCompound("entityData"), level) { it } as? Animal ?: return InteractionResult.FAIL
            val pos = context.clickedPos.above()
            animal.moveTo(pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble(), animal.yRot, animal.xRot)
            if (!level.noCollision(animal) || !level.addFreshEntity(animal)) return InteractionResult.FAIL
            update(stack) { it.remove("entityData"); it.putInt("destroyedLvl", it.getInt("destroyedLvl") + 1) }
            if (data(stack).getInt("destroyedLvl") >= 3) stack.shrink(1)
        }
        return InteractionResult.sidedSuccess(level.isClientSide)
    }
    override fun isBarVisible(stack: ItemStack) = data(stack).contains("destroyedLvl")
    override fun getBarWidth(stack: ItemStack) = (13 * (1 - data(stack).getInt("destroyedLvl") / 3f)).roundToInt().coerceIn(0, 13)
    override fun getBarColor(stack: ItemStack) = wearColor(1 - data(stack).getInt("destroyedLvl") / 3f)
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
        tooltip += suitText("animal_cage.desc")
        if (data(stack).contains("entityData")) {
            val id = net.minecraft.resources.ResourceLocation.tryParse(data(stack).getCompound("entityData").getString("id"))
            if (id != null) tooltip += suitText("animal_cage_stored.desc").append(" ").append(BuiltInRegistries.ENTITY_TYPE.get(id).description)
        }
    }
}

/** Ice buckets are filled by an ordinary bucket; their old right-click placement code was disabled. */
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
    event.cancellationResult = InteractionResult.sidedSuccess(event.level.isClientSide)
}

/** Turbine wear is maintained by the generator in the same custom-data field used by the old item. */
class FanItem(private val life: Int) : Item(Properties().stacksTo(1)) {
    override fun isBarVisible(stack: ItemStack) = data(stack).contains("destroyedLvl")
    override fun getBarWidth(stack: ItemStack) = (13f * (life - data(stack).getInt("destroyedLvl")) / life).roundToInt().coerceIn(0, 13)
    override fun getBarColor(stack: ItemStack) = wearColor(1 - data(stack).getInt("destroyedLvl").toFloat() / life)
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, tooltip: MutableList<Component>, flag: TooltipFlag) {
        tooltip += Component.translatable("item.durability", life - data(stack).getInt("destroyedLvl"), life)
    }
}
