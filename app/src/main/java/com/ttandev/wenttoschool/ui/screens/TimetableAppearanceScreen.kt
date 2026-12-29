package com.ttandev.wenttoschool.ui.screens

import android.graphics.Color as AndroidColor
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ttandev.wenttoschool.academic.AcademicStore
import com.ttandev.wenttoschool.academic.AcademicUiState
import com.ttandev.wenttoschool.academic.CourseCustomization
import com.ttandev.wenttoschool.academic.isLightForCourseText
import com.ttandev.wenttoschool.ui.theme.InsetGroupedRow
import com.ttandev.wenttoschool.ui.theme.InsetGroupedSection
import com.ttandev.wenttoschool.ui.theme.IosGlassTopBar
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors
import com.ttandev.wenttoschool.ui.theme.WtsColors
import com.ttandev.wenttoschool.ui.theme.Text
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiHorizontalDivider
import ui.feice.mochi.basic.Text as MochiText

private val CoursePaletteHues = floatArrayOf(0f, 30f, 54f, 119f, 180f, 216f, 274f)
private val CoursePaletteShades = floatArrayOf(0.92f, 0.84f, 0.76f, 0.68f, 0.60f, 0.52f, 0.44f)

private fun coursePaletteColor(col: Int, row: Int): Color =
    Color.hsv(CoursePaletteHues[col], 0.82f, CoursePaletteShades[row])

@Composable
fun TimetableAppearanceScreen(
    academicStore: AcademicStore,
    state: AcademicUiState,
    onBack: () -> Unit
) {
    val colors = LocalWtsColors.current
    val scrollState = rememberScrollState()
    var selectedCourse by remember { mutableStateOf<String?>(null) }
    val timetable = state.timetable
    val courseNames = remember(timetable) {
        timetable?.slots?.map { it.name }?.distinct()?.sorted().orEmpty()
    }
    val palette = remember(timetable) { IosCoursePalette(timetable?.slots.orEmpty()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(title = "课表", onBack = onBack)

        if (timetable == null || courseNames.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(32.dp)
                ) {
                    Icon(
                        Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = colors.accentBlue,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "还没有课表",
                        color = colors.primaryText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "登录教务系统并同步课表后即可自定义课程颜色与备注。",
                        color = colors.secondaryText,
                        fontSize = 14.sp
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                InsetGroupedSection(
                    title = "课程",
                    footer = "点击课程可修改格子颜色、课名备注与教室备注；备注会同步显示在课表和桌面小组件。"
                ) {
                    courseNames.forEachIndexed { index, name ->
                        val custom = state.courseCustomizations[name]
                        val color = custom?.colorArgb?.let { Color(it) }
                            ?: palette.colorFor(name, colors.isDark)
                        InsetGroupedRow(
                            title = name,
                            subtitle = courseCustomizationSummary(custom),
                            showDivider = index < courseNames.lastIndex,
                            onClick = { selectedCourse = name },
                            leadingContent = {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .border(
                                            0.5.dp,
                                            colors.primaryText.copy(alpha = 0.12f),
                                            CircleShape
                                        )
                                )
                            }
                        )
                    }
                }
                Spacer(Modifier.height(80.dp))
            }
        }
    }

    selectedCourse?.let { name ->
        val defaultColor = palette.colorFor(name, colors.isDark)
        CourseCustomizationSheet(
            courseName = name,
            state = state,
            academicStore = academicStore,
            defaultColor = defaultColor,
            onDismiss = { selectedCourse = null }
        )
    }
}

