package me.spica27.spicamusic.addons.ai

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.spica27.spicamusic.R
import me.spica27.spicamusic.ui.about.AboutRow
import me.spica27.spicamusic.ui.about.AboutSectionCard

/** Download, cancel or delete the beat model. */
@Composable
internal fun AutoMixModelCard() {
    val context = LocalContext.current.applicationContext
    val state by AutoMixModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { AutoMixModel.refresh(context) }
    val action = {
        when (state) {
            AutoMixModel.State.Ready -> AutoMixModel.delete(context)
            is AutoMixModel.State.Downloading -> AutoMixModel.cancel(context)
            else -> AutoMixModel.download(context)
        }
    }
    AboutSectionCard(title = stringResource(R.string.automix_model_section)) {
        AboutRow(
            title = stringResource(R.string.automix_model_title),
            subtitle =
                when (val current = state) {
                    AutoMixModel.State.Ready -> stringResource(R.string.automix_model_ready)
                    is AutoMixModel.State.Downloading ->
                        stringResource(R.string.automix_model_downloading, current.percent)
                    is AutoMixModel.State.Failed -> stringResource(R.string.automix_model_failed, current.message)
                    AutoMixModel.State.Missing -> stringResource(R.string.automix_model_missing)
                },
            icon = Icons.Default.AutoAwesome,
            // Only the button deletes, so a stray tap on the row cannot.
            onClick = { if (state != AutoMixModel.State.Ready) action() },
            trailingContent = {
                TextButton(onClick = action) {
                    Text(
                        stringResource(
                            when (state) {
                                AutoMixModel.State.Ready -> R.string.automix_model_delete
                                is AutoMixModel.State.Downloading -> R.string.automix_model_cancel
                                else -> R.string.automix_model_download
                            },
                        ),
                    )
                }
            },
        )
    }
}
