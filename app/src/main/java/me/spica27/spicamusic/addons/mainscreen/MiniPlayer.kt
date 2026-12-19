package me.spica27.spicamusic.addons.mainscreen

import me.spica27.spicamusic.addons.core.collectWarm
import androidx.annotation.StringRes
import me.spica27.spicamusic.addons.player.LocalMochyPlayer
import me.spica27.spicamusic.addons.player.MochyPlayButton
import me.spica27.spicamusic.addons.player.MochySkipButton
import me.spica27.spicamusic.addons.player.mochyMiniGestures
import me.spica27.spicamusic.addons.player.reportBounds
import android.os.Build
import androidx.compose.foundation.background
import com.kyant.backdrop.drawBackdrop
import me.spica27.spicamusic.addons.liquidglass.utils.rememberGlassLook
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import me.spica27.spicamusic.addons.navbar.StableNavigationBars
import androidx.compose.material3.*
import me.spica27.spicamusic.addons.icons.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import me.spica27.spicamusic.ui.widget.AudioCover
import org.koin.compose.koinInject
import kotlin.math.*

private enum class MiniOpt(
    id: String,
    @StringRes val label: Int,
    val min: Float,
    val max: Float,
    val default: Float,
    val unit: String = "",
) {
    Height("height", R.string.mini_height, 52f, 88f, 60f, "dp"),
    Side("side", R.string.mini_side, 0f, 32f, 16f, "dp"),
    Bottom("bottom", R.string.mini_bottom, 0f, 80f, 20f, "dp"),
    Radius("radius", R.string.mini_radius, 0f, 100f, 30f, "dp"),
    Squircle("squircle", R.string.mini_squircle, 0f, 100f, 60f, "%"),
    Padding("padding", R.string.mini_padding, 6f, 24f, 16f, "dp"),
    Art("art", R.string.mini_art, 32f, 64f, 42f, "dp"),
    ArtRadius("art_radius", R.string.mini_art_radius, 0f, 32f, 10f, "dp"),
    ArtSquircle("art_squircle", R.string.mini_art_squircle, 0f, 100f, 60f, "%"),
    Title("title", R.string.mini_title, 13f, 22f, 16f, "sp"),
    Icon("icon", R.string.mini_icon, 18f, 34f, 24f, "dp"),
    NextSize("next_size", R.string.mini_next_size, 50f, 150f, 100f, "%"),
    Outline("outline", R.string.mini_outline, 0f, 6f, 1f, "dp"),
    OutlineAlpha("outline_alpha", R.string.mini_outline_alpha, 0f, 100f, 25f, "%"),
    Show("show", R.string.mini_show, 0f, 1f, 1f),
    Artist("artist", R.string.mini_artist, 0f, 1f, 1f),
    Next("next", R.string.mini_next, 0f, 1f, 1f),
    ;

    val key = stringPreferencesKey("mini_player_$id")
}

@Composable
private fun miniValues(): Map<MiniOpt, Float> {
    val prefs = koinInject<PreferencesManager>()
    return MiniOpt.entries.associateWith { opt ->
        val flow = remember(opt) { prefs.getFloat(opt.key, opt.default) }
        flow.collectWarm(opt.key.name, opt.default).value
    }
}

