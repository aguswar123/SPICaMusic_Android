package me.spica27.spicamusic.addons.colorfulx

import kotlin.math.roundToInt
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.Switch
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.spica27.spicamusic.R
import me.spica27.spicamusic.core.preferences.PreferencesManager
import me.spica27.spicamusic.ui.navigation.LocalBackStack
import org.koin.compose.koinInject

private fun ColorfulXColor.toComposeColor() = Color(r, g, b, a)

/** The same page as the Artwork background demo: a cover that fades into the live gradient. */
@Composable
fun ColorfulXArtworkScreen() {
    val context = LocalContext.current
    val backStack = LocalBackStack.current
    val prefs = koinInject<PreferencesManager>()
    val store = remember(prefs) { ColorfulXStore(prefs) }
    val scope = rememberCoroutineScope()
    val saved by store.flow.collectAsStateWithLifecycle(initialValue = ColorfulXSettings())

    // `live` is what is shown. Changes are saved a moment after the last edit.
    var live by remember { mutableStateOf(saved) }
    LaunchedEffect(saved) { live = saved }
    LaunchedEffect(live) {
        delay(SAVE_DELAY_MS)
        if (live != saved) store.save(saved, live)
    }

    val sampleNames = stringArrayResource(R.array.colorfulx_art_sample_names)
    val samples = remember { sampleCovers() }
    var sampleIndex by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableStateOf<Bitmap?>(null) }
    var chosenName by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf(false) }
    val bitmap = chosen ?: samples[sampleIndex]
    val albumName = chosenName ?: sampleNames.getOrElse(sampleIndex) { "" }
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val chooseLabel = stringResource(R.string.colorfulx_art_choose_image)

    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                scope.launch {
                    val bmp = withContext(Dispatchers.IO) { decodeSmallCover(context, uri) }
                    if (bmp != null) {
                        chosen = bmp
                        chosenName = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.')?.ifBlank { null } ?: chooseLabel
                    }
                }
            }
        }

    val look =
        remember(bitmap, live.maxColors, live.saturationBoost, live.brightnessLimit, live.repeats) {
            ColorfulXArtworkPalette.lookFromBitmap(bitmap, live.maxColors, live.saturationBoost, live.brightnessLimit, live.repeats)
        }
    val titleColor = live.artTitle?.let { Color(it) } ?: look.title.toComposeColor()
    val bodyColor = live.artBody?.let { Color(it) } ?: look.body.toComposeColor()
    val gradient = remember(look, live.artBackground) { live.artBackground?.let { backgroundVariants(it) } ?: look.colors }
    val songs = stringArrayResource(R.array.colorfulx_art_songs)

    Box(Modifier.fillMaxSize()) {
        ColorfulXBackground(
            colors = gradient,
            modifier = Modifier.fillMaxSize(),
            speed = live.speed,
            bias = live.bias,
            noise = live.noise,
            power = live.power,
            transitionSpeed = live.transitionSpeed,
            frameLimit = live.effectiveFrameLimit(context),
            renderScale = live.renderScale,
            repeats = live.repeats,
        )
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                Brush.verticalGradient(0.45f to Color.Black, 1f to Color.Transparent),
                                blendMode = BlendMode.DstIn,
                            )
                        },
            )
            Column(Modifier.offset(y = (-70).dp).padding(horizontal = 20.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(R.string.colorfulx_art_tag_album, R.string.colorfulx_art_tag_pop).forEach {
                        Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.12f)) {
                            Text(
                                stringResource(it),
                                color = bodyColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = albumName,
                        color = titleColor,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        Modifier.size(56.dp).clip(CircleShape).background(titleColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black.copy(alpha = 0.65f))
                    }
                }
                songs.forEachIndexed { i, song ->
                    Row(Modifier.padding(vertical = 13.dp, horizontal = 6.dp)) {
                        Text("${i + 1}", color = bodyColor, fontWeight = FontWeight.Bold, modifier = Modifier.size(width = 36.dp, height = 22.dp))
                        Column {
                            Text(song, color = titleColor, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.colorfulx_art_artist), color = bodyColor)
                        }
                    }
                }
                Text(
                    stringResource(R.string.colorfulx_art_preview_cover),
                    color = bodyColor,
                    modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    samples.forEachIndexed { i, bmp ->
                        Image(
                            bitmap = remember(bmp) { bmp.asImageBitmap() },
                            contentDescription = sampleNames.getOrElse(i) { "" },
                            contentScale = ContentScale.Crop,
                            modifier =
                                Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .then(
                                        if (chosen == null && sampleIndex == i) {
                                            Modifier.border(3.dp, Color.White, RoundedCornerShape(12.dp))
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clickable {
                                        chosen = null
                                        chosenName = null
                                        sampleIndex = i
                                    },
                        )
                    }
                    Surface(
                        onClick = { picker.launch("image/*") },
                        shape = RoundedCornerShape(50),
                        color = titleColor,
                    ) {
                        Text(
                            chooseLabel,
                            color = Color.Black.copy(alpha = 0.8f),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(120.dp).navigationBarsPadding())
        }
        Surface(
            onClick = { backStack.removeLastOrNull() },
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.35f),
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp),
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.colorfulx_back),
                tint = Color.White,
                modifier = Modifier.padding(10.dp),
            )
        }
        Surface(
            onClick = { editing = true },
            shape = RoundedCornerShape(50),
            color = titleColor,
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp),
        ) {
            Text(
                stringResource(R.string.colorfulx_art_edit),
                color = Color.Black.copy(alpha = 0.8f),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
            )
        }
    }

    if (editing) {
        ArtworkEditSheet(live = live, look = look, onChange = { live = it }, onDismiss = { editing = false })
    }
}

