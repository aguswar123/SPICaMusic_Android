package me.spica27.spicamusic.addons.colorfulx.engine

/**
 * One of the 8 moving color points ("speckle" in the original).
 * It has a color that fades from [previousColor] to [targetColor], and a position that moves.
 */
class ColorfulXSpeckle {
    var enabled: Boolean = false
    var targetColor: LabColor = LabColor.Zero
    var previousColor: LabColor = LabColor.Zero

    /** 0 -> 1 while the color fades. Starts finished (1). */
    val transitionProgress = ColorfulXSpring(ColorfulXSprings.transition, position = 1.0, target = 1.0)

    /** Position on screen. x and y are 0..1 (y is scaled by the screen ratio in the shader). */
    val position = ColorfulXSpring2D(ColorfulXSprings.position)

    val isTransitionCompleted: Boolean
        get() = transitionProgress.position >= 1.0

    /** The color right now. */
    val color: LabColor
        get() = previousColor.lerp(targetColor, transitionProgress.position)
}

/**
 * What the shader needs for one frame. Same layout as the original Metal `Uniforms`.
 * The arrays always have 8 slots; slots after [pointCount] are zero.
 * The engine reuses one instance, so read it right away.
 */
class ColorfulXFrame {
    var pointCount: Int = 0
    var bias: Float = 0.01f
    var power: Float = 4f
    var noise: Float = 0f

    /** x0, y0, x1, y1, ... */
    val points = FloatArray(ColorfulXEngine.COLOR_SLOTS * 2)

    /** L, a, b, opacity for each point. */
    val colors = FloatArray(ColorfulXEngine.COLOR_SLOTS * 4)
}
