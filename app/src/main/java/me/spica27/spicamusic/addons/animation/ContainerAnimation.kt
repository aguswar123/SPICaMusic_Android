package me.spica27.spicamusic.addons.animation

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlin.math.sqrt

// Album and artist animation: the album or artist page opens out of its card and closes back into it.
internal val ContainerOnKey = stringPreferencesKey("container_anim_on")
internal val ContainerDampingKey = stringPreferencesKey("container_anim_damping")
internal val ContainerStiffnessKey = stringPreferencesKey("container_anim_stiffness")
internal val ContainerFadeOpenKey = stringPreferencesKey("container_anim_fade_open")
internal val ContainerFadeCloseKey = stringPreferencesKey("container_anim_fade_close")
internal val ContainerCardCornerKey = stringPreferencesKey("container_anim_card_corner")
internal val ContainerScreenCornerKey = stringPreferencesKey("container_anim_screen_corner")
internal val ContainerHomeScaleKey = stringPreferencesKey("container_anim_home_scale")
internal val ContainerHomeDimKey = stringPreferencesKey("container_anim_home_dim")

// The values of the approved demo.
internal const val ContainerDefaultDamping = 0.88f
internal const val ContainerDefaultStiffness = 150f
internal const val ContainerDefaultFadeOpen = 0.5f
internal const val ContainerDefaultFadeClose = 0.5f
internal const val ContainerDefaultCardCorner = 25f
internal const val ContainerDefaultScreenCorner = 40f
internal const val ContainerDefaultHomeScale = 0.92f
internal const val ContainerDefaultHomeDim = 0.55f

@Immutable
internal data class ContainerAnimation(
    val on: Boolean,
    val damping: Float,
    val stiffness: Float,
    /** Where the card to page fade ends, as a share of the movement time (1 = when the page lands). */
    val fadeOpen: Float,
    val fadeClose: Float,
    val cardCorner: Float,
    val screenCorner: Float,
    val homeScale: Float,
    val homeDim: Float,
)

@Composable
internal fun rememberContainerAnimation() =
    ContainerAnimation(
        on = rememberTabsValue(ContainerOnKey, 1f) > 0.5f,
        damping = rememberTabsValue(ContainerDampingKey, ContainerDefaultDamping),
        stiffness = rememberTabsValue(ContainerStiffnessKey, ContainerDefaultStiffness),
        fadeOpen = rememberTabsValue(ContainerFadeOpenKey, ContainerDefaultFadeOpen),
        fadeClose = rememberTabsValue(ContainerFadeCloseKey, ContainerDefaultFadeClose),
        cardCorner = rememberTabsValue(ContainerCardCornerKey, ContainerDefaultCardCorner),
        screenCorner = rememberTabsValue(ContainerScreenCornerKey, ContainerDefaultScreenCorner),
        homeScale = rememberTabsValue(ContainerHomeScaleKey, ContainerDefaultHomeScale),
        homeDim = rememberTabsValue(ContainerHomeDimKey, ContainerDefaultHomeDim),
    )

/** Opening and closing use the same spring, so the close looks like the open. */
internal fun containerMoveSpec(a: ContainerAnimation): FiniteAnimationSpec<Float> =
    spring(dampingRatio = a.damping, stiffness = a.stiffness)

/** About how long the spring takes to settle, in ms. The fade settings are a share of this. */
internal fun containerSettleMillis(a: ContainerAnimation): Int =
    (5300f / (a.damping * sqrt(a.stiffness))).toInt().coerceAtLeast(1)

/** Smooth 0 to 1 curve for the card to page fade. */
internal fun containerSmoothStep(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
