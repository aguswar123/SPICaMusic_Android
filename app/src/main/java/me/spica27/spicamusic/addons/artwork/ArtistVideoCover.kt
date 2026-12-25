package me.spica27.spicamusic.addons.artwork

import me.spica27.spicamusic.addons.colorfulx.isColorfulXArtist
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import me.spica27.spicamusic.addons.albumpage.AlbumCoverBlur
import me.spica27.spicamusic.addons.albumpage.COVER_RATIO
import me.spica27.spicamusic.addons.mainscreen.HazeBand
import me.spica27.spicamusic.addons.mainscreen.HazeValues
import java.io.File

/** The artist's video file, null = show the still picture. */
@Composable
internal fun rememberArtistVideo(target: ArtworkTarget): File? {
    val stamp = ArtistArtworkStore.videoStamp(target)
    return remember(target, stamp) { stamp?.let { ArtistArtworkStore.videoFile(target) } }
}

/**
 * The moving cover over [poster]. It pauses when scrolled off the screen, when the app is not in
 * front and while the Artwork panel is open.
 */
@Composable
internal fun ArtistVideoCover(
    video: File,
    scrolled: () -> Float,
    width: Int,
    parallax: Float,
    poster: @Composable () -> Unit,
) {
    val onScreen by remember(scrolled, width, parallax) {
        derivedStateOf {
            val height = width * COVER_RATIO
            val y = scrolled()
            height + minOf(y, height) * parallax - y > 0f
        }
    }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    Box(Modifier.fillMaxSize()) {
        poster()
        LoopingVideo(
            uri = android.net.Uri.fromFile(video).toString(),
            playing = onScreen && lifecycle.isAtLeast(Lifecycle.State.RESUMED) && !ArtworkUi.open,
            modifier = Modifier.matchParentSize(),
        )
        // A soft bottom edge, so the live blur has no hard line where the video ends.
        // Not with ColorfulX: there the whole cover fades out, and this would leave a dark strip.
        if (!isColorfulXArtist()) {
            val page = MaterialTheme.colorScheme.background
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.14f)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, page))),
            )
        }
    }
}

/** The "Cover blur" settings applied live to the moving picture. Needs Android 12 or newer. */
@OptIn(ExperimentalHazeApi::class)
@Composable
internal fun LiveCoverBlur(
    state: HazeState,
    blur: AlbumCoverBlur,
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    HazeBand(
        state,
        HazeValues(true, blur.amount, blur.tint, blur.noise, 0f, blur.progressive, blur.start, blur.end),
        MaterialTheme.colorScheme.background,
        (blur.down - blur.top).dp,
        false,
        HazePerformanceMode.Performance,
        Modifier,
    )
}