private fun courseCustomizationSummary(custom: CourseCustomization?): String? {
    if (custom == null) return null
    val parts = buildList {
        custom.displayName?.trim()?.takeIf { it.isNotEmpty() }?.let { add("课名备注：$it") }
        val aliases = custom.normalizedRoomAliases
        if (aliases.isNotEmpty()) {
            val formatted = aliases.keys.sorted().mapNotNull { aliases[it] }.filter { it.isNotEmpty() }
            add("教室备注：${formatted.joinToString("、")}")
        } else {
            custom.roomName?.trim()?.takeIf { it.isNotEmpty() }?.let { add("教室备注：$it") }
        }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

@Composable
private fun CourseSheetSegmentedControl(
    titles: List<String>,
    selectedIndex: Int,
    colors: WtsColors,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val trackColor = colors.primaryText.copy(alpha = if (colors.isDark) 0.12f else 0.08f)
    val borderColor = colors.primaryText.copy(alpha = if (colors.isDark) 0.22f else 0.14f)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(trackColor)
            .border(0.8.dp, borderColor, RoundedCornerShape(13.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        titles.forEachIndexed { index, title ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) colors.accentBlue else Color.Transparent)
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = title,
                    color = if (selected) Color.White else colors.primaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CourseAliasFieldRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String?,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    colors: WtsColors,
    minHeight: Dp = 50.dp
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(minHeight)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.secondaryText,
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            if (label != null) {
                Text(
                    text = label,
                    color = colors.secondaryText,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
            }
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = colors.secondaryText,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = colors.primaryText,
                        fontSize = 16.sp
                    ),
                    cursorBrush = SolidColor(colors.accentBlue),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CourseCustomizationSheet(
    courseName: String,
    state: AcademicUiState,
    academicStore: AcademicStore,
    defaultColor: Color,
    onDismiss: () -> Unit
) {
    val colors = LocalWtsColors.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val keyboardController = LocalSoftwareKeyboardController.current
    val custom = state.courseCustomizations[courseName] ?: CourseCustomization()
    val slots = state.timetable?.slots?.filter { it.name == courseName }.orEmpty()
    val rooms = slots.map { it.room }.filter { it.isNotEmpty() }.distinct()
    val teachers = slots.map { it.teacher }.filter { it.isNotEmpty() }.distinct()
    val roomKeys = remember(courseName) {
        val extra = custom.normalizedRoomAliases.keys
            .filter { it.isNotEmpty() && it !in rooms }
            .sorted()
        (rooms + extra).ifEmpty { listOf("") }
    }
    val showRoomLabels = roomKeys.count { it.isNotEmpty() } > 1
    val initialRoomDrafts = remember(courseName) {
        val aliases = custom.normalizedRoomAliases
        val legacy = custom.roomName?.trim().orEmpty()
        roomKeys.associateWith { room ->
            aliases[room] ?: if (aliases.isEmpty() && legacy.isNotEmpty()) legacy else ""
        }
    }

    var selectedPage by remember(courseName) { mutableStateOf(0) }
    var pickerPage by remember(courseName) { mutableStateOf(0) }
    val useGridPalette = pickerPage == 1
    var displayName by remember(courseName) { mutableStateOf(custom.displayName.orEmpty()) }
    var roomDrafts by remember(courseName) { mutableStateOf(initialRoomDrafts) }
    var aliasesInitialized by remember(courseName) { mutableStateOf(false) }
    val latestDisplayName by rememberUpdatedState(displayName)
    val latestRoomDrafts by rememberUpdatedState(roomDrafts)

    val effectiveColor = custom.colorArgb?.let { Color(it) } ?: defaultColor
    val selectedArgb = custom.colorArgb
    var pickerColor by remember(courseName) { mutableStateOf(effectiveColor) }
    var pendingPickerColor by remember(courseName) { mutableStateOf<Color?>(null) }

    val maxSheetHeight = (screenHeightDp * 0.82f).dp.coerceAtLeast(360.dp)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(displayName, roomDrafts) {
        if (!aliasesInitialized) {
            aliasesInitialized = true
            return@LaunchedEffect
        }
        delay(220)
        academicStore.setCourseAliases(courseName, displayName, roomDrafts)
    }

    LaunchedEffect(pendingPickerColor) {
        val pending = pendingPickerColor ?: return@LaunchedEffect
        delay(140)
        academicStore.setCourseColor(courseName, pending.toArgb())
        pendingPickerColor = null
    }

    DisposableEffect(courseName) {
        onDispose {
            academicStore.setCourseAliases(courseName, latestDisplayName, latestRoomDrafts)
            pendingPickerColor?.let { academicStore.setCourseColor(courseName, it.toArgb()) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.groupedBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CourseSheetSegmentedControl(
                        titles = listOf("备注", "颜色"),
                        selectedIndex = selectedPage,
                        colors = colors,
                        onSelect = { index ->
                            selectedPage = index
                            if (index == 1) keyboardController?.hide()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    val actionTrack = colors.primaryText.copy(alpha = if (colors.isDark) 0.12f else 0.08f)
                    val actionBorder = colors.primaryText.copy(alpha = if (colors.isDark) 0.22f else 0.14f)
                    Box(
                        modifier = Modifier
                            .height(42.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(actionTrack)
                            .border(0.8.dp, actionBorder, RoundedCornerShape(11.dp))
                            .clickable { onDismiss() }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "完成",
                            color = colors.accentBlue,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (selectedPage == 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.cardBackground)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(effectiveColor)
                                    .border(0.5.dp, colors.primaryText.copy(alpha = 0.12f), CircleShape)
                            )
                            Text(
                                text = courseName,
                                color = colors.primaryText,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (rooms.isNotEmpty() || teachers.isNotEmpty()) {
                            MochiHorizontalDivider(color = colors.separator, thickness = 0.5.dp)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (rooms.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.LocationOn,
                                            contentDescription = null,
                                            tint = colors.secondaryText,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "原教室：${rooms.joinToString("、")}",
                                            color = colors.secondaryText,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                                if (teachers.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.AccountCircle,
                                            contentDescription = null,
                                            tint = colors.secondaryText,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "教师：${teachers.joinToString("、")}",
                                            color = colors.secondaryText,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "备注名",
                            color = colors.primaryText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.cardBackground)
                        ) {
                            CourseAliasFieldRow(
                                icon = Icons.Rounded.Edit,
                                label = null,
                                value = displayName,
                                onValueChange = { displayName = it },
                                placeholder = "课名备注（显示在格子与小组件）",
                                colors = colors
                            )
                            roomKeys.forEach { room ->
                                val hasLabel = showRoomLabels && room.isNotEmpty()
                                MochiHorizontalDivider(
                                    modifier = Modifier.padding(start = 42.dp),
                                    color = colors.separator,
                                    thickness = 0.5.dp
                                )
                                CourseAliasFieldRow(
                                    icon = Icons.Rounded.LocationOn,
                                    label = if (hasLabel) "原教室：$room" else null,
                                    value = roomDrafts[room].orEmpty(),
                                    onValueChange = { roomDrafts = roomDrafts + (room to it) },
                                    placeholder = if (hasLabel) {
                                        "备注名（显示在格子与小组件）"
                                    } else {
                                        "教室备注（显示在格子与小组件）"
                                    },
                                    colors = colors,
                                    minHeight = if (hasLabel) 62.dp else 50.dp
                                )
                            }
                        }
                    }

                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(effectiveColor)
                                .border(0.5.dp, colors.primaryText.copy(alpha = 0.12f), CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = courseName,
                                color = colors.primaryText,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "格子颜色",
                                color = colors.secondaryText,
                                fontSize = 12.sp
                            )
                        }
                        if (custom.colorArgb != null) {
                            Text(
                                text = "恢复默认配色",
                                color = colors.accentBlue,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        pickerColor = defaultColor
                                        academicStore.setCourseColor(courseName, null)
                                    }
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(236.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        if (useGridPalette) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (row in 0 until 7) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        for (col in 0 until 7) {
                                            val color = coursePaletteColor(col, row)
                                            val argb = color.toArgb()
                                            val selected = selectedArgb == argb
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(28.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(color)
                                                    .border(
                                                        if (selected) 2.dp else 0.dp,
                                                        if (selected) colors.primaryText else Color.Transparent,
                                                        RoundedCornerShape(8.dp)
                                                    )
                                                    .clickable {
                                                        pickerColor = color
                                                        pendingPickerColor = null
                                                        academicStore.setCourseColor(courseName, argb)
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (selected) {
                                                    Icon(
                                                        Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = if (color.isLightForCourseText()) Color(0xFF111111) else Color.White,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            HsvColorPicker(
                                color = pickerColor,
                                onColorChange = { newColor ->
                                    pickerColor = newColor
                                    pendingPickerColor = newColor
                                }
                            )
                        }
                    }

                    CourseSheetSegmentedControl(
                        titles = listOf("圆盘调色器", "格子调色器"),
                        selectedIndex = pickerPage,
                        colors = colors,
                        onSelect = { index ->
                            pickerPage = index
                            if (index == 0) {
                                pickerColor = custom.colorArgb?.let { Color(it) } ?: defaultColor
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
        }
    }
}

@Composable
private fun HsvColorPicker(
    color: Color,
    onColorChange: (Color) -> Unit
) {
    val colors = LocalWtsColors.current
    val initialHsv = remember { colorToHsv(color) }
    var hue by remember { mutableFloatStateOf(initialHsv[0] / 360f) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0f, 1f)) }
    var value by remember { mutableFloatStateOf(initialHsv[2].coerceIn(0.12f, 1f)) }
    var wheelSize by remember { mutableStateOf(IntSize.Zero) }

    fun emit() {
        onColorChange(Color.hsv(hue * 360f, saturation, value))
    }

    LaunchedEffect(color) {
        val hsv = colorToHsv(color)
        val newHue = hsv[0] / 360f
        if (kotlin.math.abs(newHue - hue) > 0.004f) hue = newHue
        val newSat = hsv[1].coerceIn(0f, 1f)
        if (kotlin.math.abs(newSat - saturation) > 0.004f) saturation = newSat
        val newValue = hsv[2].coerceIn(0.12f, 1f)
        if (kotlin.math.abs(newValue - value) > 0.004f) value = newValue
    }

    fun updateFromOffset(offset: Offset) {
        val radius = wheelSize.width.coerceAtLeast(1) / 2f
        val dx = offset.x - radius
        val dy = offset.y - radius
        val dist = kotlin.math.sqrt(dx * dx + dy * dy)
        saturation = (dist / radius).coerceIn(0f, 1f)
        var angle = kotlin.math.atan2(dy.toDouble(), dx.toDouble()).toFloat()
        if (angle < 0f) angle += (2.0 * Math.PI).toFloat()
        hue = (angle / (2.0 * Math.PI).toFloat()).coerceIn(0f, 1f)
        emit()
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(180.dp)
                .clip(CircleShape)
                .onSizeChanged { wheelSize = it }
                .pointerInput(wheelSize) {
                    detectTapGestures { updateFromOffset(it) }
                }
                .pointerInput(wheelSize) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        updateFromOffset(change.position)
                    }
                }
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                val hueColors = (0..12).map { Color.hsv(it * 30f, 1f, 1f) }
                drawCircle(
                    brush = Brush.sweepGradient(colors = hueColors, center = center),
                    radius = radius,
                    center = center
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, Color.White.copy(alpha = 0f)),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
                if (value < 0.999f) {
                    drawCircle(
                        color = Color.Black.copy(alpha = 1f - value),
                        radius = radius,
                        center = center
                    )
                }
                val angle = hue * 2f * Math.PI.toFloat()
                val markerRadius = saturation * radius
                val marker = Offset(
                    center.x + kotlin.math.cos(angle) * markerRadius,
                    center.y + kotlin.math.sin(angle) * markerRadius
                )
                val markerColor = Color.hsv(hue * 360f, saturation, value)
                drawCircle(color = markerColor, radius = 11.dp.toPx(), center = marker)
                drawCircle(
                    color = Color.White,
                    radius = 11.dp.toPx(),
                    center = marker,
                    style = Stroke(width = 3.dp.toPx())
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.18f),
                    radius = 11.dp.toPx(),
                    center = marker,
                    style = Stroke(width = 0.5.dp.toPx())
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("明度", color = colors.secondaryText, fontSize = 12.sp)
            Slider(
                value = value,
                onValueChange = { newValue ->
                    value = newValue
                    emit()
                },
                valueRange = 0.12f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = Color.hsv(hue * 360f, saturation, value),
                    activeTrackColor = Color.hsv(hue * 360f, saturation, value),
                    inactiveTrackColor = colors.separator
                ),
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.hsv(hue * 360f, saturation, value))
                    .border(0.5.dp, colors.primaryText.copy(alpha = 0.15f), CircleShape)
            )
        }
    }
}

private fun colorToHsv(color: Color): FloatArray {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(color.toArgb(), hsv)
    return hsv
}
