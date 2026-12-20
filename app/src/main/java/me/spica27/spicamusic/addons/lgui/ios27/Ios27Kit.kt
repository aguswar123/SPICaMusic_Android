package me.spica27.spicamusic.addons.lgui.ios27

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import me.spica27.spicamusic.addons.liquidglass.components.LiquidButton

/*
 * iOS 27 style list kit for the Liquid glass UI section.
 * Design reference: the LiquidGlassUI project (sizes, spacing, colors and type scale of its
 * iOS 27 list kit). This is a small rewrite, not a copy of its engine: nothing here draws glass
 * except [Ios27ActionButton], which uses the app's Liquid glass v2 button.
 */

internal object Ios27Tokens {
    val ContentMargin = 16.dp
    val RowHeight = 52.dp
    val TallRowHeight = 68.dp
    val RowPadding = 16.dp
    val RowVerticalPadding = 11.dp
    val SeparatorInset = 16.dp
    val SeparatorHeight = 1.dp
    val SectionHeaderHeight = 42.dp
    val ProminentHeaderHeight = 45.dp
    val ExtraProminentHeaderHeight = 48.dp
    val SectionFooterHeight = 32.dp
    val SectionHeaderPadding = 10.dp
    val GroupRadius = 26.dp
    val GroupGap = 10.dp
    val CompactHeaderHeight = 54.dp
    val LeadingGap = 16.dp
    val TrailingGap = 8.dp
    val IconSize = 30.dp
    val IconRadius = 7.dp
    val TallIconSize = 44.dp
    val TallIconRadius = 11.dp

    /** Start inset of a divider when the row has a standard icon tile in front of it. */
    val SeparatorInsetWithIcon = RowPadding + IconSize + LeadingGap

    object Type {
        private fun style(size: Int, line: Int, spacing: Float, weight: FontWeight = FontWeight.Normal) =
            TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontSize = size.sp,
                lineHeight = line.sp,
                letterSpacing = spacing.sp,
                fontWeight = weight,
            )

        val LargeTitle = style(34, 41, 0.4f)
        val Title3 = style(20, 25, -0.45f)
        val Headline = style(17, 22, -0.43f, FontWeight.SemiBold)
        val Body = style(17, 22, -0.43f)
        val Subheadline = style(15, 20, -0.23f)
        val Footnote = style(13, 18, -0.08f)
    }
}

@Immutable
internal data class Ios27Colors(
    val isDark: Boolean,
    val page: Color,
    val group: Color,
    val label: Color,
    val secondaryLabel: Color,
    val separator: Color,
    val pressed: Color,
    val blue: Color,
    val green: Color,
    val orange: Color,
    val red: Color,
)

internal fun ios27Colors(dark: Boolean): Ios27Colors =
    if (dark) {
        Ios27Colors(
            isDark = true,
            page = Color(0xFF000000),
            group = Color(0xFF1C1C1E),
            label = Color(0xFFFFFFFF),
            secondaryLabel = Color(0xFFEBEBF5).copy(alpha = 0.7f),
            separator = Color(0xFF363638),
            pressed = Color(0xFF767680).copy(alpha = 0.24f),
            blue = Color(0xFF0091FF),
            green = Color(0xFF30D158),
            orange = Color(0xFFFF9230),
            red = Color(0xFFFF4245),
        )
    } else {
        Ios27Colors(
            isDark = false,
            page = Color(0xFFF2F2F7),
            group = Color(0xFFFFFFFF),
            label = Color(0xFF000000),
            secondaryLabel = Color(0xFF3C3C43).copy(alpha = 0.6f),
            separator = Color(0xFFE6E6E6),
            pressed = Color(0xFF767680).copy(alpha = 0.12f),
            blue = Color(0xFF0088FF),
            green = Color(0xFF34C759),
            orange = Color(0xFFFF8D28),
            red = Color(0xFFFF383C),
        )
    }

internal val LocalIos27Colors = staticCompositionLocalOf { ios27Colors(false) }

/** True when the app theme is dark. */
@Composable
internal fun appIsDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** Only the iOS 27 parts read these colors. The app theme is not changed. */
@Composable
internal fun Ios27Theme(
    dark: Boolean,
    content: @Composable () -> Unit,
) {
    val colors = remember(dark) { ios27Colors(dark) }
    CompositionLocalProvider(LocalIos27Colors provides colors, content = content)
}

/** A page-colored rounded frame that holds a live preview. */
@Composable
internal fun Ios27Frame(
    dark: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = remember(dark) { ios27Colors(dark) }
    Ios27Theme(dark) {
        Column(
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(colors.page)
                .padding(Ios27Tokens.ContentMargin),
            verticalArrangement = Arrangement.spacedBy(Ios27Tokens.GroupGap),
            content = content,
        )
    }
}

