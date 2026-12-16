package me.spica27.spicamusic.addons.icons

import androidx.annotation.DrawableRes
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Icon as M3Icon

/*
 * Drop-in replacements. In the original files only the import line changes, for example
 * "import androidx.compose.material3.Icon" -> "import me.spica27.spicamusic.addons.icons.Icon".
 * They draw the picked PNG when custom icons are active, and the original icon otherwise.
 */

@Composable
internal fun customIconPainter(id: String): CustomIconPainter? {
    IconsState.start(LocalContext.current)
    if (!IconsState.active || isIconLocked(id)) return null
    val bmp: ImageBitmap = IconsState.bitmaps[id] ?: return null
    return remember(bmp) { CustomIconPainter(bmp) }
}

@Composable
fun Icon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    val custom = customIconPainter(imageVector.name)
    if (custom != null) {
        M3Icon(custom, contentDescription, modifier, if (IconsState.tint) tint else Color.Unspecified)
    } else {
        M3Icon(imageVector, contentDescription, modifier, tint)
    }
}

@Composable
fun Icon(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    val t = if (painter is CustomIconPainter && !IconsState.tint) Color.Unspecified else tint
    M3Icon(painter, contentDescription, modifier, t)
}

@Composable
fun Icon(
    bitmap: ImageBitmap,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    M3Icon(bitmap, contentDescription, modifier, tint)
}

/** Same as androidx rememberVectorPainter, but returns the custom PNG when one is picked. */
@Composable
fun rememberVectorPainter(image: ImageVector): Painter {
    val original = androidx.compose.ui.graphics.vector.rememberVectorPainter(image)
    return customIconPainter(image.name) ?: original
}

/** Same as androidx painterResource, but returns the custom PNG when one is picked. */
@Composable
fun painterResource(
    @DrawableRes id: Int,
): Painter {
    val original = androidx.compose.ui.res.painterResource(id)
    val context = LocalContext.current
    val name = remember(id) { runCatching { "res." + context.resources.getResourceEntryName(id) }.getOrNull() }
    return (name?.let { customIconPainter(it) }) ?: original
}

/** For code that paints a painter itself (the liquid tabs): no tint for a custom PNG when tint is off. */
internal fun iconColorFilter(
    painter: Painter,
    tint: Color,
): ColorFilter? = if (painter is CustomIconPainter && !IconsState.tint) null else ColorFilter.tint(tint)
