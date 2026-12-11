package host.bisquit.foundation.mob.client

import net.minecraft.client.model.geom.builders.MeshDefinition
import net.minecraft.client.model.geom.builders.MeshTransformer

/**
 * Shrinks a mesh to a baby: the body to half size and lowered to the ground, the head parts moved by
 * [headY] and [headZ] and, when [scaleHead], kept larger than the body.
 */
fun babyTransform(headParts: Set<String>, scaleHead: Boolean = false, headY: Float = 5f, headZ: Float = 2f) =
    MeshTransformer { mesh ->
        val headScale = if (scaleHead) 0.75f else 1f
        MeshDefinition().also { baby ->
            for ((name, part) in mesh.root.children) baby.root.addOrReplaceChild(name, part.transformed {
                if (name in headParts) it.translated(0f, headY, headZ).scaled(headScale) else it.translated(0f, 24f, 0f).scaled(0.5f)
            })
        }
    }