/** Full row press: one uniform overlay that fades out after release, no ripple. */
@Composable
internal fun Modifier.ios27Pressable(
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val alpha by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = tween(if (pressed) 0 else 120),
        label = "ios27_press",
    )
    val color = LocalIos27Colors.current.pressed
    return this
        .clickable(
            interactionSource = source,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
        )
        .drawWithContent {
            drawContent()
            if (alpha > 0f) drawRect(color, alpha = alpha)
        }
}

@Composable
internal fun Ios27PageHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    compact: Boolean = false,
) {
    val colors = LocalIos27Colors.current
    if (compact) {
        Box(
            modifier
                .fillMaxWidth()
                .heightIn(min = Ios27Tokens.CompactHeaderHeight)
                .padding(bottom = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = title,
                style = Ios27Tokens.Type.Headline,
                color = colors.label,
                modifier = Modifier.semantics { heading() },
            )
        }
        return
    }
    Column(
        modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = Ios27Tokens.Type.LargeTitle.copy(fontWeight = FontWeight.Bold),
            color = colors.label,
            modifier = Modifier.semantics { heading() },
        )
        if (subtitle != null) {
            Text(subtitle, style = Ios27Tokens.Type.Subheadline, color = colors.secondaryLabel)
        }
    }
}

internal enum class Ios27SectionEmphasis { Nested, Prominent, ExtraProminent }

/** One opaque rounded group. Rows inside are joined, separated by [Ios27ListDivider]. */
@Composable
internal fun Ios27ListSection(
    modifier: Modifier = Modifier,
    title: String? = null,
    footer: String? = null,
    emphasis: Ios27SectionEmphasis = Ios27SectionEmphasis.Nested,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalIos27Colors.current
    val headerHeight =
        when (emphasis) {
            Ios27SectionEmphasis.Nested -> Ios27Tokens.SectionHeaderHeight
            Ios27SectionEmphasis.Prominent -> Ios27Tokens.ProminentHeaderHeight
            Ios27SectionEmphasis.ExtraProminent -> Ios27Tokens.ExtraProminentHeaderHeight
        }
    val headerStyle =
        when (emphasis) {
            Ios27SectionEmphasis.Nested -> Ios27Tokens.Type.Footnote
            Ios27SectionEmphasis.Prominent -> Ios27Tokens.Type.Headline
            Ios27SectionEmphasis.ExtraProminent -> Ios27Tokens.Type.Title3
        }.copy(fontWeight = FontWeight.SemiBold)
    Column(modifier.fillMaxWidth()) {
        if (title != null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = headerHeight)
                    .padding(horizontal = Ios27Tokens.RowPadding, vertical = Ios27Tokens.SectionHeaderPadding),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = title,
                    style = headerStyle,
                    color = if (emphasis == Ios27SectionEmphasis.Nested) colors.secondaryLabel else colors.label,
                    modifier = Modifier.semantics { heading() },
                )
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Ios27Tokens.GroupRadius))
                .background(colors.group),
            content = content,
        )
        if (footer != null) {
            Text(
                text = footer,
                color = colors.secondaryLabel,
                style = Ios27Tokens.Type.Footnote,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = Ios27Tokens.SectionFooterHeight)
                        .padding(
                            start = Ios27Tokens.RowPadding,
                            end = Ios27Tokens.RowPadding,
                            top = 8.dp,
                            bottom = 6.dp,
                        ),
            )
        }
    }
}

@Composable
internal fun Ios27ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    detail: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    disclosure: Boolean = onClick != null,
) {
    val colors = LocalIos27Colors.current
    // Minimums, not fixed heights: a bigger font scale or two lines may grow the row.
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = if (subtitle == null) Ios27Tokens.RowHeight else Ios27Tokens.TallRowHeight)
            .then(if (onClick != null) Modifier.ios27Pressable(enabled = enabled, onClick = onClick) else Modifier)
            .padding(horizontal = Ios27Tokens.RowPadding, vertical = Ios27Tokens.RowVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(Ios27Tokens.LeadingGap))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = if (enabled) colors.label else colors.secondaryLabel,
                style = Ios27Tokens.Type.Body,
            )
            if (subtitle != null) {
                Text(subtitle, color = colors.secondaryLabel, style = Ios27Tokens.Type.Subheadline)
            }
        }
        if (detail != null || trailing != null || disclosure) Spacer(Modifier.width(Ios27Tokens.TrailingGap))
        if (detail != null) {
            Text(
                text = detail,
                modifier = Modifier.widthIn(max = 120.dp),
                color = colors.secondaryLabel,
                style = Ios27Tokens.Type.Body,
                textAlign = TextAlign.End,
            )
            if (trailing != null || disclosure) Spacer(Modifier.width(8.dp))
        }
        trailing?.invoke()
        if (disclosure) Ios27DisclosureIndicator()
    }
}

