package me.spica27.spicamusic.addons.license

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import me.spica27.spicamusic.R

private fun Context.readParagraphs(path: String): List<String> =
    assets
        .open(path)
        .bufferedReader()
        .use { it.readText() }
        .split("\n\n")
        .map { it.trim('\n') }
        .filter { it.isNotBlank() }

/** Short fork notice followed by the original SPICaMusic MIT notice. */
@Composable
fun rememberNoticeText(): List<String> {
    val context = LocalContext.current
    val notice = stringResource(R.string.license_fork_notice)
    return remember(context, notice) {
        listOf(notice) + context.readParagraphs("license/mit-spicamusic.txt")
    }
}

@Composable
fun rememberGplText(): List<String> {
    val context = LocalContext.current
    return remember(context) { context.readParagraphs("license/gpl-3.0.txt") }
}
