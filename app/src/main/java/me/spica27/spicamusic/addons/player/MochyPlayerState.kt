package me.spica27.spicamusic.addons.player

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.util.lerp
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Open amount of the player (0 = mini player, 1 = full) and where the mini player's parts are. */
@Stable
internal class MochyPlayerState(
    private val scope: CoroutineScope,
) {
    val progress = Animatable(0f, visibilityThreshold = 0.0005f).apply { updateBounds(0f, 1f) }

    // Reported by the mini player, in root pixels. The morph starts from these.
    var pill by mutableStateOf(Rect.Zero)
    var art by mutableStateOf(Rect.Zero)
    var title by mutableStateOf(Rect.Zero)
    var artist by mutableStateOf(Rect.Zero)
    var play by mutableStateOf(Rect.Zero)
    var next by mutableStateOf(Rect.Zero)
    var pillRadius by mutableFloatStateOf(0f)
    var artRadius by mutableFloatStateOf(0f)
    var titleSize by mutableFloatStateOf(16f)
    var icon by mutableFloatStateOf(24f)

    /** The standard mini player's outline: width in dp and opacity. */
    var outline by mutableFloatStateOf(0f)
    var outlineAlpha by mutableFloatStateOf(0f)

    // Pictures of the real mini player's words and buttons, and the colors of its bar.
    var titlePicture by mutableStateOf<GraphicsLayer?>(null)
    var playPicture by mutableStateOf<GraphicsLayer?>(null)
    var nextPicture by mutableStateOf<GraphicsLayer?>(null)
    var barColor by mutableStateOf(Color.Unspecified)
    var barTint by mutableStateOf(Color.Unspecified)
    var barContent by mutableStateOf(Color.Unspecified)
    // Size of the mini player next button relative to its default (1 = default).
    var nextScale by mutableFloatStateOf(1f)

    /** The player is shrunk to make room for its settings, so the page shows around it. */
    var editing by mutableStateOf(false)

    // For the STEMFY player's one video cover: where the big cover is, and what is over or under it.
    var coverRect by mutableStateOf(Rect.Zero)
    var coverRadius by mutableFloatStateOf(0f)
    var coverRest by mutableFloatStateOf(1f)
    var coverFull by mutableStateOf(false)
    var hasVideo by mutableStateOf(false)
    var panelOpen by mutableStateOf(false)

    /** 1 with the cover in place, 0 while the lyrics have it. */
    var coverFade by mutableFloatStateOf(1f)

    /** Mini players on screen. */
    var minis by mutableIntStateOf(0)

    /** Where the player was last sent. */
    var expanded by mutableStateOf(false)
        private set

    val visible by derivedStateOf { expanded || progress.value > 0.001f }

    // A finger is on the sheet: the pages behind are drawn before it moves.
    private var touched by mutableStateOf(false)

    /** The card's corners are gone, so nothing shows behind them. */
    var squared by mutableStateOf(false)

    /** The full player is up and hides everything behind it. */
    val coversScreen by derivedStateOf { expanded && !editing && !touched && squared && progress.value >= 0.999f }

    /** Top edge of the sheet in px, or a huge value while the player is closed. */
    val sheetTop by derivedStateOf { if (!visible) Float.MAX_VALUE else lerp(pill.top, 0f, progress.value.coerceAtMost(1f)) }

    private var held = 0f

    /** How long opening and closing takes, from the Animations list. */
    var durationMs = PLAYER_DURATION

    // Counts what was asked of the sheet, so that a waiting close gives way to anything newer.
    private var move = 0

    /** "Ride and drop" is chosen in the Animations list. */
    var ride = false

    // Chosen when a trip starts from one end, so the cover's path never changes on the way.
    private var dropping by mutableStateOf(false)

    /**
     * The landing, 0 to 1 and back to 0: the cover arrives a little high and the bar a little low,
     * and both glide to their places. One way only, never past them.
     */
    private val settle = Animatable(0f)

    /** How far below its place the bar is, in px. */
    fun barSettle(): Float = art.height * 0.1f * settle.value

    /** How far above its place the cover is on screen, in px, as a negative number. */
    fun coverSettle(): Float = -art.height * 0.25f * settle.value

    /**
     * How far along its way the cover is when the card is [progress] up. With "Ride and drop" a
     * closing cover stays full size on the card until its foot meets the bar's, and only then
     * shrinks. [miniFoot] is the small cover's foot from the bar's top, [bigFoot] the big one's
     * from the card's top, and [travel] how far the card's top goes.
     */
    fun coverProgress(
        miniFoot: Float,
        bigFoot: Float,
        travel: Float,
        progress: Float,
    ): Float {
        val p = progress.coerceIn(0f, 1f)
        if (!dropping || travel <= 0f) return p
        val x = p / ((bigFoot - miniFoot) / travel).coerceIn(0.2f, 0.8f)
        // The corner of the curve is rounded off, so the shrinking does not start with a kink.
        return when {
            x <= 0.8f -> x
            x >= 1.2f -> 1f
            else -> x - (x - 0.8f) * (x - 0.8f) / 0.8f
        }
    }

    // Builds up over the last bit of the way down, so nothing jumps, then eases off.
    private fun settleOnLanding(mine: Int) {
        if (progress.value < 0.2f) return
        scope.launch {
            snapshotFlow { progress.value }.first { it < 0.12f }
            if (mine == move) {
                settle.animateTo(1f, tween(120, easing = FastOutSlowInEasing))
                settle.animateTo(0f, tween(220, easing = LinearOutSlowInEasing))
            }
        }
    }

    fun open() {
        move++
        if (progress.value <= 0.001f) dropping = false
        touched = false
        expanded = true
        scope.launch { progress.glideTo(1f, durationMs) }
    }

    fun close() {
        val mine = ++move
        val wasCovering = coversScreen
        if (progress.value >= 0.999f) dropping = ride
        settleOnLanding(mine)
        touched = false
        expanded = false
        scope.launch {
            if (wasCovering) {
                // The pages behind were not being drawn. They are, before anything moves.
                progress.stop()
                withFrameNanos {}
                withFrameNanos {}
            }
            if (mine == move) progress.glideTo(0f, durationMs)
        }
    }

    /** A finger takes the sheet. */
    fun grab() {
        move++
        if (progress.value >= 0.999f) dropping = ride
        if (progress.value <= 0.001f) dropping = false
        touched = true
        held = progress.value.coerceAtMost(1f)
        scope.launch(start = CoroutineStart.UNDISPATCHED) { progress.stop() }
    }

    /** [dy] in px, down is positive. */
    fun drag(dy: Float) {
        val span = pill.top.coerceAtLeast(1f)
        held = (held - dy / span).coerceIn(0f, 1f)
        val target = held
        scope.launch(start = CoroutineStart.UNDISPATCHED) { progress.snapTo(target) }
    }

    /**
     * Mochy's release rule: a fast finger wins, else it needs 36dp of travel.
     * [velocity] is px/s and [travelled] px, both down positive.
     */
    fun release(
        velocity: Float,
        travelled: Float,
        wasOpen: Boolean,
        density: Float,
    ) {
        val speed = 300f * density
        val far = 36f * density
        val open =
            when {
                velocity < -speed -> true
                velocity > speed -> false
                wasOpen -> travelled <= far
                else -> -travelled > far
            }
        val target = if (open) 1f else 0f
        val v = -velocity / pill.top.coerceAtLeast(1f)
        val mine = ++move
        if (!open) settleOnLanding(mine)
        touched = false
        expanded = open
        scope.launch { progress.glideTo(target, durationMs, v) }
    }
}

internal val LocalMochyPlayer = staticCompositionLocalOf<MochyPlayerState?> { null }