/** Rounded rectangle with superellipse corners. smooth = 0 gives normal round corners. */
internal data class SquircleShape(val radius: Dp, val smooth: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val r = with(density) { radius.toPx() }
        val ry = minOf(r * (1f + 0.6f * smooth), w / 2f, h / 2f)
        // Past half the height, the ends stretch sideways.
        val rx = minOf(w / 2f, ry + maxOf(0f, r - h / 2f))
        val e = 2f / (2f + 2f * smooth)
        val path = Path()
        for (corner in 0..3) {
            for (i in 0..24) {
                val t = i * (PI.toFloat() / 48f)
                val c = cos(t).coerceAtLeast(0f).pow(e)
                val s = sin(t).coerceAtLeast(0f).pow(e)
                val x = when (corner) {
                    0 -> w - rx + rx * s
                    1 -> w - rx + rx * c
                    2 -> rx - rx * s
                    else -> rx - rx * c
                }
                val y = when (corner) {
                    0 -> ry - ry * c
                    1 -> h - ry + ry * s
                    2 -> h - ry + ry * c
                    else -> ry - ry * s
                }
                if (corner == 0 && i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
        }
        path.close()
        return Outline.Generic(path)
    }
}

/** Tap or pull up opens the Mochy style player, a sideways swipe skips. */
@Composable
internal fun AddonMiniPlayer(modifier: Modifier = Modifier) {
    val v = miniValues()
    fun on(o: MiniOpt) = v.getValue(o) > 0.5f
    fun dp(o: MiniOpt) = v.getValue(o).dp
    if (!on(MiniOpt.Show)) return

    val player = LocalPlayerViewModel.current
    val item by player.currentMediaItem.collectAsStateWithLifecycle()
    val playing by player.isPlaying.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val cornerStyle = rememberCornerStyle()
    val outline = dp(MiniOpt.Outline)
    val title = v.getValue(MiniOpt.Title)
    val icon = dp(MiniOpt.Icon)

    // "Enable liquid glass v2" turns the pill into glass. It needs the picture behind the pill.
    val glassBackdrop = LocalGlassBackdrop.current
    val lgOn = rememberGlassValues(listOf(GlassOpt.Enabled)).getValue(GlassOpt.Enabled) > 0.5f
    val glass = lgOn && glassBackdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val look = if (glass) rememberGlassLook() else null
    val shape = if (glass) {
        glassSafeShape(cornerStyle, dp(MiniOpt.Radius), v.getValue(MiniOpt.Squircle) / 100f)
    } else {
        cornerShape(cornerStyle, dp(MiniOpt.Radius), v.getValue(MiniOpt.Squircle) / 100f)
    }

    // The full player grows out of these parts.
    val mochy = LocalMochyPlayer.current
    val density = LocalDensity.current
    SideEffect {
        mochy?.apply {
            pillRadius = with(density) { dp(MiniOpt.Radius).toPx() }
            artRadius = with(density) { dp(MiniOpt.ArtRadius).toPx() }
            titleSize = v.getValue(MiniOpt.Title)
            this.icon = v.getValue(MiniOpt.Icon)
            nextScale = v.getValue(MiniOpt.NextSize) / 100f
            if (!on(MiniOpt.Next)) next = Rect.Zero
            if (!on(MiniOpt.Artist)) artist = Rect.Zero
        }
    }

    Row(
        modifier
            .windowInsetsPadding(StableNavigationBars)
            .padding(start = dp(MiniOpt.Side), end = dp(MiniOpt.Side), bottom = dp(MiniOpt.Bottom))
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .height(maxOf(dp(MiniOpt.Height), dp(MiniOpt.Art) + 8.dp))
            .mochyMiniGestures(
                state = mochy,
                enabled = item != null,
                onNext = { player.skipToNext() },
                onPrevious = { player.skipToPrevious() },
            )
            .then(
                if (glassBackdrop != null && look != null) {
                    Modifier.drawBackdrop(
                        backdrop = glassBackdrop,
                        shape = { shape },
                        effects = { look.applyEffects(this) },
                        highlight = { look.highlight() },
                        shadow = { look.shadow() },
                        innerShadow = { look.innerShadow() },
                        onDrawSurface = {
                            if (look.surfaceAlpha > 0f) drawRect(colors.surface.copy(alpha = colors.surface.alpha * look.surfaceAlpha))
                        },
                    )
                } else {
                    Modifier.clip(shape).background(colors.surfaceContainerHigh)
                },
            ).then(
                // 0.dp would still draw a hairline, so skip the border completely. With liquid glass v2
                // on, the glass draws its own edge highlight, so the plain border would double it.
                if (outline > 0.dp && !glass) {
                    Modifier.border(outline, colors.onSurface.copy(alpha = v.getValue(MiniOpt.OutlineAlpha) / 100f), shape)
                } else {
                    Modifier
                },
            ).padding(start = dp(MiniOpt.Padding), end = maxOf(4.dp, dp(MiniOpt.Padding) - 8.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AudioCover(
            artwork = item?.mediaMetadata?.artwork(),
            modifier =
                Modifier
                    .size(dp(MiniOpt.Art))
                    .reportBounds { mochy?.art = it }
                    .clip(SquircleShape(dp(MiniOpt.ArtRadius), v.getValue(MiniOpt.ArtSquircle) / 100f)),
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = item?.mediaMetadata?.title?.toString() ?: stringResource(R.string.mini_empty),
                color = colors.onSurface,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = title.sp, lineHeight = (title * 1.3f).sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().reportBounds { mochy?.title = it },
            )
            val artist = item?.mediaMetadata?.artist?.toString()
            if (on(MiniOpt.Artist) && artist != null) {
                Text(
                    text = artist,
                    color = colors.onSurfaceVariant,
                    style =
                        MaterialTheme.typography.bodyMedium.copy(
                            fontSize = (title - 2f).sp,
                            lineHeight = ((title - 2f) * 1.3f).sp,
                        ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().reportBounds { mochy?.artist = it },
                )
            }
        }
        // Mochy's transport glyphs and animations.
        val iconPx = with(density) { icon.toPx() }
        MochyPlayButton(
            playing = playing,
            color = colors.onSurface,
            description = stringResource(R.string.mini_play),
            onClick = { player.togglePlayPause() },
            modifier = Modifier.size(maxOf(44.dp, icon * 1.3f)).reportBounds { mochy?.play = it },
            unit = { iconPx * 0.9f / 131.26f },
        )
        if (on(MiniOpt.Next)) {
            // Own size slider for the next button (100% = the old size).
            val nextScale = v.getValue(MiniOpt.NextSize) / 100f
            MochySkipButton(
                backwards = false,
                color = colors.onSurface,
                description = stringResource(R.string.mini_skip),
                onClick = { player.skipToNext() },
                modifier = Modifier.size(maxOf(44.dp, icon * 1.5f * nextScale)).reportBounds { mochy?.next = it },
                unit = { iconPx * 1.5f * nextScale / 157.32f },
            )
        }
    }
}

@Composable
internal fun MiniPlayerSettingsCard() {
    val prefs = koinInject<PreferencesManager>()
    val scope = rememberCoroutineScope()
    val v = miniValues()

    AboutSectionCard(title = stringResource(R.string.mini_group)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            // Switches first, then sliders.
            MiniOpt.entries.sortedBy { it.max > 1f }.forEach { opt ->
                key(opt) {
                    val saved = v.getValue(opt)
                    if (opt.max == 1f) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(opt.label), Modifier.weight(1f))
                            Switch(
                                checked = saved > 0.5f,
                                onCheckedChange = { scope.launch { prefs.setFloat(opt.key, if (it) 1f else 0f) } },
                            )
                        }
                    } else {
                        var drag by remember { mutableStateOf<Float?>(null) }
                        val value = drag ?: saved
                        // Outline weight moves in half steps, everything else in whole numbers.
                        val step = if (opt == MiniOpt.Outline) 2f else 1f
                        val shown = if (step == 2f) value.toString() else value.roundToInt().toString()
                        Text("${stringResource(opt.label)}: $shown ${opt.unit}")
                        Slider(
                            value = value,
                            onValueChange = { drag = (it * step).roundToInt() / step },
                            valueRange = opt.min..opt.max,
                            onValueChangeFinished = {
                                val end = drag
                                if (end != null) {
                                    scope.launch {
                                        prefs.setFloat(opt.key, end)
                                        drag = null
                                    }
                                }
                            },
                        )
                    }
                }
            }
            TextButton(onClick = { scope.launch { MiniOpt.entries.forEach { prefs.setFloat(it.key, it.default) } } }) {
                Text(stringResource(R.string.mini_reset))
            }
        }
    }
}
