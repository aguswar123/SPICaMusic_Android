package me.spica27.spicamusic.addons.mainscreen

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.drawBackdrop
import kotlin.math.*
import kotlinx.coroutines.launch
import me.spica27.spicamusic.R
import me.spica27.spicamusic.addons.core.collectWarm
import me.spica27.spicamusic.addons.fonts.FontRole
import me.spica27.spicamusic.addons.icons.Icon
import me.spica27.spicamusic.addons.liquidglass.utils.rememberGlassLook
import me.spica27.spicamusic.addons.navbar.StableNavigationBars
import me.spica27.spicamusic.addons.player.LocalMochyPlayer
import me.spica27.spicamusic.addons.player.MochyPlayButton
import me.spica27.spicamusic.addons.player.MochySkipButton
import me.spica27.spicamusic.addons.player.StemfyMiniCover
import me.spica27.spicamusic.addons.player.miniCapture
import me.spica27.spicamusic.addons.player.mochyMiniGestures
import me.spica27.spicamusic.addons.player.reportBounds
import me.spica27.spicamusic.addons.player.withRowFont
import me.spica27.spicamusic.artwork.artwork
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.about.AboutSectionCard
import me.spica27.spicamusic.ui.player.LocalPlayerViewModel
import org.koin.compose.koinInject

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
    Padding("padding", R.string.mini_padding, 6f, 24f, 16f, "dp"),
    Art("art", R.string.mini_art, 32f, 64f, 42f, "dp"),
    ArtRadius("art_radius", R.string.mini_art_radius, 0f, 32f, 10f, "dp"),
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
    val shape = continuousShape(dp(MiniOpt.Radius))
    val outline = dp(MiniOpt.Outline)
    val title = v.getValue(MiniOpt.Title)
    val icon = dp(MiniOpt.Icon)

    // "Enable liquid glass v2" turns the pill into glass. It needs the picture behind the pill.
    val glassBackdrop = LocalGlassBackdrop.current
    val lgOn = rememberGlassValues(listOf(GlassOpt.Enabled)).getValue(GlassOpt.Enabled) > 0.5f
    val glass = lgOn && glassBackdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val look = if (glass) rememberGlassLook() else null

    // The full player grows out of these parts.
    val mochy = LocalMochyPlayer.current
    val density = LocalDensity.current
    val titlePicture = rememberGraphicsLayer()
    val playPicture = rememberGraphicsLayer()
    val nextPicture = rememberGraphicsLayer()
    SideEffect {
        mochy?.apply {
            pillRadius = with(density) { dp(MiniOpt.Radius).toPx() }
            artRadius = with(density) { dp(MiniOpt.ArtRadius).toPx() }
            titleSize = v.getValue(MiniOpt.Title)
            this.icon = v.getValue(MiniOpt.Icon)
            nextScale = v.getValue(MiniOpt.NextSize) / 100f
            this.outline = v.getValue(MiniOpt.Outline)
            outlineAlpha = v.getValue(MiniOpt.OutlineAlpha) / 100f
            this.titlePicture = titlePicture
            this.playPicture = playPicture
            this.nextPicture = nextPicture.takeIf { on(MiniOpt.Next) }
            barColor = colors.surfaceContainerHigh
            barTint = colors.surface
            barContent = colors.onSurface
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
        StemfyMiniCover(
            item = item, // add-on hook: keeps the cover video's last frame
            modifier =
                Modifier
                    .size(dp(MiniOpt.Art))
                    .reportBounds { mochy?.art = it }
                    // Set against the bar, which is itself a little low while landing.
                    .graphicsLayer { translationY = mochy?.run { coverSettle() - barSettle() } ?: 0f }
                    .clip(continuousShape(dp(MiniOpt.ArtRadius))),
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp).miniCapture(titlePicture)) {
            Text(
                text = item?.mediaMetadata?.title?.toString() ?: stringResource(R.string.mini_empty),
                color = colors.onSurface,
                style =
                    MaterialTheme.typography.titleMedium
                        .copy(fontSize = title.sp, lineHeight = (title * 1.3f).sp)
                        .withRowFont(FontRole.SongTitle),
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
                        MaterialTheme.typography.bodyMedium
                            .copy(
                                fontSize = (title - 2f).sp,
                                lineHeight = ((title - 2f) * 1.3f).sp,
                            ).withRowFont(FontRole.SongArtist),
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
            modifier = Modifier.size(maxOf(44.dp, icon * 1.3f)).reportBounds { mochy?.play = it }.miniCapture(playPicture),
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
                modifier = Modifier.size(maxOf(44.dp, icon * 1.5f * nextScale)).reportBounds { mochy?.next = it }.miniCapture(nextPicture),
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
