package com.ttandev.wenttoschool.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.RectF as AndroidRectF
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Shower
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ttandev.wenttoschool.academic.AcademicStore
import com.ttandev.wenttoschool.academic.AcademicUiState
import com.ttandev.wenttoschool.ui.theme.GlassOptionOverlay
import com.ttandev.wenttoschool.ui.theme.InsetGroupedRow
import com.ttandev.wenttoschool.ui.theme.InsetGroupedSection
import com.ttandev.wenttoschool.ui.theme.IosGlassTopBar
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.ttandev.wenttoschool.widget.WidgetCustomStyle
import com.ttandev.wenttoschool.widget.WidgetStyleStore
import com.ttandev.wenttoschool.widget.WtsWidgetKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt
import com.ttandev.wenttoschool.ui.theme.WtsIcons

private data class WidgetColorPreset(
    val name: String,
    val hex: String?,
    val swatch: Color
)

private val WIDGET_COLOR_PRESETS = listOf(
    WidgetColorPreset("默认", null, Color.Transparent),
    WidgetColorPreset("纯白", "#FFFFFF", Color.White),
    WidgetColorPreset("纯黑", "#111827", Color(0xFF111827)),
    WidgetColorPreset("浅灰", "#E5E7EB", Color(0xFFE5E7EB)),
    WidgetColorPreset("深灰", "#374151", Color(0xFF374151)),
    WidgetColorPreset("暖黄", "#FEF08A", Color(0xFFFEF08A)),
    WidgetColorPreset("校园蓝", "#2563EB", Color(0xFF2563EB)),
    WidgetColorPreset("珊瑚红", "#EF4444", Color(0xFFEF4444)),
    WidgetColorPreset("翠绿", "#10B981", Color(0xFF10B981))
)

