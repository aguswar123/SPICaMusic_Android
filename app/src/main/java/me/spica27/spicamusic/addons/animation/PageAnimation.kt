package me.spica27.spicamusic.addons.animation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlin.math.roundToInt

/** The saved values of one direction (opening or closing) of the default page animation. */
internal class PageMoveKeys(
    prefix: String,
) {
    val time = stringPreferencesKey("${prefix}_time")
    val easing = stringPreferencesKey("${prefix}_easing")
    val offset = stringPreferencesKey("${prefix}_offset")
    val shift = stringPreferencesKey("${prefix}_shift")
    val size = stringPreferencesKey("${prefix}_size")
    val fadeTime = stringPreferencesKey("${prefix}_fade_time")
    val fadeFront = stringPreferencesKey("${prefix}_fade_front")
    val fadeBehind = stringPreferencesKey("${prefix}_fade_behind")
}

internal val OpenKeys = PageMoveKeys("page_anim_open")
internal val CloseKeys = PageMoveKeys("page_anim_close")

/** Defaults are the app's original animation. "Front" is the page that slides, "behind" the other one. */
internal data class PageMove(
    val time: Float = 400f,
    val easing: Int = 0,
    val offset: Float = 100f,
    val shift: Float = 25f,
    val size: Float = 95f,
    val fadeTime: Float = 200f,
    val fadeFront: Boolean = true,
    val fadeBehind: Boolean = true,
)

internal fun easingOf(index: Int): Easing =
    when (index) {
        1 -> LinearOutSlowInEasing
        2 -> LinearEasing
        3 -> CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
        else -> FastOutSlowInEasing
    }

@Composable
internal fun rememberPageMove(keys: PageMoveKeys): PageMove {
    val d = PageMove()

    @Composable
    fun value(
        key: Preferences.Key<String>,
        default: Float,
    ) = rememberTabsValue(key, default)

    return PageMove(
        time = value(keys.time, d.time),
        easing = value(keys.easing, 0f).roundToInt(),
        offset = value(keys.offset, d.offset),
        shift = value(keys.shift, d.shift),
        size = value(keys.size, d.size),
        fadeTime = value(keys.fadeTime, d.fadeTime),
        fadeFront = value(keys.fadeFront, 1f) > 0.5f,
        fadeBehind = value(keys.fadeBehind, 1f) > 0.5f,
    )
}

/** The default page animation with the saved settings. */
internal class PageAnimation(
    private val openMove: PageMove,
    private val closeMove: PageMove,
) {
    fun open(): ContentTransform {
        val m = openMove
        val easing = easingOf(m.easing)
        val time = m.time.roundToInt()
        val fade = tween<Float>(m.fadeTime.roundToInt())
        var enter = slideInHorizontally(tween(time, easing = easing)) { (it * m.offset / 100f).roundToInt() }
        if (m.fadeFront) enter += fadeIn(fade)
        var exit =
            slideOutHorizontally(tween(time, easing = easing)) { (-it * m.shift / 100f).roundToInt() } +
                scaleOut(tween(time, easing = easing), targetScale = m.size / 100f)
        if (m.fadeBehind) exit += fadeOut(fade)
        return enter togetherWith exit
    }

    fun close(): ContentTransform {
        val m = closeMove
        val easing = easingOf(m.easing)
        val time = m.time.roundToInt()
        val fade = tween<Float>(m.fadeTime.roundToInt())
        var enter =
            slideInHorizontally(tween(time, easing = easing)) { (-it * m.shift / 100f).roundToInt() } +
                scaleIn(tween(time, easing = easing), initialScale = m.size / 100f)
        if (m.fadeBehind) enter += fadeIn(fade)
        var exit = slideOutHorizontally(tween(time, easing = easing)) { (it * m.offset / 100f).roundToInt() }
        if (m.fadeFront) exit += fadeOut(fade)
        return enter togetherWith exit
    }
}

@Composable
internal fun rememberPageAnimation() = PageAnimation(rememberPageMove(OpenKeys), rememberPageMove(CloseKeys))
