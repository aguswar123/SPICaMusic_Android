package me.spica27.spicamusic.addons.animation

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.IntOffset
import androidx.datastore.preferences.core.stringPreferencesKey

// Rows animation: how the Albums and Artists cards move when their grid count changes.
internal val RowsOnKey = stringPreferencesKey("rows_anim_on")
internal val RowsTypeKey = stringPreferencesKey("rows_anim_type")
internal val RowsDampingKey = stringPreferencesKey("rows_anim_damping")
internal val RowsStiffnessKey = stringPreferencesKey("rows_anim_stiffness")
internal val RowsTimeKey = stringPreferencesKey("rows_anim_time")
internal val RowsEasingKey = stringPreferencesKey("rows_anim_easing")
internal val RowsStyleKey = stringPreferencesKey("rows_anim_style")

// Style: Scale = slide and grow or shrink, Slide = slide only (the size snaps), Fade = slide and fade in.
internal const val RowsStyleScale = 0
internal const val RowsStyleSlide = 1
internal const val RowsStyleFade = 2
internal const val RowsTypeSpring = 0
internal const val RowsTypeTween = 1
internal const val RowsEaseLinear = 0
internal const val RowsEaseSmooth = 1
internal const val RowsEaseEmphasized = 2

// Low bouncy and medium low stiffness: the values of the approved demo.
internal const val RowsDefaultDamping = 0.75f
internal const val RowsDefaultStiffness = 400f
internal const val RowsDefaultTime = 450f

@Immutable
internal data class RowsAnimation(
    val on: Boolean,
    val spring: Boolean,
    val damping: Float,
    val stiffness: Float,
    val time: Float,
    val easing: Int,
    val style: Int,
)

@Composable
internal fun rememberRowsAnimation() =
    RowsAnimation(
        on = rememberTabsValue(RowsOnKey, 1f) > 0.5f,
        spring = rememberTabsValue(RowsTypeKey, RowsTypeSpring.toFloat()).toInt() == RowsTypeSpring,
        damping = rememberTabsValue(RowsDampingKey, RowsDefaultDamping),
        stiffness = rememberTabsValue(RowsStiffnessKey, RowsDefaultStiffness),
        time = rememberTabsValue(RowsTimeKey, RowsDefaultTime),
        easing = rememberTabsValue(RowsEasingKey, RowsEaseEmphasized.toFloat()).toInt(),
        style = rememberTabsValue(RowsStyleKey, RowsStyleScale.toFloat()).toInt(),
    )

internal fun rowsEasing(id: Int): Easing =
    when (id) {
        RowsEaseLinear -> LinearEasing
        RowsEaseSmooth -> CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
        else -> CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    }

/** Progress of the move, 0 to 1 (a spring may go a little past 1). */
internal fun rowsFloatSpec(a: RowsAnimation): FiniteAnimationSpec<Float> =
    if (a.spring) {
        spring(dampingRatio = a.damping, stiffness = a.stiffness)
    } else {
        tween(durationMillis = a.time.toInt(), easing = rowsEasing(a.easing))
    }

/** The same motion for the grid's own item placement, so cards and their scale stay in step. */
internal fun rowsOffsetSpec(a: RowsAnimation): FiniteAnimationSpec<IntOffset> =
    if (a.spring) {
        spring(dampingRatio = a.damping, stiffness = a.stiffness)
    } else {
        tween(durationMillis = a.time.toInt(), easing = rowsEasing(a.easing))
    }
