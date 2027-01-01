package me.spica27.spicamusic.addons.colorfulx.engine

import me.spica27.spicamusic.addons.colorfulx.ColorfulXColor
import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random

/**
 * The animation logic of ColorfulX (AnimatedMulticolorGradientView + the random director).
 * No drawing here: it only keeps the 8 color points and tells the renderer where they are.
 *
 * Use it like the original:
 *  - set colors with [setColors]
 *  - on every screen frame ask [shouldRenderNextFrame]; if true call [update], then draw
 *    [buildFrame], then call [markRendered]
 *
 * Time comes from [clock] (seconds), so tests can fake it.
 */
class ColorfulXEngine(
    private val random: Random = Random.Default,
    private val clock: () -> Double = { System.nanoTime() / 1_000_000_000.0 },
) {
    val speckles: List<ColorfulXSpeckle> = List(COLOR_SLOTS) { ColorfulXSpeckle() }

    var renderInputWasModified: Boolean = false
        private set

    private var lastRenderParametersUpdate = 0.0
    private var lastRenderExecution = 0.0
    private val frame = ColorfulXFrame()

    var speed: Double = 1.0
        set(value) {
            field = value
            touch()
        }
    var bias: Double = 0.01
        set(value) {
            field = value
            touch()
        }
    var noise: Double = 0.0
        set(value) {
            field = value
            touch()
        }

    /** Not an option in the original (fixed 4 there). */
    var power: Double = 4.0
        set(value) {
            field = value
            touch()
        }
    var transitionSpeed: Double = 1.0
        set(value) {
            field = value
            touch()
        }

    /** 0 = unlimited. */
    var frameLimit: Int = 0
        set(value) {
            field = value
            touch()
        }

    init {
        // Same as the original director's initialize(): start every point somewhere random.
        for (s in speckles) {
            s.transitionProgress.setTarget(1.0)
            val x = random.nextDouble()
            val y = random.nextDouble()
            s.position.setCurrent(x, y)
            s.position.setTarget(x, y)
            touch()
        }
    }

    // ---- colors ----

    fun setColors(
        colors: List<ColorfulXColor>,
        animated: Boolean = true,
        repeats: Boolean = true,
    ) = setLabColors(colors.map { ColorfulXColorSpace.toLab(it) }, animated, repeats)

    /**
     * Gives the points their colors. With [repeats] all 8 points are used and the list is
     * repeated; without it only as many points as colors are used. With [animated] the colors fade.
     */
    fun setLabColors(
        input: List<LabColor>,
        animated: Boolean = true,
        repeats: Boolean = true,
    ) {
        val colors = input.ifEmpty { listOf(LabColor.Zero) }
        val ending = if (repeats) COLOR_SLOTS else min(colors.size, COLOR_SLOTS)
        speckles.forEachIndexed { idx, s ->
            if (idx >= ending) {
                s.enabled = false
                return@forEachIndexed
            }
            s.enabled = true
            val newColor = colors[idx % colors.size]
            if (s.targetColor == newColor) return@forEachIndexed
            if (animated) {
                s.previousColor = s.color
                s.targetColor = newColor
                s.transitionProgress.setCurrent(0.0)
            } else {
                s.previousColor = newColor
                s.targetColor = newColor
                s.transitionProgress.setCurrent(1.0)
            }
        }
        touch()
    }

    // ---- frame control ----

    internal val isColorTransitionCompleted: Boolean
        get() = speckles.filter { it.enabled }.all { it.isTransitionCompleted }

    /** True when enough time passed since the last drawn frame (the original frame limiter). */
    fun frameLimiterAllows(): Boolean {
        if (frameLimit <= 0) return true
        val deltaTime = clock() - lastRenderExecution
        val requiredDeltaTime = 1.0 / frameLimit
        val nextTierDeltaTime = 1.0 / (frameLimit * 2)
        return deltaTime >= requiredDeltaTime - nextTierDeltaTime
    }

    /** Whether a new frame is needed. False when nothing moves, so the screen can rest. */
    fun shouldRenderNextFrame(): Boolean {
        if (!frameLimiterAllows()) return false
        if (!isColorTransitionCompleted) return true
        return speed > 0 || renderInputWasModified
    }

    fun markRendered() {
        lastRenderExecution = clock()
    }

    /** Time to simulate: real time since the last update, but never more than one frame. */
    private fun deltaTimeForUpdate(): Double {
        val real = clock() - lastRenderParametersUpdate
        val frameRate = if (frameLimit < 1) DEFAULT_FRAME_RATE else frameLimit
        val maxAllowed = 1.0 / frameRate
        return if (real > maxAllowed) maxAllowed else real
    }

    /** Moves everything forward by the real time since the last update. */
    fun update() = updateWithDelta(deltaTimeForUpdate())

    /** Same as [update] with a chosen time step (seconds). */
    fun updateWithDelta(deltaTime: Double) {
        for (s in speckles) {
            // colors fade
            if (s.transitionProgress.position < 1.0) {
                s.transitionProgress.update(deltaTime * transitionSpeed)
            }
            // positions move
            val moveDelta = deltaTime * speed * 0.5
            if (moveDelta > 0) s.position.update(moveDelta)
            // pick a new random target when close to the current one
            val closeX = abs(s.position.x.position - s.position.x.target) < RETARGET_DISTANCE
            val closeY = abs(s.position.y.position - s.position.y.target) < RETARGET_DISTANCE
            if (closeX || closeY) {
                val x = random.nextDouble()
                val y = random.nextDouble()
                s.position.setTarget(x, y)
            }
        }
        setModified(false)
    }

    /** Fills and returns the data for the shader. The same object is reused. */
    fun buildFrame(): ColorfulXFrame {
        var n = 0
        frame.points.fill(0f)
        frame.colors.fill(0f)
        for (s in speckles) {
            if (!s.enabled) continue
            // Speed 0: a fixed layout that shows every color, not the moment it happened to stop.
            // The moving positions are kept, so motion carries on from them.
            val still = speed < STILL_SPEED
            frame.points[n * 2] = if (still) STILL_SPOTS[n * 2] else s.position.x.position.toFloat()
            frame.points[n * 2 + 1] = if (still) STILL_SPOTS[n * 2 + 1] else s.position.y.position.toFloat()
            val c = s.color
            frame.colors[n * 4] = c.l.toFloat()
            frame.colors[n * 4 + 1] = c.a.toFloat()
            frame.colors[n * 4 + 2] = c.b.toFloat()
            frame.colors[n * 4 + 3] = c.alpha.toFloat()
            n++
        }
        frame.pointCount = n
        frame.bias = bias.toFloat()
        frame.power = power.toFloat()
        frame.noise = noise.toFloat()
        return frame
    }

    private fun touch() = setModified(true)

    private fun setModified(value: Boolean) {
        renderInputWasModified = value
        lastRenderParametersUpdate = clock()
    }

    companion object {
        /** The shader has 8 color slots. */
        const val COLOR_SLOTS = 8

        /** Slider values this low count as stopped. */
        const val STILL_SPEED = 0.005

        /** x, y of each color when stopped, spread over the screen. */
        private val STILL_SPOTS =
            floatArrayOf(
                0.20f, 0.15f, 0.75f, 0.85f, 0.85f, 0.35f, 0.15f, 0.65f,
                0.80f, 0.08f, 0.25f, 0.95f, 0.50f, 0.50f, 0.50f, 0.22f,
            )
        private const val DEFAULT_FRAME_RATE = 60
        private const val RETARGET_DISTANCE = 0.125
    }
}
