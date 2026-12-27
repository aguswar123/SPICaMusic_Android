/*
 * Kotlin port of Morphlet (https://github.com/rit3zh/morphlet).
 * Copyright (c) 2026 rit3zh. MIT License, see NOTICE.md.
 */
package me.spica27.spicamusic.addons.morphlet

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import kotlin.coroutines.cancellation.CancellationException

private val DarkCardColor = Color(0xFF1C1C1E)

/**
 * A floating tray in its own window. Its content sees the same theme and composition locals as
 * the place where this is called.
 */
@Composable
internal fun MorphletTray(
    open: Boolean,
    onDismissRequest: () -> Unit,
    animation: MorphletAnimation,
    title: String,
    dismissible: Boolean = true,
    draggable: Boolean = true,
    fadeOnDrag: Boolean = true,
    origin: MorphletOrigin? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val activity = LocalActivity.current ?: return
    val parentContext = rememberCompositionContext()
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val currentContent by rememberUpdatedState(content)
    val currentDark by rememberUpdatedState(dark)
    val controller =
        remember(activity) {
            MorphletController(activity) {
                ComposeView(activity).apply {
                    setParentCompositionContext(parentContext)
                    setContent {
                        CompositionLocalProvider(
                            LocalContentColor provides if (currentDark) Color.White else DarkCardColor,
                        ) {
                            Column(Modifier.fillMaxWidth()) { currentContent() }
                        }
                    }
                }
            }
        }
    SideEffect {
        controller.animation = animation
        controller.title = title
        controller.dismissible = dismissible
        controller.draggable = draggable
        controller.fadesOnDrag = fadeOnDrag
        controller.origin = origin
        controller.cardColor = (if (dark) DarkCardColor else Color.White).toArgb()
        controller.onDismissRequest = onDismissRequest
    }
    LaunchedEffect(controller, open) {
        if (!open) {
            controller.close()
            return@LaunchedEffect
        }
        // Copy the item's contents before it is hidden. Without a copy the tray just slides.
        controller.originSnapshot =
            origin?.let {
                try {
                    it.layer.toImageBitmap().asAndroidBitmap()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    null
                }
            }
        controller.open()
    }
    DisposableEffect(controller) {
        onDispose { controller.drop() }
    }
}

/**
 * Scrolls tray content only when it is taller than the card. While it fits, swipes stay with the
 * tray, so it can also be pulled upwards.
 */
@Composable
internal fun Modifier.morphletScroll(): Modifier {
    val state = rememberScrollState()
    return verticalScroll(state, enabled = state.canScrollForward || state.canScrollBackward)
}
