package com.ttandev.wenttoschool.ui.theme

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.vibrancy
import com.ttandev.wenttoschool.R
import com.ttandev.wenttoschool.academic.AppAppearance
import kotlin.math.roundToInt

@Immutable
data class WtsColors(
    val isDark: Boolean,
    val groupedBackground: Color,
    val cardBackground: Color,
    val glassFill: Color,
    val glassBorder: Color,
    val glassShadow: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val separator: Color,
    val accentBlue: Color,
    val accentGreen: Color,
    val accentOrange: Color,
    val accentRed: Color,
    val accentPurple: Color
)

private val LightWtsColors = WtsColors(
    isDark = false,
    groupedBackground = Color(0xFFF2F2F7),
    cardBackground = Color(0xFFFFFFFF),
    glassFill = Color(0xB2FFFFFF),
    glassBorder = Color(0xB3FFFFFF),
    glassShadow = Color(0x16000000),
    primaryText = Color(0xFF000000),
    secondaryText = Color(0xFF8E8E93),
    separator = Color(0x1E3C3C43),
    accentBlue = Color(0xFF007AFF),
    accentGreen = Color(0xFF34C759),
    accentOrange = Color(0xFFFF9500),
    accentRed = Color(0xFFFF3B30),
    accentPurple = Color(0xFFAF52DE)
)

private val DarkWtsColors = WtsColors(
    isDark = true,
    groupedBackground = Color(0xFF000000),
    cardBackground = Color(0xFF1C1C1E),
    glassFill = Color(0xC2262629),
    glassBorder = Color(0x3DFFFFFF),
    glassShadow = Color(0x55000000),
    primaryText = Color(0xFFFFFFFF),
    secondaryText = Color(0xFF98989F),
    separator = Color(0x38545458),
    accentBlue = Color(0xFF0A84FF),
    accentGreen = Color(0xFF30D158),
    accentOrange = Color(0xFFFF9F0A),
    accentRed = Color(0xFFFF453A),
    accentPurple = Color(0xFFBF5AF2)
)

val LocalWtsColors = staticCompositionLocalOf { LightWtsColors }

@Composable
fun WentToSchoolTheme(
    appearance: AppAppearance = AppAppearance.SYSTEM,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (appearance) {
        AppAppearance.SYSTEM -> systemDark
        AppAppearance.LIGHT -> false
        AppAppearance.DARK -> true
    }
    val wtsColors = if (dark) DarkWtsColors else LightWtsColors
    val m3Scheme = if (dark) {
        darkColorScheme(
            primary = wtsColors.accentBlue,
            background = wtsColors.groupedBackground,
            surface = wtsColors.cardBackground,
            onBackground = wtsColors.primaryText,
            onSurface = wtsColors.primaryText
        )
    } else {
        lightColorScheme(
            primary = wtsColors.accentBlue,
            background = wtsColors.groupedBackground,
            surface = wtsColors.cardBackground,
            onBackground = wtsColors.primaryText,
            onSurface = wtsColors.primaryText
        )
    }
    CompositionLocalProvider(LocalWtsColors provides wtsColors) {
        MaterialTheme(colorScheme = m3Scheme, content = content)
    }
}

/**
 * 液态玻璃容器：实时背景采样 + 高光描边 + 柔光投影。
 */
@Composable
fun LiquidGlassBox(
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalWtsColors.current
    val base = modifier.shadow(
        elevation = 10.dp,
        shape = shape,
        ambientColor = colors.glassShadow,
        spotColor = colors.glassShadow
    )
    val outerHairline = if (colors.isDark) Color(0x3DFFFFFF) else Color(0x1C000000)
    val glassModifier = if (backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        base
            .clip(shape)
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(22.dp.toPx())
                },
                onDrawSurface = {
                    drawRect(colors.glassFill)
                }
            )
            .border(
                width = 0.85.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(colors.glassBorder, outerHairline)
                ),
                shape = shape
            )
            .border(0.5.dp, outerHairline, shape)
    } else {
        base
            .clip(shape)
            .background(colors.glassFill)
            .border(0.85.dp, outerHairline, shape)
    }

    Box(modifier = glassModifier, content = content)
}

/**
 * 悬浮玻璃胶囊/圆形按钮（用于返回按钮与顶部胶囊操作）。
 */
@Composable
fun LiquidGlassPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    content: @Composable RowScope.() -> Unit
) {
    val colors = LocalWtsColors.current
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (colors.isDark) Color(0xE026262A) else Color(0xF5FFFFFF),
        shadowElevation = 6.dp,
        border = BorderStroke(
            width = 0.8.dp,
            color = if (colors.isDark) Color(0x33FFFFFF) else Color(0x18000000)
        ),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            content = content
        )
    }
}

/**
 * 二级页导航栏：左上角悬浮圆形玻璃返回按钮 + 居中粗体标题 + 可选右侧操作。
 */
@Composable
fun IosGlassTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    val colors = LocalWtsColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .height(44.dp)
    ) {
        LiquidGlassPill(
            onClick = onBack,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(42.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ChevronLeft,
                contentDescription = "返回",
                tint = colors.primaryText,
                modifier = Modifier.size(28.dp)
            )
        }
        Text(
            text = title,
            color = colors.primaryText,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.Center)
        )
        if (trailing != null) {
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = trailing
            )
        }
    }
}

/**
 * 绿色切换开关（51×31dp，弹性过渡）。
 */
