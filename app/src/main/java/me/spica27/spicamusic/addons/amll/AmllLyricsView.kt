// SPDX-License-Identifier: AGPL-3.0-only
// Ported to Kotlin from applemusic-like-lyrics (AMLL), https://github.com/amll-dev/applemusic-like-lyrics
// Modified in 2026. License text: third_party/amll/LICENSE

package me.spica27.spicamusic.addons.amll

import android.os.SystemClock
import kotlin.math.roundToInt
import me.spica27.spicamusic.addons.fonts.RoleStyle
import me.spica27.spicamusic.addons.fonts.LocalFontRoles
import me.spica27.spicamusic.addons.fonts.FontRole
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import me.spica27.spicamusic.R
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Canvas
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import me.spica27.spicamusic.addons.player.LocalEmbeddedLyrics
import me.spica27.spicamusic.addons.player.stemfyEdgeFade
import me.spica27.spicamusic.common.entity.LyricItem
import me.spica27.spicamusic.ui.widget.LyricsDisplayMode
import me.spica27.spicamusic.ui.widget.LyricsDisplayOptions

/** The time a line's words are drawn at, and how long ago the line ended. */
private data class AmllWords(
    val time: Long,
    val sinceEndMs: Float,
)

/** Song writers named in the lyric file, set by the lyrics panel. */
internal val LocalAmllSongwriters = compositionLocalOf<List<String>> { emptyList() }

/** Set by the STEMFY player, whose lyric area grows when its controls hide. */
internal val LocalAmllRest = compositionLocalOf<(() -> AmllRest)?> { null }

