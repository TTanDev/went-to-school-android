package com.ttandev.wenttoschool.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ttandev.wenttoschool.academic.AcademicStore
import com.ttandev.wenttoschool.academic.AcademicUiState
import com.ttandev.wenttoschool.academic.EmptyClassroomRoom
import com.ttandev.wenttoschool.academic.EmptyClassroomRoomNameParser
import com.ttandev.wenttoschool.academic.EmptyClassroomRoomOption
import com.ttandev.wenttoschool.academic.JwxtDropOption
import com.ttandev.wenttoschool.ui.theme.GlassOptionOverlay
import com.ttandev.wenttoschool.ui.theme.InsetGroupedRow
import com.ttandev.wenttoschool.ui.theme.InsetGroupedSection
import com.ttandev.wenttoschool.ui.theme.IosGlassTopBar
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors
import com.ttandev.wenttoschool.ui.theme.Text
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiHorizontalDivider
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.Text as MochiText
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.shape.MochiRoundedRectangle
import java.time.LocalDate
import kotlin.math.abs

private enum class EmptyClassroomPickerField {
    CAMPUS,
    BUILDING
}

private fun nearestEmptyClassroomWeek(weeks: List<Int>, current: Int): Int {
    if (weeks.isEmpty()) return 1
    if (weeks.contains(current)) return current
    return weeks.minByOrNull { abs(it - current) } ?: weeks.first()
}

