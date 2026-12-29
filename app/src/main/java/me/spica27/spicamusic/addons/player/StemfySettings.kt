package me.spica27.spicamusic.addons.player

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.intPreferencesKey
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.core.preferences.PreferencesManager
import org.koin.compose.koinInject

internal enum class StemfyCoverShape(
    @StringRes val label: Int,
) {
    Rounded(R.string.stemfy_shape_rounded),
    Square(R.string.stemfy_shape_square),
    FullWidth(R.string.stemfy_shape_full),
}

/** [size] is the cover's width in percent of the room it has. */
internal data class StemfyLook(
    val shape: StemfyCoverShape = StemfyCoverShape.Rounded,
    val size: Int = 100,
)

private val ShapeKey = intPreferencesKey("stemfy_cover_shape")
private val SizeKey = intPreferencesKey("stemfy_cover_size")

@Composable
internal fun rememberStemfyLook(): StemfyLook {
    val prefs = koinInject<PreferencesManager>()
    val shapeFlow = remember(prefs) { prefs.getInt(ShapeKey, 0) }
    val sizeFlow = remember(prefs) { prefs.getInt(SizeKey, 100) }
    val shape by shapeFlow.collectWarm(ShapeKey.name, 0)
    val size by sizeFlow.collectWarm(SizeKey.name, 100)
    return StemfyLook(StemfyCoverShape.entries.getOrElse(shape) { StemfyCoverShape.Rounded }, size.coerceIn(70, 100))
}

/** A sheet over the player, so every change is seen at once. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StemfyCustomizeSheet(onDismiss: () -> Unit) {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val look = rememberStemfyLook()
    ModalBottomSheet(onDismissRequest = onDismiss, scrimColor = Color.Black.copy(alpha = 0.1f)) {
        Column(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.stemfy_customize), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.stemfy_cover_shape), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StemfyCoverShape.entries.forEach { shape ->
                    FilterChip(
                        selected = look.shape == shape,
                        onClick = { scope.launch { prefs.setInt(ShapeKey, shape.ordinal) } },
                        label = { Text(stringResource(shape.label)) },
                    )
                }
            }
            if (look.shape != StemfyCoverShape.FullWidth) {
                Text(stringResource(R.string.stemfy_cover_size, look.size), style = MaterialTheme.typography.titleSmall)
                Slider(
                    value = look.size.toFloat(),
                    onValueChange = {
                        val next = (it / 5f).roundToInt() * 5
                        if (next != look.size) scope.launch { prefs.setInt(SizeKey, next) }
                    },
                    valueRange = 70f..100f,
                    steps = 5,
                )
            }
        }
    }
}
