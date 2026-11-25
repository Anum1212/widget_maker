package dev.widgetmaker.model

import dev.widgetmaker.model.geometry.Frame

object ShapeOps {
    /**
     * Turns [other] into a boolean op on [target]: Merge, Cutout, Intersect or Exclude.
     * [other] keeps its position and rotation, now expressed in [target]'s local space.
     * Both layers must share a parent. [other]'s own boolean ops are not carried over.
     */
    fun combine(target: Layer.Shape, other: Layer.Shape, op: PathOp): Layer.Shape {
        val c = target.frame.toParent().inverse().map(other.frame.center)
        val f = other.frame
        val local = Frame(c.x - f.width / 2f, c.y - f.height / 2f, f.width, f.height, f.rotation - target.frame.rotation)
        return target.copy(booleanOps = target.booleanOps + BooleanOp(op, other.shape, local), surface = target.surface)
    }
}