@Composable
fun EmptyClassroomScreen(
    store: AcademicStore,
    state: AcademicUiState,
    onOpenLogin: () -> Unit,
    onShowToast: (String) -> Unit,
    onBack: () -> Unit,
    bottomBarPadding: PaddingValues
) {
    val colors = LocalWtsColors.current
    val scope = rememberCoroutineScope()
    val localBackdrop = rememberMochiBackdrop()

    var terms by remember { mutableStateOf<List<JwxtDropOption>>(emptyList()) }
    var campuses by remember { mutableStateOf<List<JwxtDropOption>>(emptyList()) }
    var buildings by remember { mutableStateOf<List<JwxtDropOption>>(emptyList()) }
    var rooms by remember { mutableStateOf<List<EmptyClassroomRoomOption>>(emptyList()) }
    var selectedTermCode by remember { mutableStateOf<String?>(null) }
    var selectedCampusCode by remember { mutableStateOf<String?>(null) }
    var selectedBuildingCode by remember { mutableStateOf<String?>(null) }
    var selectedRoomCode by remember { mutableStateOf<String?>(null) }
    var loadingOptions by remember { mutableStateOf(false) }
    var querying by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<EmptyClassroomRoom?>(null) }
    var selectedWeek by remember { mutableIntStateOf(1) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var pickerField by remember { mutableStateOf<EmptyClassroomPickerField?>(null) }
    var rootBounds by remember { mutableStateOf(Rect.Zero) }
    var campusAnchor by remember { mutableStateOf<Rect?>(null) }
    var buildingAnchor by remember { mutableStateOf<Rect?>(null) }
    var weekMenuExpanded by remember { mutableStateOf(false) }
    var weekAnchor by remember { mutableStateOf<Rect?>(null) }
    var weekMenuHeight by remember { mutableIntStateOf(0) }

    val currentWeek = state.timetable?.let { timetable ->
        runCatching {
            timetable.weekOf(LocalDate.now()).coerceIn(1, timetable.totalWeeks)
        }.getOrNull()
    } ?: 1

    suspend fun performQuery(room: EmptyClassroomRoomOption) {
        val term = terms.firstOrNull { it.code == selectedTermCode } ?: return
        val campus = campuses.firstOrNull { it.code == selectedCampusCode } ?: return
        val building = buildings.firstOrNull { it.code == selectedBuildingCode } ?: return
        val requestedCode = room.code
        querying = true
        errorMessage = null
        weekMenuExpanded = false
        val res = store.fetchEmptyClassroomSchedule(
            termCode = term.code,
            campusCode = campus.code,
            buildingCode = building.code,
            roomCode = room.code
        )
        if (selectedRoomCode != requestedCode) {
            querying = false
            return
        }
        res.onSuccess { data ->
            result = data
            selectedWeek = nearestEmptyClassroomWeek(data.weeks.map { it.week }, currentWeek)
        }.onFailure {
            result = null
            onShowToast(it.message ?: "查询失败")
        }
        querying = false
    }

    suspend fun loadCampusChildren(campusCode: String) {
        buildings = emptyList()
        rooms = emptyList()
        selectedBuildingCode = null
        selectedRoomCode = null
        result = null
        val bRes = store.fetchEmptyClassroomBuildings(campusCode)
        if (bRes.isFailure) {
            errorMessage = bRes.exceptionOrNull()?.message ?: "获取楼房列表失败"
            return
        }
        buildings = bRes.getOrDefault(emptyList())
    }

    suspend fun loadInitial() {
        if (!state.isLoggedIn) {
            terms = emptyList()
            campuses = emptyList()
            buildings = emptyList()
            rooms = emptyList()
            selectedTermCode = null
            selectedCampusCode = null
            selectedBuildingCode = null
            selectedRoomCode = null
            result = null
            errorMessage = null
            loadingOptions = false
            querying = false
            return
        }
        loadingOptions = true
        querying = false
        errorMessage = null
        result = null
        val termRes = store.fetchEmptyClassroomTerms()
        val campusRes = store.fetchEmptyClassroomCampuses()
        val termList = termRes.getOrNull()
        val campusList = campusRes.getOrNull()
        if (termList == null || campusList == null) {
            errorMessage = termList?.let { null }
                ?: (termRes.exceptionOrNull()?.message ?: "获取学期失败")
            if (errorMessage == null) {
                errorMessage = campusRes.exceptionOrNull()?.message ?: "获取校区失败"
            }
            loadingOptions = false
            return
        }
        terms = termList
        campuses = campusList
        selectedTermCode = termList.firstOrNull()?.code
        selectedCampusCode = campusList.firstOrNull()?.code
        selectedBuildingCode = null
        selectedRoomCode = null
        val firstCampus = campusList.firstOrNull()
        if (firstCampus != null) {
            loadCampusChildren(firstCampus.code)
        } else {
            buildings = emptyList()
            rooms = emptyList()
        }
        loadingOptions = false
    }

    LaunchedEffect(state.isLoggedIn, state.savedUsername) {
        loadInitial()
    }

    val selectedTerm = terms.firstOrNull { it.code == selectedTermCode }
    val selectedCampus = campuses.firstOrNull { it.code == selectedCampusCode }
    val selectedBuilding = buildings.firstOrNull { it.code == selectedBuildingCode }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
            .onGloballyPositioned { rootBounds = it.boundsInRoot() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .mochiBackdropSource(localBackdrop)
        ) {
            IosGlassTopBar(title = "查空教室", onBack = onBack)

            when {
                !state.isLoggedIn -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = colors.accentGreen,
                                modifier = Modifier.size(52.dp)
                            )
                            Text("尚未登录教务账号", color = colors.primaryText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                            Text("登录后可查询指定教室的空闲周次与节次", color = colors.secondaryText, fontSize = 14.sp, textAlign = TextAlign.Center)
                            MochiButton(onClick = onOpenLogin) {
                                MochiText("登录教务账号")
                            }
                        }
                    }
                }
                loadingOptions -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            MochiActivityIndicator(size = 26.dp, color = colors.accentBlue)
                            Text("正在加载校区与教室信息…", color = colors.secondaryText, fontSize = 14.sp)
                        }
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp)
                            .padding(bottom = bottomBarPadding.calculateBottomPadding() + 24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        errorMessage?.let { message ->
                            InsetGroupedSection {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(message, color = colors.accentOrange, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                }
                            }
                        }

                        InsetGroupedSection(title = "查询条件") {
                            Box(modifier = Modifier.onGloballyPositioned { campusAnchor = it.boundsInRoot() }) {
                                InsetGroupedRow(
                                    title = "校区",
                                    value = selectedCampus?.name ?: "请选择",
                                    showChevron = true,
                                    showDivider = true,
                                    onClick = { pickerField = EmptyClassroomPickerField.CAMPUS }
                                )
                            }
                            Box(modifier = Modifier.onGloballyPositioned { buildingAnchor = it.boundsInRoot() }) {
                                InsetGroupedRow(
                                    title = "楼房",
                                    value = selectedBuilding?.name ?: "请选择楼房",
                                    showChevron = true,
                                    showDivider = false,
                                    onClick = { pickerField = EmptyClassroomPickerField.BUILDING }
                                )
                            }
                        }

                        selectedTerm?.name?.let { termName ->
                            Text(
                                text = "当前查询学期：$termName",
                                color = colors.secondaryText,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }

                        InsetGroupedSection(title = "选择教室") {
                            if (rooms.isEmpty()) {
                                Text(
                                    text = if (selectedBuildingCode.isNullOrEmpty()) "请选择楼房" else "该楼房暂无教室",
                                    color = colors.secondaryText,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(16.dp)
                                )
                            } else {
                                val groups = remember(rooms) {
                                    rooms.groupBy { it.floor }.toList().sortedByDescending { it.first }
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    groups.forEachIndexed { index, (_, floorRooms) ->
                                        if (index > 0) {
                                            MochiHorizontalDivider(
                                                color = colors.separator,
                                                thickness = 0.5.dp
                                            )
                                        }
                                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                            val spacing = 8.dp
                                            val minCell = 96.dp
                                            val columns = ((maxWidth + spacing) / (minCell + spacing))
                                                .toInt()
                                                .coerceAtLeast(1)
                                            val cellWidth = (maxWidth - spacing * (columns - 1)) / columns.toFloat()
                                            val rowChunks = floorRooms.chunked(columns).reversed()
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                rowChunks.forEach { rowRooms ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        rowRooms.forEach { option ->
                                                            val selected = option.code == selectedRoomCode
                                                            Column(
                                                                modifier = Modifier
                                                                    .width(cellWidth)
                                                                    .height(56.dp)
                                                                    .clip(RoundedCornerShape(10.dp))
                                                                    .background(
                                                                        if (selected) colors.accentBlue
                                                                        else if (colors.isDark) Color(0x24FFFFFF)
                                                                        else Color(0x12000000)
                                                                    )
                                                                    .clickable {
                                                                        if (!(selected && result != null)) {
                                                                            selectedRoomCode = option.code
                                                                            errorMessage = null
                                                                            weekMenuExpanded = false
                                                                            scope.launch { performQuery(option) }
                                                                        }
                                                                    }
                                                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                                verticalArrangement = Arrangement.Center
                                                            ) {
                                                                Text(
                                                                    text = option.roomNumber,
                                                                    color = if (selected) Color.White else colors.primaryText,
                                                                    fontSize = 15.sp,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    textAlign = TextAlign.Center,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                if (option.roomName.isNotEmpty() && option.roomName != option.roomNumber) {
                                                                    Text(
                                                                        text = option.roomName,
                                                                        color = if (selected) Color.White.copy(alpha = 0.9f) else colors.secondaryText,
                                                                        fontSize = 11.sp,
                                                                        textAlign = TextAlign.Center,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        repeat(columns - rowRooms.size) {
                                                            Spacer(Modifier.width(cellWidth))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        InsetGroupedSection(title = "查询结果") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val currentResult = result
                                if (currentResult != null) {
                                    if (querying) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            MochiActivityIndicator(size = 16.dp, color = colors.accentBlue)
                                            Text("正在更新…", color = colors.secondaryText, fontSize = 12.sp)
                                        }
                                    }
                                    EmptyClassroomResultContent(
                                        room = currentResult,
                                        selectedWeek = selectedWeek,
                                        currentWeek = currentWeek,
                                        onSelectWeek = { selectedWeek = it },
                                        weekMenuExpanded = weekMenuExpanded,
                                        onToggleWeekMenu = { weekMenuExpanded = !weekMenuExpanded },
                                        onWeekRowPositioned = { weekAnchor = it },
                                        modifier = Modifier.alpha(if (querying) 0.45f else 1f)
                                    )
                                } else if (querying) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MochiActivityIndicator(size = 20.dp, color = colors.accentBlue)
                                        Spacer(Modifier.width(8.dp))
                                        Text("正在查询空闲节次…", color = colors.secondaryText, fontSize = 13.sp)
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("点击上方教室查看空闲节次", color = colors.secondaryText, fontSize = 14.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        val currentResult = result
        if (weekMenuExpanded && currentResult != null && weekAnchor != null) {
            val anchor = weekAnchor!!
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { weekMenuExpanded = false }
            )
            val density = LocalDensity.current
            val maxWeek = currentResult.weeks.maxOfOrNull { it.week } ?: selectedWeek
            val bubbleWidthPx = with(density) { 276.dp.roundToPx() }
            val gapPx = with(density) { 8.dp.roundToPx() }
            val marginPx = with(density) { 16.dp.roundToPx() }
            val estimatedHeightPx = with(density) {
                val rows = ((maxWeek + 4) / 5).coerceAtLeast(1)
                (rows * 46 + 24).dp.roundToPx()
            }
            Box(
                modifier = Modifier
                    .width(276.dp)
                    .offset {
                        val h = if (weekMenuHeight > 0) weekMenuHeight else estimatedHeightPx
                        val anchorRight = (anchor.right - rootBounds.left).toInt()
                        val anchorTop = (anchor.top - rootBounds.top).toInt()
                        val anchorBottom = (anchor.bottom - rootBounds.top).toInt()
                        val containerWidth = rootBounds.width.toInt()
                        val containerHeight = rootBounds.height.toInt()
                        val x = (anchorRight - bubbleWidthPx)
                            .coerceAtMost((containerWidth - bubbleWidthPx - marginPx).coerceAtLeast(marginPx))
                            .coerceAtLeast(marginPx)
                        val below = anchorBottom + gapPx
                        val bottomLimit = containerHeight - with(density) { 100.dp.roundToPx() }
                        val rawY = if (below + h <= bottomLimit) below else anchorTop - h - gapPx
                        val maxY = (containerHeight - h - marginPx).coerceAtLeast(marginPx)
                        IntOffset(x, rawY.coerceIn(marginPx, maxY))
                    }
                    .shadow(14.dp, RoundedCornerShape(22.dp), clip = false)
                    .border(
                        1.dp,
                        if (colors.isDark) Color(0x40FFFFFF) else Color(0x1F000000),
                        RoundedCornerShape(22.dp)
                    )
                    .onSizeChanged { weekMenuHeight = it.height }
            ) {
                MochiSurface(
                    shape = MochiRoundedRectangle(22.dp),
                    color = if (colors.isDark) Color(0xF71E1E22) else Color(0xFCFFFFFF),
                    modifier = Modifier.fillMaxWidth()
                ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (1..maxWeek).chunked(5).forEach { rowWeeks ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowWeeks.forEach { week ->
                                val isSelected = week == selectedWeek
                                val isCurrent = week == currentWeek
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                isSelected -> colors.accentBlue
                                                isCurrent -> colors.accentBlue.copy(alpha = 0.14f)
                                                colors.isDark -> Color(0x24FFFFFF)
                                                else -> Color(0x12000000)
                                            }
                                        )
                                        .then(
                                            if (isCurrent && !isSelected) Modifier.border(
                                                1.dp,
                                                colors.accentBlue.copy(alpha = 0.55f),
                                                RoundedCornerShape(10.dp)
                                            ) else Modifier
                                        )
                                        .clickable {
                                            selectedWeek = week
                                            weekMenuExpanded = false
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$week",
                                        color = when {
                                            isSelected -> Color.White
                                            isCurrent -> colors.accentBlue
                                            else -> colors.primaryText
                                        },
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected || isCurrent) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                            repeat(5 - rowWeeks.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
                }
            }
        }

        GlassOptionOverlay(
            expanded = pickerField == EmptyClassroomPickerField.CAMPUS,
            anchorInRoot = campusAnchor,
            rootBounds = rootBounds,
            backdrop = localBackdrop,
            options = campuses.map { it.name },
            selectedIndex = campuses.indexOfFirst { it.code == selectedCampusCode },
            onSelect = { index ->
                pickerField = null
                if (index in campuses.indices) {
                    val option = campuses[index]
                    selectedCampusCode = option.code
                    selectedBuildingCode = null
                    rooms = emptyList()
                    selectedRoomCode = null
                    result = null
                    errorMessage = null
                    weekMenuExpanded = false
                    scope.launch {
                        loadingOptions = true
                        loadCampusChildren(option.code)
                        loadingOptions = false
                    }
                }
            },
            onDismiss = { pickerField = null }
        )

        GlassOptionOverlay(
            expanded = pickerField == EmptyClassroomPickerField.BUILDING,
            anchorInRoot = buildingAnchor,
            rootBounds = rootBounds,
            backdrop = localBackdrop,
            options = listOf("请选择楼房") + buildings.map { it.name },
            selectedIndex = if (selectedBuildingCode.isNullOrEmpty()) {
                0
            } else {
                buildings.indexOfFirst { it.code == selectedBuildingCode }.let { if (it >= 0) it + 1 else 0 }
            },
            onSelect = { index ->
                pickerField = null
                if (index == 0) {
                    selectedBuildingCode = null
                    rooms = emptyList()
                    selectedRoomCode = null
                    result = null
                    errorMessage = null
                    weekMenuExpanded = false
                } else {
                    val building = buildings.getOrNull(index - 1)
                    if (building != null) {
                        selectedBuildingCode = building.code
                        rooms = emptyList()
                        selectedRoomCode = null
                        result = null
                        errorMessage = null
                        weekMenuExpanded = false
                        val campusCode = selectedCampusCode
                        scope.launch {
                            loadingOptions = true
                            if (campusCode != null) {
                                val res = store.fetchEmptyClassroomRooms(campusCode, building.code)
                                res.onSuccess { list ->
                                    rooms = EmptyClassroomRoomNameParser.parse(list)
                                    selectedRoomCode = null
                                }.onFailure {
                                    onShowToast(it.message ?: "获取教室列表失败")
                                }
                            }
                            loadingOptions = false
                        }
                    }
                }
            },
            onDismiss = { pickerField = null }
        )
    }
}

@Composable
private fun EmptyClassroomResultContent(
    room: EmptyClassroomRoom,
    selectedWeek: Int,
    currentWeek: Int,
    onSelectWeek: (Int) -> Unit,
    weekMenuExpanded: Boolean,
    onToggleWeekMenu: () -> Unit,
    onWeekRowPositioned: (Rect) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalWtsColors.current
    val maxRows = room.weeks.maxOfOrNull { it.rows.size } ?: 0
    val todayWeekday = LocalDate.now().dayOfWeek.value

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(room.roomName, color = colors.primaryText, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text("${room.roomType} · 容量 ${room.capacity}", color = colors.secondaryText, fontSize = 12.sp)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { onWeekRowPositioned(it.boundsInRoot()) }
                .clip(RoundedCornerShape(10.dp))
                .clickable { onToggleWeekMenu() }
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("周次", color = colors.primaryText, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text("第 $selectedWeek 周", color = colors.primaryText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = if (weekMenuExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = "选择周次",
                tint = colors.primaryText,
                modifier = Modifier.size(18.dp)
            )
        }

        if (maxRows > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("节次", color = colors.secondaryText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.width(36.dp))
                listOf("一", "二", "三", "四", "五", "六", "日").forEachIndexed { index, day ->
                    val isToday = selectedWeek == currentWeek && todayWeekday == index + 1
                    Text(
                        text = day,
                        color = if (isToday) colors.accentBlue else colors.secondaryText,
                        fontSize = 11.sp,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            val selectedIndex = room.weeks.indexOfFirst { it.week == selectedWeek }.coerceAtLeast(0)
            key(room.roomName, room.weeks.size, room.weeks.lastOrNull()?.week) {
                val pagerState = rememberPagerState(
                    initialPage = selectedIndex,
                    pageCount = { room.weeks.size }
                )
                LaunchedEffect(selectedWeek) {
                    val target = room.weeks.indexOfFirst { it.week == selectedWeek }
                    if (target >= 0 && pagerState.currentPage != target) {
                        pagerState.animateScrollToPage(target)
                    }
                }
                LaunchedEffect(pagerState, room.weeks) {
                    snapshotFlow { pagerState.currentPage }.collect { page ->
                        val week = room.weeks.getOrNull(page)?.week ?: return@collect
                        onSelectWeek(week)
                    }
                }
                val gridHeight = (maxRows * 32 + (maxRows - 1).coerceAtLeast(0) * 4).dp
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth().height(gridHeight)
                ) { page ->
                    val weekData = room.weeks.getOrNull(page) ?: return@HorizontalPager
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        weekData.rows.forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(row.label, color = colors.secondaryText, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.width(36.dp))
                                for (day in 0 until 7) {
                                    val occupied = row.occupiedDays.getOrElse(day) { false }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(32.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                if (occupied) Color(0xFFE5534B).copy(alpha = 0.85f)
                                                else Color(0xFF34C759).copy(alpha = 0.85f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (occupied) "占" else "空",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Text("绿色为空闲，红色为占用", color = colors.secondaryText, fontSize = 11.sp)
        }
    }
}
