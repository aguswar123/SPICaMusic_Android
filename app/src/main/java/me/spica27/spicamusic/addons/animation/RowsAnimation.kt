package me.spica27.spicamusic.addons.animation

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.stringPreferencesKey

// Rows animation: how the Albums and Artists cards move when their grid count changes.
internal val RowsOnKey = stringPreferencesKey("rows_anim_on")
internal val RowsTypeKey = stringPreferencesKey("rows_anim_type")
internal val RowsDampingKey = stringPreferencesKey("rows_anim_damping")
internal val RowsStiffnessKey = stringPreferencesKey("rows_anim_stiffness")
internal val RowsTimeKey = stringPreferencesKey("rows_anim_time")
internal val RowsEasingKey = stringPreferencesKey("rows_anim_easing")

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
    )

internal fun rowsEasing(id: Int): Easing =
    when (id) {
        RowsEaseLinear -> LinearEasing
        RowsEaseSmooth -> CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
        else -> CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    }
