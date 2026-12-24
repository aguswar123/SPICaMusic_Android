package me.spica27.spicamusic.addons.animation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import me.spica27.spicamusic.addons.mainscreen.rememberMainScreenUiActive
import me.spica27.spicamusic.ui.navigation.AlbumDetailRoute
import me.spica27.spicamusic.ui.navigation.AppNavigator
import me.spica27.spicamusic.ui.navigation.ArtistDetailRoute
import me.spica27.spicamusic.ui.navigation.Route

/**
 * Album and artist cards open into their page and close back into the card: one solid window
 * that grows out of the card, while the card fades into the page inside it.
 * Only with Add-ons and Main screen UI on and the Animation switch on; otherwise [LocalContainerHost] is null.
 */
internal class ContainerHost(
    val scope: SharedTransitionScope,
    val anim: ContainerAnimation,
) {
    /** The home screen behind shrinks while the page opens, only if a card is there to open from. */
    fun forward(top: Route?): ContentTransform? {
        val key = containerKeyOf(top) ?: return null
        if (key !in ContainerRegistry.corners) return null
        ContainerRegistry.opened.add(key)
        return EnterTransition.None togetherWith scaleOut(targetScale = anim.homeScale, animationSpec = containerMoveSpec(anim))
    }

    /** Closing, and the back gesture: the page closes into the card it opened from. */
    fun back(route: Route?): ContentTransform? {
        val key = containerKeyOf(route) ?: return null
        if (key !in ContainerRegistry.opened) return null
        return scaleIn(initialScale = anim.homeScale, animationSpec = containerMoveSpec(anim)) togetherWith ExitTransition.None
    }
}

internal val LocalContainerHost = staticCompositionLocalOf<ContainerHost?> { null }

/** What cards and pages tell each other. Plain maps, because they are read while drawing. */
internal object ContainerRegistry {
    /** Cards on screen now: key to card corner in dp (below 0 = a circle). */
    val corners = HashMap<String, Float>()

    /** Size of each card at rest, in px. */
    val sizes = HashMap<String, Size>()

    /** Pages that were opened out of a card. */
    val opened = HashSet<String>()

    /** The page on top before the last change, for the close animation. */
    var previousTop: Route? = null
}

internal fun containerKeyOf(route: Route?): String? =
    when (route) {
        is AlbumDetailRoute -> "album:${route.album.id}"
        is ArtistDetailRoute -> "artist:${route.artist.artistId}"
        else -> null
    }

@Composable
internal fun rememberContainerHost(
    scope: SharedTransitionScope,
    navigator: AppNavigator,
): ContainerHost? {
    val anim = rememberContainerAnimation()
    val mainUi = rememberMainScreenUiActive() == true
    val top = navigator.lastOrNull()
    SideEffect { ContainerRegistry.previousTop = top }
    return remember(scope, anim, mainUi) { if (anim.on && mainUi) ContainerHost(scope, anim) else null }
}

/** Provides the host to cards and pages, and dims the home screen while a page is open or closing. */
@Composable
internal fun ContainerHostBox(
    host: ContainerHost?,
    top: Route?,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalContainerHost provides host) {
        Box(Modifier.fillMaxSize()) {
            content()
            if (host != null) {
                val covered = containerKeyOf(top) != null
                val dim = animateFloatAsState(if (covered) host.anim.homeDim else 0f, containerMoveSpec(host.anim), label = "containerDim")
                if (host.scope.isTransitionActive) {
                    Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black.copy(alpha = dim.value.coerceIn(0f, 1f))) })
                }
            }
        }
    }
}

/** Wraps an album or artist page so it opens out of its card. */
@Composable
internal fun ContainerTarget(
    key: String,
    content: @Composable () -> Unit,
) {
    val host = LocalContainerHost.current
    if (host == null) {
        content()
        return
    }
    DisposableEffect(key) { onDispose { ContainerRegistry.opened.remove(key) } }
    Box(Modifier.fillMaxSize().containerTarget(key)) { content() }
}

private fun containerBounds(a: ContainerAnimation) =
    BoundsTransform { _, _ ->
        spring(dampingRatio = a.damping, stiffness = a.stiffness, visibilityThreshold = Rect.VisibilityThreshold)
    }

/** The window corner while it grows: from the card's own corner to the screen corner. */
private fun containerClip(
    key: String,
    host: ContainerHost,
    windowWidth: Float,
) = object : SharedTransitionScope.OverlayClip {
    override fun getClipPath(
        sharedContentState: SharedTransitionScope.SharedContentState,
        bounds: Rect,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Path {
        val size = ContainerRegistry.sizes[key]
        val cardWidth = size?.width ?: bounds.width
        val grown = if (windowWidth > cardWidth) ((bounds.width - cardWidth) / (windowWidth - cardWidth)).coerceIn(0f, 1f) else 1f
        val corner = ContainerRegistry.corners[key] ?: 0f
        val from = if (corner < 0f) minOf(cardWidth, size?.height ?: cardWidth) / 2f else corner * density.density
        val to = host.anim.screenCorner * density.density
        val radius = from + (to - from) * grown
        val path = Path()
        path.addRoundRect(RoundRect(Rect(Offset.Zero, bounds.size), CornerRadius(radius, radius)))
        path.translate(bounds.topLeft)
        return path
    }
}

/** The card: tags itself for its page and fades over the page inside the window. */
@Composable
internal fun Modifier.containerSource(
    key: String,
    cornerDp: Float,
): Modifier {
    val host = LocalContainerHost.current ?: return this
    DisposableEffect(key, cornerDp) {
        ContainerRegistry.corners[key] = cornerDp
        onDispose { ContainerRegistry.corners.remove(key) }
    }
    val visibility = LocalNavAnimatedContentScope.current
    val anim = host.anim
    val settle = containerSettleMillis(anim)
    val openFade = (settle * anim.fadeOpen).toInt().coerceAtLeast(1)
    val closeFade = (settle * anim.fadeClose).toInt().coerceAtLeast(1)
    val windowWidth = LocalWindowInfo.current.containerSize.width.toFloat()
    return with(host.scope) {
        this@containerSource
            .onSizeChanged {
                if (!host.scope.isTransitionActive) ContainerRegistry.sizes[key] = Size(it.width.toFloat(), it.height.toFloat())
            }.sharedBounds(
                sharedContentState = rememberSharedContentState(key),
                animatedVisibilityScope = visibility,
                enter = fadeIn(tween(closeFade, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(openFade, easing = FastOutSlowInEasing)),
                boundsTransform = containerBounds(anim),
                resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillWidth, Alignment.TopCenter),
                zIndexInOverlay = 2f,
                clipInOverlayDuringTransition = containerClip(key, host, windowWidth),
            )
    }
}

/** The page: always solid, it never fades. */
@Composable
internal fun Modifier.containerTarget(key: String): Modifier {
    val host = LocalContainerHost.current ?: return this
    val visibility = LocalNavAnimatedContentScope.current
    val windowWidth = LocalWindowInfo.current.containerSize.width.toFloat()
    return with(host.scope) {
        this@containerTarget.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = visibility,
            enter = EnterTransition.None,
            exit = ExitTransition.None,
            boundsTransform = containerBounds(host.anim),
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillWidth, Alignment.TopCenter),
            zIndexInOverlay = 1f,
            clipInOverlayDuringTransition = containerClip(key, host, windowWidth),
        )
    }
}