/** AMLL's scroll motion. Word effects and the depth look come in later patches. */
@Composable
internal fun AmllLyricsView(
    modifier: Modifier,
    lyric: List<LyricItem>,
    currentTimeProvider: () -> Long,
    displayMode: LyricsDisplayMode,
    options: LyricsDisplayOptions,
    onSeekToTime: (Long) -> Unit,
    showTranslation: Boolean = true,
    showRomanization: Boolean = true,
) {
    val settings = rememberAmllSettings()
    val singerNumber = stringResource(R.string.amll_singer_number)
    val singerGroup = stringResource(R.string.amll_singer_group)
    val all =
        remember(
            lyric,
            options,
            settings.timing,
            settings.maskMode,
            settings.maskChar,
            settings.songPartLabel,
            settings.singerLabel,
        ) { optimizeAmll(toAmllGroups(lyric, options, settings, singerNumber, singerGroup), settings.timing) }
    val groups =
        remember(all, showTranslation, showRomanization) {
            if (showTranslation && showRomanization) all else all.map { it.showing(showTranslation, showRomanization) }
        }
    val time by rememberUpdatedState(currentTimeProvider)
    val liveGroups by rememberUpdatedState(groups)
    // The same lines at the same times: switching translation or romanization must not rebuild the list.
    val song = remember(groups) { groups.map { Triple(it.key, it.main.start, it.main.end) } }
    val rest by rememberUpdatedState(LocalAmllRest.current)
    val liveSettings by rememberUpdatedState(settings)
    val density = LocalDensity.current.density
    // New lyrics fly in from two screen heights below.
    val startY = LocalConfiguration.current.screenHeightDp * density * 2f
    val scroller = remember(song) { AmllScroller(groups.size, startY) }
    val timeline = remember(song, settings.interludeGap) { AmllTimeline(groups, (settings.interludeGap * 1000).toLong()) }
    val dots = remember(song) { AmllDots() }
    val writers = LocalAmllSongwriters.current
    val depth = remember(song) { AmllDepth(groups.size, groups.any { it.main.words.size > 1 }) }

    val background = remember(song) { AmllBackground(groups.size) }
    // The line the dots lead to; kept while they fade out.
    val dotsAt = remember(song) { mutableFloatStateOf(0f) }
    // Read only while drawing lit lines, so a new time redraws just those.
    val clock = remember(song) { mutableLongStateOf(0L) }
    LaunchedEffect(scroller, timeline) {
        var last = 0L
        var heard = Long.MIN_VALUE
        var still = 0f
        while (true) {
            // All work happens inside the frame callback, so each movement is drawn in that same frame.
            withFrameNanos { now ->
                val seconds = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.1f)
                last = now
                val position = time()
                clock.longValue = position
                // A clock that has stood still for a quarter of a second means paused.
                still = if (position == heard) still + seconds else 0f
                heard = position
                val frame = timeline.update(position)
                val playing = still < 0.25f
                scroller.frame(frame, seconds, rest?.invoke(), liveSettings, SystemClock.elapsedRealtime(), playing)
                depth.frame(
                    frame,
                    seconds,
                    liveSettings,
                    playing,
                    scroller.dragging,
                    scroller::delay,
                    position,
                ) { index ->
                    // As long as the slowest word needs to come back down.
                    val words = liveGroups[index].main.words + liveGroups[index].bg?.words.orEmpty()
                    // Held letters take up to 1.7 times their word's length.
                    val held = if (liveSettings.emphasis) 1.7f else 1f
                    words.maxOfOrNull { maxOf(liveSettings.floatMs, maxOf(1000L, it.end - it.start) * held) } ?: 0f
                }
                frame.interludeNext?.let { dotsAt.floatValue = it.toFloat() }
                dots.frame(frame, position, seconds)
                background.frame(
                    frame,
                    seconds,
                    liveSettings,
                    playing,
                    scroller.springParams,
                    above = { liveGroups[it].bgFirst && !liveSettings.bgAlwaysBelow },
                    delay = scroller::delay,
                )
            }
        }
    }

    val scrollState = rememberScrollableState { delta -> scroller.drag(delta) }
    LaunchedEffect(scrollState, scroller) {
        snapshotFlow { scrollState.isScrollInProgress }.collect { scroller.dragging = it }
    }
    val fling = remember(density, settings.friction) { AmllFling(density, settings.friction) }
    // AMLL counts a touch as a scroll only after 10 dp; anything shorter stays a tap.
    val platform = LocalViewConfiguration.current
    val touch =
        remember(platform, density) {
            object : ViewConfiguration by platform {
                override val touchSlop: Float = 10f * density
            }
        }

    val fullscreen = displayMode == LyricsDisplayMode.Fullscreen
    val embedded = LocalEmbeddedLyrics.current
    // Blending is made for light text: dark text (light theme) would fade into the background.
    val blend = if (LocalAmllBlendedOutside.current || (!embedded && amllInk().luminance() < 0.5f)) 0 else settings.blend.toInt()
    CompositionLocalProvider(LocalViewConfiguration provides touch) {
        Layout(
            modifier =
                modifier
                    .fillMaxSize()
                    .amllBlend(blend)
                    .clipToBounds()
                    .then(if (embedded) Modifier.stemfyEdgeFade() else Modifier)
                    .scrollable(scrollState, Orientation.Vertical, flingBehavior = fling),
            content = {
                // In a duet each side leaves a gap on the other singer's edge.
                val duet = groups.any { it.alignEnd }
                // Background vocals come first, so they are drawn behind the main lines.
                val singers = groups.filter { it.bg != null }
                (singers.map { it to true } + groups.map { it to false }).forEach { (group, isBg) ->
                    key(group.key, isBg) {
                        val position = remember(groups) { groups.indexOf(group) }
                        AmllRow(
                            label = group.label.takeUnless { isBg },
                            // Read without observing: this is asked during measuring, and scrolling must
                            // not cause the text to be measured again.
                            visible = {
                                Snapshot.withoutReadObservation {
                                    val y = scroller.y(position)
                                    y + scroller.height(position) > 0f && y < scroller.viewportHeight
                                }
                            },
                            morphing = { scroller.morphing += it },
                            line = if (isBg) group.bg!! else group.main,
                            alignEnd = group.alignEnd,
                            fullscreen = fullscreen,
                            background = isBg,
                            settings = settings,
                            sweep = { depth.sweep(position) },
                            state = {
                                when {
                                    depth.isLive(position) -> AmllWords(clock.longValue, 0f)
                                    else -> depth.endedAt(position)?.let { AmllWords(it, depth.sinceEnd(position)) }
                                }
                            },
                            clock = { clock.longValue },
                            duetGap = if (duet) settings.duetGap / 100f else 0f,
                            onClick = {
                                scroller.follow()
                                onSeekToTime(group.main.start)
                            },
                        )
                    }
                }
                // After the lines: the interlude dots and the song writers.
                AmllDotRow(dots, settings)
                AmllCredits(if (settings.credits) writers else emptyList(), settings)
            },
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val dotRow = measurables[measurables.size - 2].measure(Constraints())
            val credits = measurables.last().measure(Constraints(minWidth = width, maxWidth = width))
            val placeables =
                measurables.dropLast(2).map { it.measure(Constraints(minWidth = width, maxWidth = width)) }
            val singers = groups.indices.filter { groups[it].bg != null }
            val backgrounds = placeables.take(singers.size)
            val mains = placeables.drop(singers.size)
            val bgHeights = IntArray(mains.size)
            singers.forEachIndexed { slot, index -> bgHeights[index] = backgrounds[slot].height }
            val bgAbove = BooleanArray(mains.size) { groups[it].bgFirst && !settings.bgAlwaysBelow }
            scroller.setSizes(
                IntArray(mains.size) { mains[it].height },
                bgHeights,
                bgAbove,
                settings.lineGap.dp.roundToPx(),
                height,
                dots = dotRow.height,
                bottom = if (settings.credits && writers.isNotEmpty()) credits.height else 0,
            )
            layout(width, height) {
                val extra = settings.overscan * density
                backgrounds.forEachIndexed { slot, placeable ->
                    val index = singers[slot]
                    placeable.placeWithLayer(0, 0) {
                        // Above: rides on top of the pushed main line. Below: rests under it.
                        val rest =
                            if (bgAbove[index]) scroller.push(index) - placeable.height else mains[index].height.toFloat()
                        val y = scroller.y(index) + rest + background.slide(index) * placeable.height
                        translationY = y
                        val size = background.scale(index)
                        scaleX = size
                        scaleY = size
                        // Grow from the text's own edge, not the screen's, so it never slides sideways.
                        val edge = settings.sidePadding.dp.toPx() / placeable.width
                        val right = groups[index].alignEnd
                        transformOrigin = TransformOrigin(if (right) 1f - edge else edge, 0.5f)
                        val outside = y > height + extra || y + placeable.height < -extra
                        alpha = if (outside) 0f else depth.alpha(index) * background.alpha(index)
                        renderEffect = if (outside || alpha == 0f) null else depth.blurEffect(index, density)
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
                }
                dotRow.placeWithLayer(0, 0) {
                    // On the side of the singer who comes next.
                    val next = (dotsAt.floatValue).toInt()
                    val side = settings.sidePadding.dp.toPx()
                    translationX =
                        if (groups.getOrNull(next)?.alignEnd == true) width - side - dotRow.width else side
                    translationY = scroller.dotsY()
                    scaleX = dots.scale
                    scaleY = dots.scale
                    alpha = if (settings.dots) dots.alpha else 0f
                }
                credits.placeWithLayer(0, 0) {
                    translationY = scroller.bottomY()
                    alpha = 0.2f
                }
                mains.forEachIndexed { index, placeable ->
                    placeable.placeWithLayer(0, 0) {
                        val y = scroller.y(index) + scroller.push(index)
                        translationY = y
                        val size = depth.scale(index)
                        scaleX = size
                        scaleY = size
                        // Grow from the text's own edge, not the screen's, so it never slides sideways.
                        val edge = settings.sidePadding.dp.toPx() / placeable.width
                        val right = groups[index].alignEnd
                        transformOrigin = TransformOrigin(if (right) 1f - edge else edge, 0.5f)
                        val outside = y > height + extra || y + placeable.height < -extra
                        alpha = if (outside) 0f else depth.alpha(index)
                        renderEffect = if (outside) null else depth.blurEffect(index, density)
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
                }
            }
        }
    }
}

@Composable
private fun AmllRow(
    label: String?,
    visible: () -> Boolean,
    morphing: (Int) -> Unit,
    line: AmllLine,
    alignEnd: Boolean,
    fullscreen: Boolean,
    background: Boolean,
    settings: AmllSettings,
    duetGap: Float,
    sweep: () -> Float,
    state: () -> AmllWords?,
    clock: () -> Long,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = settings.sidePadding.dp, vertical = if (background) 2.dp else 4.dp)
                .duetPadding(alignEnd, duetGap),
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
    ) {
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = amllInk().copy(alpha = 0.72f),
                textAlign = if (alignEnd) TextAlign.Right else TextAlign.Left,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        AmllLineText(
            line,
            if (alignEnd) TextAlign.Right else TextAlign.Left,
            fullscreen,
            background,
            settings,
            sweep,
            state,
            clock,
            visible,
            morphing,
        )
    }
}

