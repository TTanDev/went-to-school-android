package com.ttandev.wenttoschool.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shower
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Icon
import com.ttandev.wenttoschool.ui.theme.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ttandev.wenttoschool.shower.ShowerStore
import com.ttandev.wenttoschool.shower.ShowerUiState
import com.ttandev.wenttoschool.ui.theme.GlassPillBadge
import com.ttandev.wenttoschool.ui.theme.InsetGroupedSection
import com.ttandev.wenttoschool.ui.theme.IosGlassTopBar
import com.ttandev.wenttoschool.ui.theme.LiquidGlassPill
import com.ttandev.wenttoschool.ui.theme.LocalWtsColors
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.shape.MochiRoundedRectangle

@Composable
fun ShowerDevicesScreen(
    store: ShowerStore,
    state: ShowerUiState,
    onBack: () -> Unit,
    onShowToast: (String) -> Unit = {}
) {
    val colors = LocalWtsColors.current
    val scope = rememberCoroutineScope()
    val isScanning by store.ble.isScanning.collectAsState()
    val discovered by store.ble.discovered.collectAsState()
    var showAddMacDialog by remember { mutableStateOf(false) }
    var macInput by remember { mutableStateOf("") }
    var lookupError by remember { mutableStateOf<String?>(null) }
    var selectedDevice by remember { mutableStateOf<com.ttandev.wenttoschool.shower.DeviceInfo?>(null) }
    var userRequestedScan by remember { mutableStateOf(false) }

    val blePermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.all { it }) {
            store.ble.startScan()
            if (userRequestedScan) {
                userRequestedScan = false
                onShowToast("已重新扫描附近设备")
            }
        } else {
            userRequestedScan = false
        }
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(blePermissions)
    }
    DisposableEffect(Unit) {
        onDispose { store.ble.stopScan() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(
            title = "使用设备",
            onBack = onBack,
            trailing = {
                LiquidGlassPill(onClick = { showAddMacDialog = true }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = "添加设备", tint = colors.primaryText, modifier = Modifier.size(20.dp))
                }
                LiquidGlassPill(
                    onClick = {
                        userRequestedScan = true
                        permissionLauncher.launch(blePermissions)
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "重新扫描", tint = colors.accentBlue, modifier = Modifier.size(20.dp))
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (state.favoriteDevices.isNotEmpty()) {
                item {
                    InsetGroupedSection(title = "收藏设备") {
                        state.favoriteDevices.forEachIndexed { idx, device ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedDevice = device }
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Star, contentDescription = null, tint = colors.accentOrange, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(device.displayName, color = colors.primaryText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                                    Text(
                                        text = if (device.needsBluetoothControl) "蓝牙直连 · ${device.connectMac}" else "云端 / 蓝牙 · ${device.connectMac}",
                                        color = colors.secondaryText,
                                        fontSize = 12.sp
                                    )
                                }
                                MochiIconButton(
                                    onClick = { store.removeFavorite(device) },
                                    style = MochiButtonStyle.Text,
                                    colors = MochiButtonDefaults.colors(MochiButtonStyle.Text)
                                        .copy(content = colors.secondaryText),
                                    size = 40.dp
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "取消收藏", tint = colors.secondaryText)
                                }
                            }
                            if (idx < state.favoriteDevices.lastIndex) {
                                Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(colors.separator))
                            }
                        }
                    }
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp, top = 4.dp)) {
                    Text("附近设备", color = colors.secondaryText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(8.dp))
                    if (isScanning) {
                        MochiActivityIndicator(size = 14.dp, color = colors.accentBlue)
                    }
                }
            }

            if (discovered.isEmpty()) {
                item {
                    MochiSurface(shape = MochiRoundedRectangle(24.dp), color = colors.cardBackground, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.BluetoothSearching, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(36.dp))
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (isScanning) "正在扫描附近水表…" else "暂未发现附近蓝牙水表",
                                color = colors.primaryText,
                                fontSize = 15.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text("请靠近热水器或点击右上角输入设备 MAC / 二维码内容", color = colors.secondaryText, fontSize = 12.sp)
                        }
                    }
                }
            } else {
                items(discovered, key = { it.snCode }) { dev ->
                    val resolved = state.resolvedBleDevices[dev.snCode.uppercase()]
                    val title = resolved?.displayName ?: "正在识别设备…"
                    val sub = if (resolved != null) {
                        val channelLabel = if (resolved.needsBluetoothControl) "蓝牙表" else "4G / 蓝牙"
                        "$channelLabel · 信号 ${dev.rssi} dBm"
                    } else {
                        "SN: ${dev.snCode} · 信号 ${dev.rssi} dBm"
                    }

                    val isFav = resolved != null && state.favoriteDevices.any { it.connectMac == resolved.connectMac }

                    MochiSurface(
                        shape = MochiRoundedRectangle(20.dp),
                        color = colors.cardBackground,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (resolved != null) {
                                    selectedDevice = resolved
                                } else {
                                    scope.launch {
                                        store.lookupAndAddDevice(dev.snCode)
                                            .onSuccess { info -> selectedDevice = info }
                                            .onFailure { lookupError = it.message }
                                    }
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Shower, contentDescription = null, tint = colors.accentBlue)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(title, color = colors.primaryText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                Text(sub, color = colors.secondaryText, fontSize = 12.sp)
                            }
                            if (isFav) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = "已收藏",
                                    tint = colors.accentOrange,
                                    modifier = Modifier.padding(end = 8.dp).size(18.dp)
                                )
                            }
                            GlassPillBadge("操作", colors.accentBlue)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(100.dp)) }
        }
    }

    if (showAddMacDialog) {
        MochiDialog(
            visible = true,
            onDismissRequest = { showAddMacDialog = false },
            title = "通过 MAC / 二维码添加设备",
            dismissOnOutsideTap = true,
            actions = persistentListOf(
                MochiDialogAction(
                    label = "查询并添加",
                    role = MochiDialogActionRole.Primary,
                    onClick = {
                        val input = macInput
                        showAddMacDialog = false
                        macInput = ""
                        scope.launch {
                            store.lookupAndAddDevice(input).onFailure { lookupError = it.message }
                        }
                    }
                ),
                MochiDialogAction(label = "取消", role = MochiDialogActionRole.Cancel)
            )
        ) {
            MochiTextField(
                value = macInput,
                onValueChange = { macInput = it },
                placeholder = "输入 12 位 MAC 或设备二维码链接",
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    // 点击设备后先弹出操作弹窗：开始用水 / 加入或移出收藏 / 取消
    selectedDevice?.let { device ->
        val isFav = state.favoriteDevices.any { it.connectMac == device.connectMac }
        MochiDialog(
            visible = true,
            onDismissRequest = { selectedDevice = null },
            title = device.displayName,
            dismissOnOutsideTap = true,
            actions = persistentListOf(
                MochiDialogAction(label = "取消", role = MochiDialogActionRole.Cancel)
            )
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (device.needsBluetoothControl) "通道：蓝牙直连" else "通道：云端 4G / 蓝牙备用",
                    color = colors.secondaryText,
                    fontSize = 13.sp
                )
                Text("设备 MAC：${device.connectMac}", color = colors.secondaryText, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                MochiButton(
                    onClick = {
                        val target = device
                        selectedDevice = null
                        scope.launch { store.startDevice(target) }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("开始用水", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                MochiButton(
                    onClick = {
                        store.toggleFavorite(device)
                    },
                    style = MochiButtonStyle.Tonal,
                    colors = MochiButtonDefaults.colors(MochiButtonStyle.Tonal).copy(
                        container = colors.accentOrange.copy(alpha = 0.14f),
                        content = colors.accentOrange
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = if (isFav) Icons.Rounded.StarOutline else Icons.Rounded.Star,
                        contentDescription = null,
                        tint = colors.accentOrange,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isFav) "移出收藏" else "加入收藏",
                        color = colors.accentOrange,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    lookupError?.let { msg ->
        MochiDialog(
            visible = true,
            onDismissRequest = { lookupError = null },
            title = "提示",
            message = msg,
            dismissOnOutsideTap = true,
            actions = persistentListOf(
                MochiDialogAction(
                    label = "确定",
                    role = MochiDialogActionRole.Primary,
                    onClick = { lookupError = null }
                )
            )
        )
    }
}

@Composable
fun ShowerBillsScreen(
    store: ShowerStore,
    state: ShowerUiState,
    onBack: () -> Unit,
    onShowToast: (String) -> Unit = {}
) {
    val colors = LocalWtsColors.current
    val scope = rememberCoroutineScope()
    var inspectedBill by remember { mutableStateOf<com.ttandev.wenttoschool.shower.BillDTO?>(null) }
    var refreshToastPending by remember { mutableStateOf(false) }

    LaunchedEffect(state.isRefreshing) {
        if (!state.isRefreshing && refreshToastPending) {
            refreshToastPending = false
            onShowToast("账单已刷新")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(
            title = "消费账单",
            onBack = onBack,
            trailing = {
                LiquidGlassPill(
                    onClick = {
                        refreshToastPending = true
                        scope.launch { store.refreshAll() }
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = colors.accentBlue, modifier = Modifier.size(20.dp))
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.unpaidBills.isNotEmpty()) {
                item {
                    InsetGroupedSection(title = "待补扣账单") {
                        state.unpaidBills.forEach { bill ->
                            val date = bill.consumeDate.orEmpty()
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bill.displayNamePart.ifEmpty { "待支付账单" }, color = colors.primaryText, fontWeight = FontWeight.Medium)
                                    Text(date, color = colors.secondaryText, fontSize = 12.sp)
                                }
                                Text(
                                    text = bill.yuan?.let { "¥%.2f".format(it) } ?: "--",
                                    color = colors.accentOrange,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(end = 10.dp)
                                )
                                MochiButton(
                                    onClick = { scope.launch { store.deductUnpaid(date) } },
                                    enabled = state.deductingDate == null && date.isNotEmpty(),
                                    minHeight = 36.dp,
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp)
                                ) {
                                    Text(if (state.deductingDate == date) "处理中" else "补扣")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text("近 3 个月消费记录（${state.bills.size} 笔）", color = colors.secondaryText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 12.dp))
            }

            if (state.bills.isEmpty()) {
                item {
                    MochiSurface(shape = MochiRoundedRectangle(24.dp), color = colors.cardBackground, modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            Text("暂无消费记录", color = colors.secondaryText)
                        }
                    }
                }
            } else {
                items(state.bills, key = { it.id }) { bill ->
                    MochiSurface(
                        shape = MochiRoundedRectangle(18.dp),
                        color = colors.cardBackground,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { inspectedBill = bill }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bill.displayNamePart.ifEmpty { bill.deviceTypeLabel }, color = colors.primaryText, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                Text("${bill.deviceTypeLabel} · ${bill.effectiveDate}", color = colors.secondaryText, fontSize = 12.sp)
                            }
                            Text(
                                text = bill.yuan?.let { "-¥%.2f".format(it) } ?: "--",
                                color = colors.primaryText,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(100.dp)) }
        }
    }

    inspectedBill?.let { bill ->
        val dur = com.ttandev.wenttoschool.shower.ChargeEstimator.validDurationSeconds(bill)
        val durText = dur?.let { sec ->
            val m = sec / 60
            val s = sec % 60
            if (m > 0) "${m}分${s}秒" else "${s}秒"
        }
        MochiDialog(
            visible = true,
            onDismissRequest = { inspectedBill = null },
            title = bill.displayNamePart.ifEmpty { bill.deviceTypeLabel },
            dismissOnOutsideTap = true,
            actions = persistentListOf(
                MochiDialogAction(label = "关闭", role = MochiDialogActionRole.Cancel, onClick = { inspectedBill = null })
            ),
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("消费金额：${bill.yuan?.let { "¥%.2f".format(it) } ?: "--"}", fontWeight = FontWeight.SemiBold, color = colors.accentBlue)
                    Text("设备类型：${bill.deviceTypeLabel}")
                    if (bill.effectiveDate.isNotEmpty()) Text("开始时间：${bill.effectiveDate}")
                    if (!bill.uploadDate.isNullOrBlank()) Text("结算时间：${bill.uploadDate.replace("T", " ")}")
                    if (durText != null) Text("用水时长：$durText")
                    if (!bill.preDeductMoney.isNullOrBlank()) Text("预扣金额：¥${bill.preDeductMoney}")
                    val orderId = bill.orderNo?.takeIf { it.isNotBlank() } ?: bill.orderId
                    if (!orderId.isNullOrBlank()) Text("订单编号：$orderId")
                    if (!bill.deviceSnCode.isNullOrBlank()) Text("设备编码：${bill.deviceSnCode}")
                }
            }
        )
    }
}

@Composable
fun ActiveShowerScreen(
    state: ShowerUiState,
    onStop: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalWtsColors.current
    val order = state.activeOrder
    if (order == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    var elapsed by remember(order.startedAtMillis) { mutableIntStateOf(order.elapsedSeconds()) }
    LaunchedEffect(order.startedAtMillis) {
        while (true) {
            elapsed = order.elapsedSeconds()
            delay(1000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground)
    ) {
        IosGlassTopBar(title = "正在用水", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(order.device.displayName, color = colors.primaryText, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            GlassPillBadge(if (order.channel.name == "BLE") "蓝牙直连通道" else "云端 4G 通道", colors.accentBlue)
            Spacer(Modifier.height(36.dp))
            Text(
                text = "%02d:%02d".format(elapsed / 60, elapsed % 60),
                color = colors.accentBlue,
                fontSize = 56.sp,
                fontWeight = FontWeight.Bold
            )
            val estRate = remember(state.bills) { com.ttandev.wenttoschool.shower.ChargeEstimator.estimate(state.bills) }
            estRate?.let { rate ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "预估扣费 ${com.ttandev.wenttoschool.shower.ChargeEstimator.liveFeeText(elapsed, rate.perSecond)}（¥%.2f/min）".format(rate.perMinute),
                    color = colors.primaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            order.preDeductMoney?.let {
                Spacer(Modifier.height(8.dp))
                Text("预扣金额：¥%.2f".format(it), color = colors.secondaryText, fontSize = 14.sp)
            }
            Spacer(Modifier.height(48.dp))
            MochiButton(
                onClick = onStop,
                enabled = !state.isStopping,
                style = MochiButtonStyle.Filled,
                colors = MochiButtonDefaults.colors(MochiButtonStyle.Filled)
                    .copy(container = colors.accentRed, content = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.StopCircle, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(8.dp))
                Text(if (state.isStopping) "正在关阀结算…" else "结束用水", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
        }
    }
}