/** The editor: Color tab (Title, Body, Background) and Background tab (speed, brightness). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ArtworkEditSheet(
    live: ColorfulXSettings,
    look: ColorfulXArtworkLook,
    onChange: (ColorfulXSettings) -> Unit,
    onDismiss: () -> Unit,
    /** The artist page's "Edit view": adds the third color, featured opacity and logo switch. */
    artistView: Boolean = false,
) {
    var tab by remember { mutableIntStateOf(0) }
    var target by remember { mutableIntStateOf(0) } // 0 first, 1 second, 2 background, 3 third
    var hsvVersion by remember { mutableIntStateOf(0) }
    var hsv by remember { mutableStateOf(doubleArrayOf(0.0, 0.0, 1.0)) }
    var interacting by remember { mutableStateOf(false) }
    val undo = remember { mutableStateListOf<List<Int?>>() }
    val redo = remember { mutableStateListOf<List<Int?>>() }

    fun current() = listOf(live.artTitle, live.artBody, live.artBackground, live.artThird)

    fun apply(c: List<Int?>) = onChange(live.copy(artTitle = c[0], artBody = c[1], artBackground = c[2], artThird = c[3]))

    fun begin() {
        if (!interacting) {
            undo.add(current())
            redo.clear()
            interacting = true
        }
    }

    fun end() {
        interacting = false
    }

    fun setTarget(argb: Int?) =
        when (target) {
            0 -> onChange(live.copy(artTitle = argb))
            1 -> onChange(live.copy(artBody = argb))
            2 -> onChange(live.copy(artBackground = argb))
            else -> onChange(live.copy(artThird = argb))
        }

    val autoThird = live.artTitle?.let { Color(it) } ?: look.title.toComposeColor()
    val autoColors = listOf(look.title.toComposeColor(), look.body.toComposeColor(), look.colors.first().toComposeColor(), autoThird)
    val values = current()
    val colorOf = { i: Int -> values[i]?.let { Color(it) } ?: autoColors[i] }

    // Read the picker position again when the target changes or undo/redo/swatch changed the color.
    LaunchedEffect(target, hsvVersion) {
        val c = colorOf(target)
        hsv = ColorfulXHsv.fromRgb(c.red.toDouble(), c.green.toDouble(), c.blue.toDouble())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    enabled = undo.isNotEmpty(),
                    onClick = {
                        redo.add(current())
                        apply(undo.removeAt(undo.lastIndex))
                        hsvVersion++
                    },
                ) { Text(stringResource(R.string.colorfulx_art_undo)) }
                TextButton(
                    enabled = redo.isNotEmpty(),
                    onClick = {
                        undo.add(current())
                        apply(redo.removeAt(redo.lastIndex))
                        hsvVersion++
                    },
                ) { Text(stringResource(R.string.colorfulx_art_redo)) }
                Spacer(Modifier.weight(1f))
                FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text(stringResource(R.string.colorfulx_art_tab_color)) })
                FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text(stringResource(R.string.colorfulx_art_tab_background)) })
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = {
                        undo.add(current())
                        redo.clear()
                        apply(listOf(null, null, null, null))
                        hsvVersion++
                    },
                ) { Text(stringResource(R.string.colorfulx_art_reset_colors)) }
            }

            if (tab == 0) {
                val names =
                    listOf(
                        stringResource(R.string.colorfulx_art_title),
                        stringResource(R.string.colorfulx_art_body),
                        stringResource(R.string.colorfulx_art_background),
                        stringResource(R.string.colorfulx_art_third),
                    )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    val order = if (artistView) listOf(0, 1, 3, 2) else listOf(0, 1, 2)
                    order.forEach { i ->
                        val name = names[i]
                        Column(
                            Modifier.weight(1f).clickable { target = i },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(colorOf(i))
                                    .border(if (target == i) 3.dp else 1.dp, MaterialTheme.colorScheme.onSurface, CircleShape),
                            )
                            Text(
                                name,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                            Text(
                                stringResource(if (values[i] == null) R.string.colorfulx_art_automatic else R.string.colorfulx_art_custom),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                val swatches = if (target == 2) look.backgroundSwatches else look.textSwatches
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = values[target] == null,
                        onClick = {
                            begin()
                            setTarget(null)
                            end()
                            hsvVersion++
                        },
                        label = { Text(stringResource(R.string.colorfulx_art_auto)) },
                    )
                    swatches.forEach { c ->
                        val argb = c.toComposeColor().toArgb()
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(c.toComposeColor())
                                .border(if (values[target] == argb) 3.dp else 1.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                .clickable(onClickLabel = stringResource(R.string.colorfulx_pick_color)) {
                                    begin()
                                    setTarget(argb)
                                    end()
                                    hsvVersion++
                                },
                        )
                    }
                }
                Slider(
                    value = (hsv[0] * 360).toFloat(),
                    onValueChange = {
                        begin()
                        hsv = doubleArrayOf(it / 360.0, if (hsv[1] < 0.02) 0.6 else hsv[1], if (hsv[2] < 0.05) 0.8 else hsv[2])
                        setTarget(ColorfulXHsv.color(hsv[0], hsv[1], hsv[2]).toComposeColor().toArgb())
                    },
                    onValueChangeFinished = { end() },
                    valueRange = 0f..360f,
                )
                SaturationValueBox(
                    hue = hsv[0],
                    sat = hsv[1],
                    value = hsv[2],
                    onStart = { begin() },
                    onEnd = { end() },
                    onChange = { s, v ->
                        hsv = doubleArrayOf(hsv[0], s, v)
                        setTarget(ColorfulXHsv.color(hsv[0], s, v).toComposeColor().toArgb())
                    },
                )
                if (artistView) {
                    BackgroundSlider(
                        title = stringResource(R.string.colorfulx_art_featured),
                        subtitle = stringResource(R.string.colorfulx_art_featured_desc),
                        value = live.featuredAlpha,
                        range = ColorfulXLimits.featuredAlpha,
                        text = "${(live.featuredAlpha * 100).roundToInt()}%",
                    ) { onChange(live.copy(featuredAlpha = it)) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.colorfulx_art_tint_logo), Modifier.weight(1f))
                        Switch(checked = live.tintLogo, onCheckedChange = { onChange(live.copy(tintLogo = it)) })
                    }
                }
            } else {
                BackgroundSlider(
                    title = stringResource(R.string.colorfulx_speed),
                    subtitle = stringResource(R.string.colorfulx_speed_desc),
                    value = live.speed,
                    range = ColorfulXLimits.speed,
                    text = "%.2f".format(live.speed),
                ) { onChange(live.copy(speed = it)) }
                BackgroundSlider(
                    title = stringResource(R.string.colorfulx_brightness),
                    subtitle = stringResource(R.string.colorfulx_brightness_desc),
                    value = live.brightnessLimit,
                    range = ColorfulXLimits.brightnessLimit,
                    text = "${(live.brightnessLimit * 100).toInt()}%",
                ) { onChange(live.copy(brightnessLimit = it)) }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun BackgroundSlider(
    title: String,
    subtitle: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    text: String,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(text, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

/** Saturation (left to right) and brightness (bottom to top) of one hue. */
@Composable
private fun SaturationValueBox(
    hue: Double,
    sat: Double,
    value: Double,
    onChange: (Double, Double) -> Unit,
    onStart: () -> Unit,
    onEnd: () -> Unit,
) {
    var box by remember { mutableStateOf(IntSize.Zero) }
    val change = rememberUpdatedState(onChange)
    val start = rememberUpdatedState(onStart)
    val end = rememberUpdatedState(onEnd)

    fun move(p: Offset) {
        if (box.width > 0 && box.height > 0) {
            change.value(
                (p.x / box.width).coerceIn(0f, 1f).toDouble(),
                (1f - p.y / box.height).coerceIn(0f, 1f).toDouble(),
            )
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(140.dp)
            .clip(RoundedCornerShape(14.dp))
            .onSizeChanged { box = it }
            .pointerInput(Unit) {
                detectTapGestures(onTap = {
                    start.value()
                    move(it)
                    end.value()
                })
            }.pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = {
                        start.value()
                        move(it)
                    },
                    onDragEnd = { end.value() },
                    onDragCancel = { end.value() },
                ) { pointer, _ ->
                    pointer.consume()
                    move(pointer.position)
                }
            }.drawBehind {
                drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv((hue * 360).toFloat(), 1f, 1f))))
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                drawCircle(
                    Color.White,
                    radius = 12.dp.toPx(),
                    center = Offset((sat * size.width).toFloat(), ((1 - value) * size.height).toFloat()),
                    style = Stroke(3.dp.toPx()),
                )
            },
    )
}