/**
 * 小组件管理页（我的 → 详细设置 → 外观与个性化 → 小组件）：
 * - 针对 OriginOS / ColorOS / HyperOS 显示定制添加路径引导；
 * - 展示全部 6 个小组件的已添加状态，并支持一键添加到桌面（Launcher 支持时）；
 * - 点击任意小组件可更换自定义背景图、重置默认背景及调节文字颜色。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetSettingsScreen(
    academicStore: AcademicStore,
    state: AcademicUiState,
    onShowToast: (String) -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalWtsColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scrollState = rememberScrollState()
    val searchHighlight = LocalMineSearchHighlight.current
    val romGuide = remember { WidgetStyleStore.detectRomGuide() }

    var addedKinds by remember { mutableStateOf(WidgetStyleStore.addedWidgetKinds(context)) }
    var styleRevision by remember { mutableIntStateOf(0) }
    var editingKind by remember { mutableStateOf<WtsWidgetKind?>(null) }
    var widgetModeExpanded by remember { mutableStateOf(false) }
    val widgetModes = remember { listOf("智能切换", "始终下节课", "精简列表") }
    var widgetModeAnchor by remember { mutableStateOf<Rect?>(null) }
    var rootBounds by remember { mutableStateOf(Rect.Zero) }
    val localBackdrop = rememberLayerBackdrop()

    // 搜索直达「小号课表显示模式」时自动展开选项菜单
    LaunchedEffect(searchHighlight.pendingAnchor, searchHighlight.focusToken) {
        if (searchHighlight.pendingAnchor == "widget_mode") {
            widgetModeExpanded = true
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val kinds = WidgetStyleStore.addedWidgetKinds(context)
                addedKinds = kinds
                if (kinds.isNotEmpty()) {
                    WidgetStyleStore.markGuideSeen(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
            .onGloballyPositioned { rootBounds = it.boundsInRoot() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(localBackdrop)
        ) {
            IosGlassTopBar(title = "小组件", onBack = onBack)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // 1. 机型 ROM 专属添加指引
                InsetGroupedSection(title = "如何添加到桌面 · ${romGuide.romName}") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = romGuide.highlight,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.accentBlue,
                            lineHeight = 19.sp
                        )
                        romGuide.steps.forEachIndexed { idx, step ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(colors.accentBlue),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        style = TextStyle(
                                            lineHeight = 11.sp,
                                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                                            lineHeightStyle = LineHeightStyle(
                                                alignment = LineHeightStyle.Alignment.Center,
                                                trim = LineHeightStyle.Trim.Both
                                            )
                                        )
                                    )
                                }
                                Text(
                                    text = step,
                                    fontSize = 14.sp,
                                    color = colors.primaryText,
                                    lineHeight = 20.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // 2. 全部 6 个小组件列表与样式自定义入口
                InsetGroupedSection(
                    title = "桌面小组件（已添加 ${addedKinds.size}/${WtsWidgetKind.entries.size}）",
                    footer = "点击任意小组件可更换自定义背景图或调整文字颜色。"
                ) {
                    val rev = styleRevision // 订阅变化
                    WtsWidgetKind.entries.forEachIndexed { index, kind ->
                        val isAdded = addedKinds.contains(kind)
                        val style = remember(rev, kind) { WidgetStyleStore.style(context, kind) }
                        val icon = when (kind) {
                            WtsWidgetKind.COURSE_SMALL -> Icons.Rounded.CalendarToday
                            WtsWidgetKind.COURSE_MEDIUM -> Icons.Rounded.CalendarMonth
                            WtsWidgetKind.ELECTRICITY -> WtsIcons.Bolt
                            WtsWidgetKind.SHOWER_SMALL -> Icons.Rounded.Shower
                            WtsWidgetKind.SHOWER_MEDIUM -> WtsIcons.Split2x1
                            WtsWidgetKind.PDD_PARCEL -> WtsIcons.Parcel
                        }
                        val iconTint = when (kind) {
                            WtsWidgetKind.COURSE_SMALL, WtsWidgetKind.COURSE_MEDIUM -> colors.accentBlue
                            WtsWidgetKind.ELECTRICITY -> colors.accentOrange
                            WtsWidgetKind.SHOWER_SMALL, WtsWidgetKind.SHOWER_MEDIUM -> colors.accentGreen
                            WtsWidgetKind.PDD_PARCEL -> colors.accentRed
                        }
                        Box(modifier = Modifier.fillMaxWidth().mineSearchTarget("widget_${kind.key}", scrollState)) {
                            InsetGroupedRow(
                                title = "${kind.displayName}  ${kind.sizeLabel}",
                                subtitle = if (style.isCustomized) "已自定义样式 · ${kind.subtitle}" else kind.subtitle,
                                icon = icon,
                                iconTint = iconTint,
                                showDivider = index < WtsWidgetKind.entries.lastIndex,
                                onClick = { editingKind = kind },
                                trailing = {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(
                                                if (isAdded) colors.accentGreen.copy(alpha = 0.14f)
                                                else colors.secondaryText.copy(alpha = 0.12f)
                                            )
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = if (isAdded) "已添加" else "未添加",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isAdded) colors.accentGreen else colors.secondaryText
                                        )
                                    }
                                }
                            )
                        }
                    }
                }

                // 3. 课表小号组件显示模式
                InsetGroupedSection(title = "课表小组件显示") {
                    Box(modifier = Modifier.fillMaxWidth().mineSearchTarget("widget_mode", scrollState).onGloballyPositioned { widgetModeAnchor = it.boundsInRoot() }) {
                        InsetGroupedRow(
                            title = "小号课表显示模式",
                            showChevron = false,
                            showDivider = false,
                            onClick = { widgetModeExpanded = !widgetModeExpanded },
                            trailing = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable { widgetModeExpanded = !widgetModeExpanded }
                                ) {
                                    Text(
                                        text = widgetModes.getOrElse(state.widgetMode) { "智能切换" },
                                        color = colors.secondaryText,
                                        fontSize = 15.sp
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Icon(
                                        Icons.Rounded.UnfoldMore,
                                        contentDescription = null,
                                        tint = colors.secondaryText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        )
                    }
                }

                Spacer(Modifier.height(92.dp))
            }
        }

        GlassOptionOverlay(
            expanded = widgetModeExpanded,
            anchorInRoot = widgetModeAnchor,
            rootBounds = rootBounds,
            backdrop = localBackdrop,
            options = widgetModes,
            selectedIndex = state.widgetMode,
            onSelect = { idx ->
                academicStore.setWidgetMode(idx)
                widgetModeExpanded = false
            },
            onDismiss = { widgetModeExpanded = false }
        )
    }

    editingKind?.let { kind ->
        WidgetStyleEditorSheet(
            kind = kind,
            onChanged = {
                styleRevision++
                addedKinds = WidgetStyleStore.addedWidgetKinds(context)
            },
            onShowToast = onShowToast,
            onDismiss = { editingKind = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetStyleEditorSheet(
    kind: WtsWidgetKind,
    onChanged: () -> Unit,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalWtsColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val screenHeightDp = LocalConfiguration.current.screenHeightDp

    var style by remember(kind) { mutableStateOf(WidgetStyleStore.style(context, kind)) }
    var previewBitmap by remember(kind) { mutableStateOf<Bitmap?>(WidgetStyleStore.loadBackgroundBitmap(context, kind)) }
    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    val isCropping = pendingCropBitmap != null
    val isCroppingLatest by rememberUpdatedState(isCropping)

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { !isCroppingLatest }
    )
    val sheetContainerColor by animateColorAsState(
        targetValue = if (isCropping) Color.Black else colors.cardBackground,
        animationSpec = tween(260),
        label = "widgetSheetBg"
    )
    val compactHeight = (screenHeightDp * 0.64f).dp.coerceIn(440.dp, 560.dp)
    val fullHeight = (screenHeightDp * 0.90f).dp
    val animatedSheetHeight by animateDpAsState(
        targetValue = if (isCropping) fullHeight else compactHeight,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
        label = "widgetSheetHeight"
    )

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    WidgetStyleStore.decodeUriForCrop(context, uri)
                }
                if (decoded != null) {
                    pendingCropBitmap = decoded
                } else {
                    onShowToast("图片读取失败，请重试")
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isCroppingLatest) onDismiss() },
        sheetState = sheetState,
        containerColor = sheetContainerColor,
        dragHandle = if (isCropping) null else ({ androidx.compose.material3.BottomSheetDefaults.DragHandle() })
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(animatedSheetHeight)
        ) {
            AnimatedContent(
                targetState = pendingCropBitmap,
                transitionSpec = {
                    fadeIn(tween(220)) togetherWith fadeOut(tween(160))
                },
                label = "widgetEditorCropTransition"
            ) { cropSource ->
                if (cropSource != null) {
                    WidgetImageCropContent(
                        bitmap = cropSource,
                        aspectRatio = if (kind.isWide) 2.12f else 1f,
                        outputWidth = if (kind.isWide) 640 else 480,
                        outputHeight = if (kind.isWide) 302 else 480,
                        title = "裁切背景（${kind.sizeLabel}）",
                        onCancel = { pendingCropBitmap = null },
                        onConfirm = { cropped ->
                            pendingCropBitmap = null
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) {
                                    WidgetStyleStore.saveBackgroundBitmap(context, kind, cropped)
                                }
                                if (ok) {
                                    style = WidgetStyleStore.style(context, kind)
                                    previewBitmap = WidgetStyleStore.loadBackgroundBitmap(context, kind)
                                    onChanged()
                                    onShowToast("背景已更新，桌面小组件已刷新")
                                } else {
                                    onShowToast("保存背景失败，请重试")
                                }
                            }
                        }
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = kind.displayName,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.primaryText
                            )
                            Text(
                                text = "${kind.sizeLabel} · ${kind.subtitle}",
                                fontSize = 12.sp,
                                color = colors.secondaryText
                            )
                        }

                        // 预览卡片
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            WidgetStylePreviewCard(
                                kind = kind,
                                bitmap = previewBitmap,
                                style = style
                            )
                        }

                        // 背景图操作
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accentBlue)
                            ) {
                                Text("更换自定义背景", fontWeight = FontWeight.SemiBold)
                            }

                            if (style.hasCustomBackground) {
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            WidgetStyleStore.clearBackground(context, kind)
                                            style = WidgetStyleStore.style(context, kind)
                                            previewBitmap = null
                                            onChanged()
                                            onShowToast("已恢复默认背景")
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("重置背景", color = colors.accentRed)
                                }
                            }
                        }

                        // 文字颜色选择
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "文字颜色",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primaryText
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                WIDGET_COLOR_PRESETS.forEach { preset ->
                                    val selected = style.textColorHex == preset.hex
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.clickable {
                                            scope.launch {
                                                WidgetStyleStore.setTextColorHex(context, kind, preset.hex)
                                                style = WidgetStyleStore.style(context, kind)
                                                onChanged()
                                            }
                                        }
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .border(
                                                    width = if (selected) 2.5.dp else 1.dp,
                                                    color = if (selected) colors.accentBlue else colors.separator,
                                                    shape = CircleShape
                                                )
                                                .padding(3.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (preset.hex == null) {
                                                        Brush.sweepGradient(listOf(Color.White, Color.Gray, Color.Black, Color.White))
                                                    } else {
                                                        Brush.linearGradient(listOf(preset.swatch, preset.swatch))
                                                    }
                                                )
                                        )
                                        Text(
                                            text = preset.name,
                                            fontSize = 11.sp,
                                            color = if (selected) colors.accentBlue else colors.secondaryText,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "更换自定义背景后，若文字不够清晰，可切换文字颜色提升可读性。",
                                fontSize = 12.sp,
                                color = colors.secondaryText
                            )
                        }

                        if (style.isCustomized) {
                            HorizontalDivider(color = colors.separator, thickness = 0.5.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        scope.launch {
                                            WidgetStyleStore.reset(context, kind)
                                            style = WidgetStyleStore.style(context, kind)
                                            previewBitmap = null
                                            onChanged()
                                            onShowToast("已恢复默认样式")
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = colors.accentRed,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "恢复默认样式",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.accentRed
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetImageCropContent(
    bitmap: Bitmap,
    aspectRatio: Float,
    outputWidth: Int,
    outputHeight: Int,
    title: String,
    onCancel: () -> Unit,
    onConfirm: (Bitmap) -> Unit
) {
    val density = LocalDensity.current
    val imgAspect = max(bitmap.width, 1).toFloat() / max(bitmap.height, 1).toFloat()

    var scale by remember(bitmap) { mutableFloatStateOf(1f) }
    var offsetX by remember(bitmap) { mutableFloatStateOf(0f) }
    var offsetY by remember(bitmap) { mutableFloatStateOf(0f) }

    fun clampOffsets(rawX: Float, rawY: Float, zoom: Float, cW: Float, cH: Float): Pair<Float, Float> {
        val baseW = max(cW, cH * imgAspect)
        val baseH = baseW / imgAspect
        val drawW = baseW * zoom
        val drawH = baseH * zoom
        val maxX = max(0f, (drawW - cW) / 2f)
        val maxY = max(0f, (drawH - cH) / 2f)
        return rawX.coerceIn(-maxX, maxX) to rawY.coerceIn(-maxY, maxY)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        val maxW = with(density) { (maxWidth - 44.dp).toPx().coerceAtLeast(160f) }
        val maxH = with(density) { (maxHeight - 200.dp).toPx().coerceAtLeast(160f) }
        val cW = minOf(maxW, maxH * aspectRatio)
        val cH = cW / aspectRatio

        val baseW = max(cW, cH * imgAspect)
        val baseH = baseW / imgAspect
        val drawWDp = with(density) { (baseW * scale).toDp() }
        val drawHDp = with(density) { (baseH * scale).toDp() }
        val cornerPx = with(density) { 22.dp.toPx() }
        val strokePx = with(density) { 1.5.dp.toPx() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(bitmap, cW, cH) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val oldScale = scale
                        val nextScale = (oldScale * zoom).coerceIn(1f, 5f)
                        val zoomRatio = nextScale / oldScale
                        val focalX = centroid.x - size.width / 2f
                        val focalY = centroid.y - size.height / 2f
                        val nextRawX = focalX - (focalX - offsetX) * zoomRatio + pan.x
                        val nextRawY = focalY - (focalY - offsetY) * zoomRatio + pan.y
                        val (cx, cy) = clampOffsets(
                            nextRawX,
                            nextRawY,
                            nextScale,
                            cW,
                            cH
                        )
                        scale = nextScale
                        offsetX = cx
                        offsetY = cy
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .requiredSize(width = drawWDp, height = drawHDp)
                    .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            )

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            ) {
                drawRect(Color.Black.copy(alpha = 0.62f))
                val left = (size.width - cW) / 2f
                val top = (size.height - cH) / 2f
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = Offset(left, top),
                    size = Size(cW, cH),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    blendMode = BlendMode.Clear
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.9f),
                    topLeft = Offset(left, top),
                    size = Size(cW, cH),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    style = Stroke(width = strokePx)
                )
            }
        }

        // 顶部栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = onCancel) {
                Text("取消", color = Color.White, fontSize = 15.sp)
            }
            Text(
                text = title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            TextButton(
                onClick = {
                    val drawW = baseW * scale
                    val drawH = baseH * scale
                    val factor = outputWidth.toFloat() / max(cW, 1f)

                    val out = Bitmap.createBitmap(outputWidth, outputHeight, Bitmap.Config.ARGB_8888)
                    val canvas = AndroidCanvas(out)
                    val dst = AndroidRectF(
                        (outputWidth - drawW * factor) / 2f + offsetX * factor,
                        (outputHeight - drawH * factor) / 2f + offsetY * factor,
                        (outputWidth + drawW * factor) / 2f + offsetX * factor,
                        (outputHeight + drawH * factor) / 2f + offsetY * factor
                    )
                    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG)
                    canvas.drawBitmap(bitmap, null, dst, paint)
                    onConfirm(out)
                }
            ) {
                Text("使用", color = Color(0xFF3B82F6), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }

        // 底部提示
        Text(
            text = "双指缩放并拖动图片，调整小组件显示区域",
            color = Color.White.copy(alpha = 0.78f),
            fontSize = 13.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 26.dp)
        )
    }
}

@Composable
private fun WidgetStylePreviewCard(
    kind: WtsWidgetKind,
    bitmap: Bitmap?,
    style: WidgetCustomStyle
) {
    val defaultTextColor = when (kind) {
        WtsWidgetKind.COURSE_SMALL, WtsWidgetKind.COURSE_MEDIUM -> Color.White
        else -> Color(0xFF1C1C1E)
    }
    val textColor = WidgetStyleStore.parseColor(style.textColorHex) ?: defaultTextColor
    val bgBrush = when (kind) {
        WtsWidgetKind.COURSE_SMALL, WtsWidgetKind.COURSE_MEDIUM ->
            Brush.verticalGradient(listOf(Color(0xFF9EC7EB), Color(0xFF3D6BA6)))
        WtsWidgetKind.ELECTRICITY ->
            Brush.linearGradient(listOf(Color(0xFFFFF8EE), Color(0xFFFFF0DC)))
        WtsWidgetKind.SHOWER_SMALL, WtsWidgetKind.SHOWER_MEDIUM ->
            Brush.linearGradient(listOf(Color(0xFFF3F7FF), Color(0xFFE7EFFC)))
        WtsWidgetKind.PDD_PARCEL ->
            Brush.linearGradient(listOf(Color(0xFFFFF8F6), Color.White))
    }
    val headline = when (kind) {
        WtsWidgetKind.COURSE_SMALL, WtsWidgetKind.COURSE_MEDIUM -> "计算机科学"
        WtsWidgetKind.ELECTRICITY -> "56.44 度"
        WtsWidgetKind.SHOWER_SMALL, WtsWidgetKind.SHOWER_MEDIUM -> "¥ 1.80"
        WtsWidgetKind.PDD_PARCEL -> "身份码 · 快递"
    }
    val subtitle = when (kind) {
        WtsWidgetKind.COURSE_SMALL -> "1-2 节 · 东 101"
        WtsWidgetKind.COURSE_MEDIUM -> "第 1/20 周"
        WtsWidgetKind.ELECTRICITY -> "宿舍 1-101"
        WtsWidgetKind.SHOWER_SMALL, WtsWidgetKind.SHOWER_MEDIUM -> "101 房 · 空闲"
        WtsWidgetKind.PDD_PARCEL -> "一键跳转拼多多取件"
    }

    Box(
        modifier = Modifier
            .width(if (kind.isWide) 276.dp else 148.dp)
            .height(148.dp)
            .shadow(8.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(bgBrush)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = kind.displayName,
                color = textColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = headline,
                    color = textColor,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2
                )
                Text(
                    text = subtitle,
                    color = textColor.copy(alpha = 0.78f),
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

/**
 * 首次小组件引导半屏抽屉：
 * 满足四项激活条件之一且桌面上未添加任何小组件时，在下次打开 App 弹出。
 * 预览卡一律采用脱敏占位数据（1-101 / 101 房 / 计算机科学），绝不包含隐私信息。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetGuideBottomSheet(
    onDismiss: () -> Unit,
    onGoAdd: () -> Unit,
    onNeverRemind: () -> Unit
) {
    val colors = LocalWtsColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.cardBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = "小组件或许能让你的生活更方便！",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = colors.primaryText,
                textAlign = TextAlign.Center
            )

            // 三个脱敏占位预览卡片：宿舍电费 / 今日课表(小) / 洗刷刷(小)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GuideElectricityCard(
                    modifier = Modifier
                        .offset(x = 8.dp, y = 6.dp)
                        .rotate(-4f)
                )
                GuideCourseCard(
                    modifier = Modifier.zIndex(1f)
                )
                GuideShowerCard(
                    modifier = Modifier
                        .offset(x = (-8).dp, y = 6.dp)
                        .rotate(4f)
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = onGoAdd,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentBlue)
                ) {
                    Text(
                        text = "去添加",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }

                TextButton(
                    onClick = onNeverRemind,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "不再提示",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.secondaryText
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideElectricityCard(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .size(104.dp)
            .shadow(8.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFFFFBF2), Color(0xFFFFF0DC))))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text("⚡ 宿舍电费", fontSize = 8.5.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1C1C1E), maxLines = 1)
            Text("宿舍 1-101", fontSize = 7.5.sp, lineHeight = 10.sp, color = Color(0xFF6E6E73), maxLines = 1)
        }
        Text(
            text = "56.44 度",
            fontSize = 14.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1C1C1E),
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("-0.82度", fontSize = 7.sp, lineHeight = 9.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFF58220), maxLines = 1)
            Text("12/15", fontSize = 7.sp, lineHeight = 9.sp, color = Color(0xFF6E6E73), maxLines = 1)
        }
    }
}

@Composable
private fun GuideCourseCard(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .size(114.dp)
            .shadow(12.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF9EC7EB), Color(0xFF709ED6), Color(0xFF295285))
                )
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("12月15日 周二", fontSize = 8.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.28f))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text("明天", fontSize = 6.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("1-2 节", fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.8f))
            Text(
                "计算机科学",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text("东 101", fontSize = 8.sp, color = Color.White.copy(alpha = 0.8f), maxLines = 1)
        }
        Text("还有 2 堂课", fontSize = 7.5.sp, color = Color.White.copy(alpha = 0.7f))
    }
}

@Composable
private fun GuideShowerCard(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .size(104.dp)
            .shadow(8.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFF6F9FF), Color(0xFFEAF1FC))))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("● 101 房", fontSize = 8.sp, lineHeight = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1C1C1E), maxLines = 1)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0x2222C55E))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text("空闲", fontSize = 6.sp, lineHeight = 8.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF22C55E))
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(7.dp))
                .background(Color(0x0D000000))
                .padding(horizontal = 6.dp, vertical = 3.dp)
        ) {
            Text("上次消费", fontSize = 6.sp, lineHeight = 8.sp, color = Color(0xFF6E6E73), maxLines = 1)
            Text("¥ 1.80", fontSize = 11.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1C1C1E), maxLines = 1)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(Color(0xFF1F6AF2)),
            contentAlignment = Alignment.Center
        ) {
            Text("开阀", fontSize = 7.5.sp, lineHeight = 10.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
        }
    }
}