@Composable
fun IosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalWtsColors.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.accentGreen else if (colors.isDark) Color(0xFF39393D) else Color(0xFFE5E5EA),
        label = "iosSwitchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.78f),
        label = "iosSwitchThumb"
    )
    Box(
        modifier = modifier
            .size(width = 51.dp, height = 31.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onCheckedChange(!checked) }
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(27.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
fun InsetGroupedSection(
    title: String? = null,
    footer: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalWtsColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        if (!title.isNullOrEmpty()) {
            Text(
                text = title,
                color = colors.secondaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
            )
        }
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.cardBackground,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(content = content)
        }
        if (!footer.isNullOrEmpty()) {
            Text(
                text = footer,
                color = colors.secondaryText,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
            )
        }
    }
}

@Composable
fun InsetGroupedRow(
    title: String,
    subtitle: String? = null,
    value: String? = null,
    titleColor: Color = LocalWtsColors.current.primaryText,
    icon: ImageVector? = null,
    iconTint: Color = LocalWtsColors.current.accentBlue,
    iconInSoftTile: Boolean = false,
    showChevron: Boolean = true,
    showDivider: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = LocalWtsColors.current
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                if (iconInSoftTile) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(iconTint.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = titleColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
                if (!subtitle.isNullOrEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        color = colors.secondaryText,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
            if (trailing != null) {
                trailing()
            } else {
                if (!value.isNullOrEmpty()) {
                    Text(
                        text = value,
                        color = colors.secondaryText,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(end = if (showChevron && onClick != null) 4.dp else 0.dp)
                    )
                }
                if (showChevron && onClick != null) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.secondaryText.copy(alpha = 0.55f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        if (showDivider) {
            HorizontalDivider(
                color = colors.separator,
                thickness = 0.5.dp,
                modifier = Modifier.padding(
                    start = when {
                        icon != null && iconInSoftTile -> 70.dp
                        icon != null -> 54.dp
                        else -> 18.dp
                    },
                    end = 18.dp
                )
            )
        }
    }
}

@Composable
fun GlassPillBadge(
    text: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = tint,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/**
 * 顶部轻提示气泡，全 App 共用（用水提示、设置提示等）。
 * 背景跟随外观主题：浅色纯白、深色纯黑；深色下页面背景同为纯黑，靠细描边区分边界。
 */
@Composable
fun WtsToast(
    message: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalWtsColors.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (colors.isDark) Color.Black else Color.White,
        border = BorderStroke(
            width = 1.dp,
            color = if (colors.isDark) Color(0x40FFFFFF) else Color(0x1A000000)
        ),
        shadowElevation = 14.dp,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 18.dp, top = 10.dp, bottom = 10.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.app_icon),
                contentDescription = null,
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(7.dp))
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                color = colors.primaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 270.dp)
            )
        }
    }
}

/**
 * 液态玻璃气泡选项浮层（外观主题、课表小组件显示模式共用）。
 *
 * 作为页面根 Box 的覆盖层与 `layerBackdrop` 内容同级绘制，避免气泡嵌在自身采样的层里造成自引用崩溃；
 * 依据触发行在根布局中的坐标定位，靠近底部时自动向上展开。
 */
@Composable
fun GlassOptionOverlay(
    expanded: Boolean,
    anchorInRoot: Rect?,
    rootBounds: Rect,
    backdrop: Backdrop?,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
    icons: List<ImageVector>? = null
) {
    val colors = LocalWtsColors.current
    val density = LocalDensity.current
    val anchor = anchorInRoot

    if (expanded && anchor != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() }
        )
    }

    if (anchor != null) {
        val bubbleWidthPx = with(density) { 184.dp.roundToPx() }
        val endGapPx = with(density) { 20.dp.roundToPx() }
        val gapPx = with(density) { 8.dp.roundToPx() }
        val belowOffsetPx = with(density) { 52.dp.roundToPx() }
        val estimatedHeightPx = with(density) { (options.size * 44 + 12).dp.roundToPx() }
        val containerHeightPx = rootBounds.height.roundToInt()
        var measuredHeightPx by remember(options.size) { mutableIntStateOf(0) }

        AnimatedVisibility(
            visible = expanded,
            enter = scaleIn(
                animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
                initialScale = 0.88f,
                transformOrigin = TransformOrigin(0.92f, 0f)
            ) + fadeIn(tween(150)),
            exit = scaleOut(
                animationSpec = tween(130),
                targetScale = 0.90f,
                transformOrigin = TransformOrigin(0.92f, 0f)
            ) + fadeOut(tween(110)),
            modifier = Modifier
                .offset {
                    val h = if (measuredHeightPx > 0) measuredHeightPx else estimatedHeightPx
                    val anchorRight = anchor.right - rootBounds.left
                    val anchorTop = anchor.top - rootBounds.top
                    val x = (anchorRight - endGapPx - bubbleWidthPx).toInt()
                    val belowY = anchorTop + belowOffsetPx
                    val fitsBelow = belowY + h <= containerHeightPx - gapPx
                    val y = (if (fitsBelow) belowY else anchorTop - h - gapPx).toInt().coerceAtLeast(gapPx)
                    IntOffset(x, y)
                }
                .onSizeChanged { measuredHeightPx = it.height }
        ) {
            LiquidGlassBox(
                backdrop = backdrop,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.width(184.dp)
            ) {
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    options.forEachIndexed { idx, label ->
                        val selected = idx == selectedIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(idx) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val icon = icons?.getOrNull(idx)
                            if (icon != null) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) colors.accentBlue else colors.primaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Text(
                                text = label,
                                color = if (selected) colors.accentBlue else colors.primaryText,
                                fontSize = 15.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colors.accentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (idx < options.lastIndex) {
                            HorizontalDivider(
                                color = colors.separator,
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