/** Three close variants of one color, so the gradient still moves a little. */
internal fun backgroundVariants(argb: Int): List<ColorfulXColor> {
    val c = Color(argb)
    val hsv = ColorfulXHsv.fromRgb(c.red.toDouble(), c.green.toDouble(), c.blue.toDouble())
    return listOf(0.0, 0.04, -0.04).map { d -> ColorfulXHsv.color((hsv[0] + d + 1.0) % 1.0, hsv[1], hsv[2]) }
}

/** Four plain sample covers (the same pictures as in the demo). */
private fun sampleCovers(): List<Bitmap> {
    val defs =
        listOf(
            listOf("#8a6a10", "#e8b32c", "#5a3a08", "#f5d77a"),
            listOf("#7a2040", "#d8607a", "#40305a", "#f0a0a0"),
            listOf("#123a5a", "#2a7a9a", "#0c2030", "#e8a47a"),
            listOf("#555555", "#999999", "#2a2a2a", "#dddddd"),
        )
    return defs.map { c ->
        val bmp = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        paint.color = android.graphics.Color.parseColor(c[0])
        canvas.drawRect(0f, 0f, 200f, 200f, paint)
        listOf(Triple(140f, 60f, 75f), Triple(50f, 160f, 90f), Triple(120f, 130f, 35f)).forEachIndexed { i, (x, y, r) ->
            paint.color = android.graphics.Color.parseColor(c[i + 1])
            canvas.drawCircle(x, y, r, paint)
        }
        bmp
    }
}

/** Loads a picture at about 512 px: sharp enough for the header, cheap enough for the colors. */
private fun decodeSmallCover(
    context: Context,
    uri: Uri,
): Bitmap? =
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 512 && bounds.outHeight / (sample * 2) >= 512) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }.getOrNull()

private const val SAVE_DELAY_MS = 300L