@Composable
internal fun Ios27ListDivider(
    modifier: Modifier = Modifier,
    startInset: Dp = Ios27Tokens.SeparatorInset,
) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = startInset, end = Ios27Tokens.SeparatorInset),
    ) {
        Spacer(
            Modifier
                .fillMaxWidth()
                .height(Ios27Tokens.SeparatorHeight)
                .background(LocalIos27Colors.current.separator),
        )
    }
}

/** A rounded colored tile for the front of a row (the 30dp slot, or [tall] 44dp). */
@Composable
internal fun Ios27IconTile(
    color: Color,
    modifier: Modifier = Modifier,
    tall: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .size(if (tall) Ios27Tokens.TallIconSize else Ios27Tokens.IconSize)
            .clip(RoundedCornerShape(if (tall) Ios27Tokens.TallIconRadius else Ios27Tokens.IconRadius))
            .background(color),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

// The list chevron outline of the iOS 27 kit, normalized to a 0..1 box.
private fun chevronPath() =
    Path().apply {
        moveTo(0.55811f, 0.35254f)
        quadraticBezierTo(0.55811f, 0.33984f, 0.55322f, 0.32910f)
        quadraticBezierTo(0.54834f, 0.31836f, 0.53809f, 0.30811f)
        lineTo(0.24561f, 0.01855f)
        quadraticBezierTo(0.22949f, 0.00244f, 0.20654f, 0.00244f)
        quadraticBezierTo(0.18262f, 0.00244f, 0.16602f, 0.01855f)
        quadraticBezierTo(0.14941f, 0.03516f, 0.14941f, 0.05859f)
        quadraticBezierTo(0.14941f, 0.08203f, 0.16748f, 0.10010f)
        lineTo(0.42383f, 0.35254f)
        lineTo(0.16748f, 0.60498f)
        quadraticBezierTo(0.14941f, 0.62305f, 0.14941f, 0.64648f)
        quadraticBezierTo(0.14941f, 0.66992f, 0.16602f, 0.68604f)
        quadraticBezierTo(0.18262f, 0.70264f, 0.20654f, 0.70264f)
        quadraticBezierTo(0.22949f, 0.70264f, 0.24561f, 0.68652f)
        lineTo(0.53809f, 0.39697f)
        quadraticBezierTo(0.55811f, 0.37793f, 0.55811f, 0.35254f)
        close()
    }

/** The ">" arrow at the end of a tappable row. */
@Composable
internal fun Ios27DisclosureIndicator(
    modifier: Modifier = Modifier,
    color: Color = LocalIos27Colors.current.secondaryLabel,
) {
    val path = remember { chevronPath() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(modifier.size(width = 8.dp, height = 22.dp)) {
        val glyph = 17.dp.toPx()
        val tx = -0.14941f * glyph + 0.5.dp.toPx()
        val ty = (size.height - (0.70264f - 0.00244f) * glyph) / 2f - 0.00244f * glyph
        withTransform({
            if (rtl) scale(-1f, 1f, Offset(size.width / 2f, size.height / 2f))
            translate(tx, ty)
            scale(glyph, glyph, Offset.Zero)
        }) {
            drawPath(path, color)
        }
    }
}

/** The reorder handle (three bars) at the end of a row. */
@Composable
internal fun Ios27DragIndicator(
    modifier: Modifier = Modifier,
    color: Color = LocalIos27Colors.current.secondaryLabel.copy(alpha = 0.5f),
) {
    Canvas(modifier.size(width = 34.dp, height = 50.dp)) {
        val barWidth = 18.dp.toPx()
        val barHeight = 2.5.dp.toPx()
        val gap = 4.5.dp.toPx()
        val total = barHeight * 3 + gap * 2
        val left = (size.width - barWidth) / 2f
        val top = (size.height - total) / 2f
        repeat(3) { i ->
            drawRoundRect(
                color = color,
                topLeft = Offset(left, top + i * (barHeight + gap)),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barHeight / 2f),
            )
        }
    }
}

/**
 * A glass action button. Drawn with the Liquid glass v2 button (Android 13 and up);
 * older phones get a plain pill. The glass samples the flat group color behind it.
 */
@Composable
internal fun Ios27ActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalIos27Colors.current
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val group = colors.group
        val backdrop = rememberCanvasBackdrop { drawRect(group) }
        LiquidButton(
            onClick = onClick,
            backdrop = backdrop,
            modifier = modifier.heightIn(min = 44.dp).semantics { contentDescription = label },
        ) {
            Text(
                text = label,
                color = colors.label,
                style = Ios27Tokens.Type.Body,
                modifier = Modifier.padding(horizontal = 22.dp),
            )
        }
    } else {
        Box(
            modifier
                .heightIn(min = 44.dp)
                .clip(CircleShape)
                .background(colors.pressed)
                .ios27Pressable(onClick = onClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = colors.label,
                style = Ios27Tokens.Type.Body,
                modifier = Modifier.padding(horizontal = 22.dp),
            )
        }
    }
}