@Composable
private fun AmllLineText(
    line: AmllLine,
    align: TextAlign,
    fullscreen: Boolean,
    background: Boolean,
    settings: AmllSettings,
    sweep: () -> Float,
    state: () -> AmllWords?,
    clock: () -> Long,
    visible: () -> Boolean,
    morphing: (Int) -> Unit,
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val picture = remember { AmllPicture() }
    val morph = remember { AmllMorph() }
    LaunchedEffect(morph.change) {
        if (morph.change == 0) return@LaunchedEffect
        morphing(1)
        val mine = morph.change
        try {
            // accompanist's reveal spring: no bounce, stiffness 180.
            animate(0f, 1f, animationSpec = spring(1f, 180f, 0.001f)) { value, _ -> morph.progress = value }
        } finally {
            // A newer change has its own animation running.
            if (morph.change == mine) morph.progress = 1f
            morphing(-1)
        }
    }
    val typography = MaterialTheme.typography
    val color = amllInk()
    // The Fonts add-on's "AMLL lyrics" choice covers every text of the line.
    val font = LocalFontRoles.current?.get(FontRole.Lyrics)
    val themed = if (fullscreen) typography.headlineMedium else typography.titleLarge
    val base = (if (font == null) themed else themed.withFace(font)).copy(fontWeight = font?.weight ?: FontWeight.ExtraBold)
    val scale = settings.textScale * if (background) settings.bgTextScale else 1f
    val mainStyle = base.resized(scale)
    val extraBase = if (font == null) typography.bodyMedium else typography.bodyMedium.withFace(font)
    val extraStyle = extraBase.resized(scale)
    // Word romanizations: more height under the text, and more room for short words.
    val under = if (settings.wordRoman && line.hasWordRoman()) romanStyle(mainStyle, settings.romanScale) else null
    val over = if (settings.ruby && line.hasRuby()) romanStyle(mainStyle, settings.rubyScale) else null
    val romanRoom = under?.lineHeight?.value ?: 0f
    // Balanced wrapping; for Korean the phrase rule also keeps words whole (Android 13 and newer).
    val wrapping =
        if (!settings.balance) {
            mainStyle
        } else {
            mainStyle.copy(
                lineBreak = LineBreak.Heading,
                localeList = if (line.text.any { it.code in 0xAC00..0xD7A3 }) LocaleList("ko-KR") else mainStyle.localeList,
            )
        }
    val textStyle =
        // Arabic and Hebrew read right to left, but stay on their singer's side (TextAlign.Left or Right).
        wrapping.copy(textDirection = TextDirection.Content).withRoom(
            above = (over?.lineHeight?.value ?: 0f) + if (settings.romanTop) romanRoom else 0f,
            below = if (settings.romanTop) 0f else romanRoom,
        )
    // Fade the line in again when word romanizations appear or disappear, but not when it is first shown.
    val fade = remember { Animatable(1f) }
    var showedRoman by remember { mutableStateOf(under != null) }
    LaunchedEffect(under != null) {
        if (showedRoman != (under != null)) {
            showedRoman = under != null
            fade.snapTo(0f)
            fade.animateTo(1f, tween(CHANGE_MS))
        }
    }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val content =
        remember(line, mainStyle, under, over, density, font?.family) {
            if (under == null && over == null) {
                AnnotatedString(line.text)
            } else {
                romanSpacedText(line, mainStyle, under, over, measurer, density)
            }
        }
    val highlight =
        remember(layout, line, settings.emphasisMs, settings.emphasisLetters, settings.heldFit, under, over, settings.romanTop, settings.romanAlign) {
            layout?.takeIf { line.timed }?.let {
                val finishBy = line.end.takeIf { settings.heldFit }
                AmllSweep.of(
                    it,
                    line.words,
                    settings.emphasisMs,
                    settings.emphasisLetters.toInt(),
                    finishBy,
                    under,
                    settings.romanTop,
                    settings.romanAlign,
                    over,
                )
            }
        }
    Text(
        text = content,
        // Animated text motion lets letters move between pixels instead of snapping to them.
        style = textStyle.copy(textMotion = TextMotion.Animated),
        color = color,
        textAlign = align,
        onTextLayout = {
            morph.onLayout(it, line, measurer, visible())
            layout = it
        },
        modifier =
            Modifier
                .fillMaxWidth()
                // While the words slide, the height moves from the old layout's to the new one's.
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val height =
                        if (morph.running) {
                            (morph.fromHeight + (placeable.height - morph.fromHeight) * morph.progress).roundToInt()
                        } else {
                            placeable.height
                        }
                    this.layout(placeable.width, height) { placeable.place(0, 0) }
                }
                // Extra room around the text in that buffer, so growing letters are not cut.
                .bleed(BLEED)
                // The mask needs its own buffer, but only while the highlight shows.
                .graphicsLayer {
                    alpha = fade.value
                    compositingStrategy =
                        if (highlight != null && sweep() > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                }.drawWithContent {
                    if (morph.running) {
                        inset(BLEED.roundToPx().toFloat()) { with(morph) { draw(color) } }
                        return@drawWithContent
                    }
                    if (highlight == null) {
                        drawContent()
                        return@drawWithContent
                    }
                    val words = state()
                    var motion: AmllMotion? = null
                    var em = 0f
                    if (words != null && (settings.wordFloat || settings.emphasis)) {
                        em = if (mainStyle.fontSize.isSpecified) mainStyle.fontSize.toPx() else 24.sp.toPx()
                        motion = highlight.motion(words.time, words.sinceEndMs, em, background, settings)
                    }
                    val moving = motion
                    val pad = BLEED.roundToPx().toFloat()
                    if (moving == null) {
                        picture.clear()
                        drawContent()
                        inset(pad) { with(highlight) { restingExtras(color) } }
                    } else {
                        val glow = if (settings.glow && !settings.appGlow) settings.glowStrength else 0f
                        inset(pad) {
                            with(highlight) { floating(moving, em, picture, settings.smoothFloat, color, glow, settings.glowSize) }
                        }
                    }
                    val strength = sweep()
                    if (strength > 0f) {
                        // Unsung words go straight from the dim level to their own, while the whole line brightens
                        // around them. Mixing the two any other way makes them flash.
                        val dim = settings.dimLevel
                        val line = dim + (1f - dim) * strength
                        val unsung = ((dim + (settings.unsungLevel - dim) * strength) / line).coerceIn(0f, 1f)
                        // An ended line keeps its highlight where it stopped while it fades.
                        val time = words?.time ?: clock()
                        inset(pad) { with(highlight) { mask(time, unsung, settings.edgeWidth, moving?.lifts) } }
                    }
                    // The app style glow goes on top of the highlight.
                    if (settings.glow && settings.appGlow && moving != null && words != null) {
                        inset(pad) {
                            with(highlight) {
                                appGlow(
                                    moving,
                                    words.time,
                                    words.sinceEndMs,
                                    em,
                                    color,
                                    settings.glowStrength,
                                    settings.glowSize,
                                )
                            }
                        }
                    }
                }.padding(BLEED),
    )
    // The line under each word replaces the first romanization line.
    val extras = line.translations + line.romanizations.drop(if (under == null) 0 else 1)
    AnimatedContent(
        targetState = extras,
        transitionSpec = {
            fadeIn(tween(CHANGE_MS, delayMillis = CHANGE_MS / 3)) togetherWith fadeOut(tween(CHANGE_MS / 2)) using
                SizeTransform(clip = false) { _, _ -> tween(CHANGE_MS) }
        },
        modifier = Modifier.fillMaxWidth(),
        label = "amllExtras",
    ) { shown ->
        Column(Modifier.fillMaxWidth()) {
            shown.forEach { extra ->
                Text(
                    text = extra,
                    style = extraStyle.copy(textMotion = TextMotion.Animated),
                    color = color.copy(alpha = color.alpha * settings.subOpacity),
                    textAlign = align,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Some fonts leave these unset, and unset sizes can't be multiplied. */
private fun TextStyle.resized(scale: Float): TextStyle =
    copy(
        fontSize = if (fontSize.isSpecified) fontSize * scale else fontSize,
        lineHeight = if (lineHeight.isSpecified) lineHeight * scale else lineHeight,
    )

/** AMLL's duet gap: a share of the row's width on the edge opposite the singer's side. */
private fun Modifier.duetPadding(
    alignEnd: Boolean,
    share: Float,
): Modifier =
    layout { measurable, constraints ->
        val side = (constraints.maxWidth * share).toInt()
        val narrow = constraints.maxWidth - side
        val placeable = measurable.measure(constraints.copy(minWidth = narrow, maxWidth = narrow))
        layout(constraints.maxWidth, placeable.height) { placeable.place(if (alignEnd) side else 0, 0) }
    }

private val BLEED = 16.dp

/** How long a switched translation or romanization takes to change. */
private const val CHANGE_MS = 300

/** Makes the layers below larger on every side without moving or resizing anything around them. */
private fun Modifier.bleed(extra: Dp): Modifier =
    layout { measurable, constraints ->
        val side = extra.roundToPx()
        val placeable = measurable.measure(constraints.offset(side * 2, side * 2))
        layout(placeable.width - side * 2, placeable.height - side * 2) { placeable.place(-side, -side) }
    }

/** Three dots, 0.6 of a dot apart, in a box as tall as the room they need. */
@Composable
private fun AmllDotRow(
    dots: AmllDots,
    settings: AmllSettings,
) {
    val ink = amllInk()
    val letter = MaterialTheme.typography.headlineMedium.fontSize
    val density = LocalDensity.current
    val em = with(density) { if (letter.isSpecified) letter.toPx() else 28.sp.toPx() }
    val dot = em * settings.textScale * 0.3f * settings.dotSize
    Canvas(Modifier.size(with(density) { (dot * 4.2f).toDp() }, with(density) { (dot * 4f).toDp() })) {
        for (i in 0 until 3) {
            drawCircle(
                color = ink,
                radius = dot / 2f,
                center = Offset(dot / 2f + i * dot * 1.6f, size.height / 2f),
                alpha = dots.light(i),
            )
        }
    }
}

@Composable
private fun AmllCredits(
    writers: List<String>,
    settings: AmllSettings,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = settings.sidePadding.dp, vertical = 12.dp)) {
        if (writers.isNotEmpty()) {
            Text(
                text = stringResource(R.string.amll_written_by, writers.joinToString(", ")),
                style = MaterialTheme.typography.bodyMedium,
                color = amllInk(),
            )
        }
    }
}

/** The player's own text colour. STEMFY sets pure white, which its theme's onSurface is not. */
@Composable
private fun amllInk(): Color =
    if (LocalEmbeddedLyrics.current) LocalContentColor.current else MaterialTheme.colorScheme.onSurface

/** The picked family at the picked weight; the size stays the lyrics' own. */
private fun TextStyle.withFace(font: RoleStyle): TextStyle =
    copy(
        fontFamily = font.family,
        fontWeight = font.weight,
        fontSynthesis = font.synthesis,
        // A joined script must not be spaced out.
        letterSpacing = if (font.script) 0.sp else letterSpacing,
    )

/** The same group without the texts that are switched off. */
private fun AmllGroup.showing(
    translation: Boolean,
    romanization: Boolean,
): AmllGroup {
    fun AmllLine.filtered() =
        copy(
            translations = if (translation) translations else emptyList(),
            romanizations = if (romanization) romanizations else emptyList(),
            words = if (romanization) words else words.map { it.copy(roman = null) },
        )
    return copy(main = main.filtered(), bg = bg?.filtered())
}
