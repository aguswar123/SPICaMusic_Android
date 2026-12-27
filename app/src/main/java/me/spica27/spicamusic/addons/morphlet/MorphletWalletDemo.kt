/*
 * Kotlin / Compose port of Morphlet (https://github.com/rit3zh/morphlet).
 * Copyright (c) 2026 rit3zh. MIT License, see NOTICE.md.
 */
package me.spica27.spicamusic.addons.morphlet

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import me.spica27.spicamusic.R

/** The pages of the demo tray. */
internal enum class MorphletWalletPage { Menu, PrivateKey, Words }

private val Blue = Color(0xFF007AFF)
private val RecoveryWords = "solar velvet harbor lumen cobalt meadow quartz anchor tundra saffron echo willow".split(" ")

@Composable
internal fun MorphletWalletContent(
    page: MorphletWalletPage,
    longContent: Boolean,
    onPage: (MorphletWalletPage) -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().morphletScroll().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (page) {
            MorphletWalletPage.Menu -> {
                Title(R.string.morphlet_wallet_title, onClose)
                MenuRow(stringResource(R.string.morphlet_wallet_key)) { onPage(MorphletWalletPage.PrivateKey) }
                MenuRow(stringResource(R.string.morphlet_wallet_words)) { onPage(MorphletWalletPage.Words) }
                if (longContent) {
                    repeat(20) { index -> MenuRow(stringResource(R.string.morphlet_demo_row, index + 1)) {} }
                }
            }

            MorphletWalletPage.PrivateKey -> {
                Title(R.string.morphlet_key_title, onClose)
                Muted(stringResource(R.string.morphlet_key_text))
                Muted(stringResource(R.string.morphlet_key_tips))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Pill(R.string.morphlet_cancel, primary = false) { onPage(MorphletWalletPage.Menu) }
                    Pill(R.string.morphlet_reveal, primary = true, onClick = onClose)
                }
            }

            MorphletWalletPage.Words -> {
                Title(R.string.morphlet_words_title, onClose)
                Muted(stringResource(R.string.morphlet_words_text))
                RecoveryWords.chunked(3).forEach { line ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        line.forEach { word ->
                            Text(
                                word,
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(tint())
                                        .padding(8.dp),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
                Row { Pill(R.string.morphlet_saved, primary = true) { onPage(MorphletWalletPage.Menu) } }
            }
        }
    }
}

@Composable
private fun tint() = LocalContentColor.current.copy(alpha = 0.06f)

@Composable
private fun Title(
    @StringRes title: Int,
    onClose: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(title),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Box(
            Modifier.size(32.dp).clip(CircleShape).background(tint()).clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Close, stringResource(R.string.morphlet_close), Modifier.size(18.dp))
        }
    }
}

@Composable
private fun Muted(text: String) {
    Text(text, color = LocalContentColor.current.copy(alpha = 0.6f), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun MenuRow(
    text: String,
    onClick: () -> Unit,
) {
    Text(
        text,
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(tint())
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        fontWeight = FontWeight.Medium,
    )
}

@Composable
private fun RowScope.Pill(
    @StringRes label: Int,
    primary: Boolean,
    onClick: () -> Unit,
) {
    Text(
        stringResource(label),
        modifier =
            Modifier
                .weight(1f)
                .clip(CircleShape)
                .background(if (primary) Blue else tint())
                .clickable(onClick = onClick)
                .padding(vertical = 14.dp),
        color = if (primary) Color.White else LocalContentColor.current,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
    )
}
