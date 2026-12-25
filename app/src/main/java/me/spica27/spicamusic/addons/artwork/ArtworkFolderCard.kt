package me.spica27.spicamusic.addons.artwork

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.R
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutSectionCard

/** First card of the Thumbnails screen: where downloaded and chosen artwork is saved. */
@Composable
internal fun ArtworkFolderCard() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.artwork_folder_failed)
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val ok = withContext(Dispatchers.IO) { runCatching { ArtworkFolder.choose(context, uri) }.isSuccess }
                if (!ok) Toast.makeText(context, failed, Toast.LENGTH_LONG).show()
            }
        }
    AboutSectionCard(title = stringResource(R.string.artwork_folder)) {
        AboutRow(
            title = stringResource(if (ArtworkFolder.label == null) R.string.artwork_folder_choose else R.string.artwork_folder_change),
            subtitle = ArtworkFolder.label ?: stringResource(R.string.artwork_folder_none),
            icon = Icons.Default.Image,
            onClick = { picker.launch(null) },
        )
    }
}
