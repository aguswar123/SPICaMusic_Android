package me.spica27.spicamusic.addons.debug

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.rememberAddonManager
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject
import kotlin.math.roundToInt

// Last place of the button, kept while the app runs.
private var savedPosition: Offset? = null

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

/**
 * Hook for AppScaffold: the floating record button, shown on every screen while the Debug
 * recorder add-on is on. Tap = start / stop. Drag = move.
 */
@Composable
fun DebugRecorderOverlay() {
    val manager = rememberAddonManager()
    val activeFlow = remember(manager) { manager.isActive(DebugAddon) }
    val active by activeFlow.collectAsStateWithLifecycle(initialValue = false)
    val recording by DebugRecorder.recording.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val prefs = koinInject<PreferencesManager>()
    val window = remember(context) { context.findActivity()?.window }

    // Switching the add-on off while recording ends and saves the recording.
    LaunchedEffect(active) {
        if (!active && DebugRecorder.recording.value) {
            DebugRecorder.stopAsync(context) { name -> savedToast(context, name) }
        }
    }
    if (!active) return

    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(recording) {
        while (recording) {
            now = SystemClock.elapsedRealtime()
            delay(1000)
        }
    }
    val seconds = ((now - DebugRecorder.startedAt) / 1000).coerceAtLeast(0)
    val label = stringResource(R.string.dbg_cd_record)
    val density = LocalDensity.current

    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(8.dp)) {
        val buttonSize = 48.dp
        val maxX = with(density) { (maxWidth - buttonSize).toPx() }.coerceAtLeast(0f)
        val maxY = with(density) { (maxHeight - buttonSize).toPx() }.coerceAtLeast(0f)
        var position by remember { mutableStateOf(savedPosition ?: Offset(maxX, maxY * 0.25f)) }
        val shown = Offset(position.x.coerceIn(0f, maxX), position.y.coerceIn(0f, maxY))

        Box(
            Modifier
                .offset { IntOffset(shown.x.roundToInt(), shown.y.roundToInt()) }
                .size(buttonSize)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(if (recording) Color(0xFFD32F2F) else MaterialTheme.colorScheme.surfaceContainerHighest)
                .semantics { contentDescription = label }
                .clickable {
                    if (recording) {
                        DebugRecorder.stopAsync(context) { name -> savedToast(context, name) }
                    } else {
                        DebugRecorder.startAsync(context, window, prefs)
                    }
                }.pointerInput(maxX, maxY) {
                    detectDragGestures(onDragEnd = { savedPosition = position }) { change, amount ->
                        change.consume()
                        position =
                            Offset(
                                (position.x + amount.x).coerceIn(0f, maxX),
                                (position.y + amount.y).coerceIn(0f, maxY),
                            )
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            if (recording) {
                Text(
                    text = "%d:%02d".format(seconds / 60, seconds % 60),
                    color = Color.White,
                    fontSize = 12.sp,
                )
            } else {
                Box(Modifier.size(16.dp).clip(CircleShape).background(Color(0xFFD32F2F)))
            }
        }
    }
}

private fun savedToast(
    context: Context,
    name: String?,
) {
    val app = context.applicationContext
    val text = if (name != null) app.getString(R.string.dbg_saved, name) else app.getString(R.string.dbg_save_failed)
    Toast.makeText(app, text, Toast.LENGTH_LONG).show()
}
