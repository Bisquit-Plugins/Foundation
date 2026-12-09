package host.bisquit.foundation.mob

import net.minecraft.core.BlockPos
import net.minecraft.util.Mth
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.ai.control.MoveControl
import net.minecraft.world.entity.ai.navigation.PathNavigation
import net.minecraft.world.level.Level
import net.minecraft.world.level.pathfinder.*
import net.minecraft.world.phys.Vec3

internal class CeilingMoveControl(mob: Mob) : MoveControl<Mob>(mob) {
    override fun tick() {
        mob.setZza(0f)
        if (operation != Operation.MOVE_TO) return
        operation = Operation.WAIT
        val dx = wantedX - mob.x
        val dz = wantedZ - mob.z
        val dy = wantedY - Mth.floor(mob.boundingBox.minY + 0.5)
        if (dx * dx + dz * dz < 2.500000277905201E-7) return
        mob.yRot = (Mth.atan2(dz, dx) * 180 / Math.PI).toFloat() - 90f
        mob.speed = (speedModifier * mob.getAttributeValue(Attributes.MOVEMENT_SPEED)).toFloat()
        if (dy > 0 && dx * dx + dz * dz < 1) mob.jumpControl.jump()
    }
}

internal class CeilingNavigation(mob: Juicer, level: Level) : PathNavigation(mob, level) {
    override fun createPathFinder(maxVisitedNodes: Int): PathFinder {
        nodeEvaluator = CeilingNodes()
        return PathFinder(nodeEvaluator, maxVisitedNodes)
    }

    override fun canUpdatePath() = mob.onGround()
    override fun canNavigateGround() = true
    override fun getTempMobPos() = Vec3(mob.x, Mth.floor(mob.boundingBox.minY + 0.5).toDouble(), mob.z)
    override fun getGroundY(position: Vec3) = position.y
    override fun isStableDestination(pos: BlockPos) = if ((mob as? Juicer)?.hanging == true) {
        level.getBlockState(pos.above()).isSolid
    } else super.isStableDestination(pos)
}

/** Ground paths use vanilla stepping; hanging paths stay beneath a continuous solid ceiling. */
private class CeilingNodes : WalkNodeEvaluator() {
    override fun getPathType(context: PathfindingContext, x: Int, y: Int, z: Int): PathType {
        if ((mob as? Juicer)?.hanging != true) return super.getPathType(context, x, y, z)
        val state = context.getPathTypeFromState(x, y, z)
        if (state != PathType.OPEN) return state
        return if (context.getBlockState(BlockPos(x, y + 1, z)).isSolid) PathType.WALKABLE else PathType.BLOCKED
    }
}
