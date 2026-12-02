package com.easytodo.wang.ui

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.easytodo.wang.data.AnimationMode
import com.easytodo.wang.notifications.ReminderWorker
import com.easytodo.wang.notifications.SystemNotificationPresenter
import androidx.core.content.ContextCompat
import com.easytodo.wang.ui.theme.ArchivePaper
import com.easytodo.wang.ui.theme.EasyTodoColors
import com.easytodo.wang.ui.theme.SettingsBrown
import com.easytodo.wang.ui.theme.SettingsFormRow
import com.easytodo.wang.ui.theme.SettingsInk
import com.easytodo.wang.ui.theme.SettingsMuted
import com.easytodo.wang.ui.theme.SettingsPaperButton
import com.easytodo.wang.ui.theme.SettingsSectionHeading
import kotlin.math.roundToInt

enum class SettingsSection(val title: String, val hint: String) {
    AI("AI 任务生成", ""),
    PERMISSIONS("权限", ""),
    SYNC("同步", ""),
    ABOUT("关于", ""),
}

internal data class SettingsPaperSlot(
    val x: Float,
    val y: Float,
    val rotation: Float,
    val scale: Float,
)

internal val SettingsMobileSlots = listOf(
    SettingsPaperSlot(-0.36f, 0.55f, -8f, 0.26f),
    SettingsPaperSlot(-0.12f, 0.55f, -3f, 0.26f),
    SettingsPaperSlot(0.12f, 0.55f, 3f, 0.26f),
    SettingsPaperSlot(0.36f, 0.55f, 8f, 0.26f),
)

internal val SettingsDesktopSlots = listOf(
    SettingsPaperSlot(-0.48f, 0.69f, 8f, 0.42f),
    SettingsPaperSlot(-0.16f, 0.69f, 3f, 0.42f),
    SettingsPaperSlot(0.16f, 0.69f, -3f, 0.42f),
    SettingsPaperSlot(0.48f, 0.69f, -8f, 0.42f),
)

private val ArchiveBrown = SettingsBrown
private val ArchiveBody = SettingsInk
private val ArchiveMuted = SettingsMuted

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    aiViewModel: AiSettingsViewModel,
    syncViewModel: SyncViewModel,
    onDismiss: () -> Unit,
    section: SettingsSection,
    onSectionChange: (SettingsSection) -> Unit,
    onTestNotification: () -> Unit = {},
) {
    val settings by viewModel.uiState.collectAsState()
    val aiState by aiViewModel.uiState.collectAsState()
    val armed = remember { mutableStateMapOf<String, Boolean>() }
    val focusManager = LocalFocusManager.current
    var appeared by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val versionName = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    val duration = paperMotionDuration(settings.animationMode)
    val editingModel = if (section == SettingsSection.AI) {
        aiState.config.vendors.firstNotNullOfOrNull { provider ->
            provider.models.firstOrNull { it.id == aiState.editingModelId }?.let { provider to it }
        }
    } else null
    var cascadeModel by remember { mutableStateOf(editingModel) }
    fun closeModelEditor() {
        focusManager.clearFocus()
        aiViewModel.editModel(null)
    }
    val openScale by animateFloatAsState(if (appeared) 1f else 0.93f, tween(duration), label = "settingsOpen")
    BackHandler(onBack = onDismiss)
    BackHandler(enabled = editingModel != null) { closeModelEditor() }
    androidx.compose.runtime.LaunchedEffect(Unit) { appeared = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings-overlay")
            .pointerInput(Unit) {
                awaitEachGesture {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        if (event.changes.none { it.pressed }) {
                            event.changes.forEach { if (!it.isConsumed) it.consume() }
                            break
                        }
                    }
                }
            },
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val narrow = maxWidth < 760.dp
            val paperWidth = paperWidth(narrow, maxWidth)
            val paperHeight = paperHeight(narrow, maxHeight)
            val baseScale = paperBaseScale(narrow, maxWidth, maxHeight)
            val previews = SettingsSection.entries.filter { it != section }
            val slots = if (narrow) SettingsMobileSlots else SettingsDesktopSlots
            val cascadeOpen = cascadeModel != null
            val cascadeProgress = remember { Animatable(0f) }
            LaunchedEffect(editingModel) {
                if (editingModel != null) {
                    cascadeModel = editingModel
                    if (duration > 0) cascadeProgress.animateTo(1f, tween(duration, easing = PaperMotionEasing)) else cascadeProgress.snapTo(1f)
                } else if (cascadeModel != null) {
                    if (duration > 0) cascadeProgress.animateTo(0f, tween(duration, easing = PaperMotionEasing)) else cascadeProgress.snapTo(0f)
                    cascadeModel = null
                }
            }

            SettingsSection.entries.forEachIndexed { index, current ->
                val isCenter = current == section
                val slot = slots[index]
                val pose = settingsPaperPose(
                    slot = slot,
                    narrow = narrow,
                    width = maxWidth,
                    height = maxHeight,
                    paperWidth = paperWidth,
                    paperHeight = paperHeight,
                    baseScale = baseScale,
                )
                val x by animateDpAsState(
                    if (isCenter) (if (cascadeOpen) -paperWidth * 0.06f else 0.dp) else pose.x,
                    tween(duration, easing = PaperMotionEasing),
                    label = "settingsX",
                )
                val y by animateDpAsState(if (isCenter) 0.dp else pose.y, tween(duration, easing = PaperMotionEasing), label = "settingsY")
                val rotation by animateFloatAsState(if (isCenter) 0f else slot.rotation, tween(duration, easing = PaperMotionEasing), label = "settingsRotation")
                val paperScale by animateFloatAsState(
                    if (isCenter) openScale * baseScale * (if (cascadeOpen) 0.96f else 1f) else slot.scale,
                    tween(duration, easing = PaperMotionEasing),
                    label = "settingsScale",
                )
                ArchivePaper(
                    preview = !isCenter,
                    showStamp = isCenter && current == SettingsSection.ABOUT,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset { IntOffset(x.roundToPx(), y.roundToPx()) }
                        .rotate(rotation)
                        .scale(paperScale)
                        .zIndex(if (isCenter) 30f else 10f + index)
                        .then(
                            when {
                                isCenter && cascadeOpen -> Modifier.clickable(
                                    interactionSource = remember(current) { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { aiViewModel.editModel(null) },
                                )
                                isCenter -> Modifier
                                else -> Modifier.clickable(
                                    interactionSource = remember(current) { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {
                                        closeModelEditor()
                                        onSectionChange(current)
                                    },
                                )
                            },
                        )
                        .testTag("settings-paper-${current.name}")
                        .width(paperWidth)
                        .height(paperHeight),
                ) {
                    if (isCenter) {
                        SettingsDocument(
                            section = current,
                            index = index,
                            settings = settings,
                            versionName = versionName,
                            onInstantNotifications = viewModel::setInstantNotifications,
                            onAnimationMode = viewModel::setAnimationMode,
                            onTestNotification = onTestNotification,
                            syncViewModel = syncViewModel,
                            aiViewModel = aiViewModel,
                            armed = armed,
                        )
                    } else {
                        SettingsPreviewPaper(section = current, index = index)
                    }
                }
            }

            cascadeModel?.let { (provider, model) ->
                val cascadeWidth = paperWidth * 0.88f
                val cascadeX = paperWidth * (0.95f - 0.83f * cascadeProgress.value)
                ArchivePaper(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset { IntOffset(cascadeX.roundToPx(), 0) }
                        .rotate(4f * (1f - cascadeProgress.value))
                        .scale(0.96f + 0.04f * cascadeProgress.value)
                        .alpha(cascadeProgress.value)
                        .zIndex(40f)
                        .testTag("ai-model-editor")
                        .width(cascadeWidth)
                        .height(paperHeight),
                ) {
                    SettingsAiModelDocument(provider, model, aiViewModel, armed, ::closeModelEditor)
                }
            }
        }
    }
}

@Composable
private fun SettingsDocument(
    section: SettingsSection,
    index: Int,
    settings: com.easytodo.wang.data.AppSettings,
    versionName: String,
    onInstantNotifications: (Boolean) -> Unit,
    onAnimationMode: (AnimationMode) -> Unit,
    onTestNotification: () -> Unit,
    syncViewModel: SyncViewModel,
    aiViewModel: AiSettingsViewModel,
    armed: MutableMap<String, Boolean>,
) {
    Column(modifier = Modifier.fillMaxSize().testTag("settings-document")) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                Box(
                    modifier = Modifier.background(ArchiveBrown, RoundedCornerShape(2.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text("资料 · ${settingsArchiveNumber(index)}", color = EasyTodoColors.PaperText, style = MaterialTheme.typography.labelSmall)
                }
                Text(
                    text = section.title,
                    modifier = Modifier.padding(start = 12.dp),
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Black,
                    style = MaterialTheme.typography.headlineSmall,
                    color = ArchiveBody,
                )
            }
            if (section.hint.isNotBlank()) {
                Text(section.hint, modifier = Modifier.padding(top = 7.dp), style = MaterialTheme.typography.labelMedium, color = ArchiveMuted)
            }
            Box(
                Modifier.fillMaxWidth().padding(top = 9.dp).height(2.4.dp).background(Color(0xE66F6247)),
            )
            Box(
                Modifier.fillMaxWidth().padding(top = 3.dp).height(0.8.dp).background(Color(0x8C6F6247)),
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f).testTag("settings-scroll"),
            contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
        ) {
            when (section) {
                SettingsSection.AI -> {
                    item { SettingsAiDocument(aiViewModel, armed) }
                }
                SettingsSection.PERMISSIONS -> {
                    item { SettingsSectionHeading("通知") }
                    item {
                        SettingsFormRow("即时弹出") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "应用在前台时只显示未读角标；后台才发送系统通知",
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ArchiveMuted,
                                )
                                SettingsPaperButton(if (settings.instantNotifications) "已启用" else "启用", settings.instantNotifications) {
                                    onInstantNotifications(!settings.instantNotifications)
                                }
                            }
                        }
                    }
                    item { SettingsFormRow("通知权限") { NotificationPermissionControl() } }
                    item { SettingsFormRow("精确提醒") { ExactAlarmControl() } }
                    item { SettingsFormRow("测试通知") { SettingsPaperButton("发送测试", false, onClick = onTestNotification) } }
                    item { SettingsSectionHeading("后台运行") }
                    item { SettingsFormRow("电池优化") { BatteryOptimizationControl() } }
                    item { SettingsFormRow("自启动") { AutoStartControl() } }
                    item { SettingsSectionHeading("使用说明") }
                    item { SettingsFormRow("保持提醒可用") { Text("不同手机的省电策略可能限制后台任务。若提醒延迟，请允许通知、关闭本应用电池优化，并在厂商设置中允许自启动。", style = MaterialTheme.typography.labelSmall, color = ArchiveMuted) } }
                }
                SettingsSection.SYNC -> {
                    item { SyncSettingsDocument(syncViewModel) }
                }
                SettingsSection.ABOUT -> {
                    item { SettingsSectionHeading("动画") }
                    item {
                        SettingsFormRow("纸张过渡") {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AnimationMode.entries.forEach { mode ->
                                    SettingsPaperButton(
                                        text = when (mode) {
                                            AnimationMode.OFF -> "关闭"
                                            AnimationMode.FAST -> "极速"
                                            AnimationMode.FULL -> "完全"
                                        },
                                        selected = settings.animationMode == mode,
                                        onClick = { onAnimationMode(mode) },
                                    )
                                }
                            }
                        }
                    }
                    item { SettingsSectionHeading("版本") }
                    item { SettingsFormRow("版本") { Text("v${versionName.ifBlank { "1.0" }}", color = ArchiveBody) } }
                }
            }
        }
    }
}

@Composable
private fun NotificationPermissionControl() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var granted by remember(context) { mutableStateOf(hasNotificationPermission(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        granted = allowed
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = hasNotificationPermission(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(granted) {
        if (granted) ReminderWorker.enqueueNow(context)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (granted) "系统通知已允许" else "允许应用发送系统通知"
            } else {
                "当前系统无需单独授权"
            },
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            style = MaterialTheme.typography.labelSmall,
            color = ArchiveMuted,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !granted) {
            SettingsPaperButton("获取权限", false) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        SettingsPaperButton("通知渠道设置", false) {
            openNotificationChannelSettings(context)
        }
    }
}

@Composable
private fun ExactAlarmControl() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var allowed by remember(context) { mutableStateOf(canScheduleExactAlarms(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) allowed = canScheduleExactAlarms(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(allowed) {
        if (allowed) ReminderWorker.enqueueNow(context)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = when {
                Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> "当前系统支持准时提醒"
                allowed -> "精确提醒已允许"
                else -> "未允许精确提醒时将使用系统近似时间"
            },
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            style = MaterialTheme.typography.labelSmall,
            color = ArchiveMuted,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SettingsPaperButton(if (allowed) "已允许" else "去设置", allowed, enabled = !allowed) {
                openExactAlarmSettings(context)
            }
        }
    }
}

@Composable
private fun BatteryOptimizationControl() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var ignored by remember(context) { mutableStateOf(isBatteryOptimizationIgnored(context)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) ignored = isBatteryOptimizationIgnored(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = if (ignored) "已允许后台持续运行" else "关闭省电限制，提高后台提醒可靠性",
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            style = MaterialTheme.typography.labelSmall,
            color = ArchiveMuted,
        )
        SettingsPaperButton(if (ignored) "已允许" else "去设置", ignored, enabled = !ignored) {
            startSettings(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }
}

private fun isBatteryOptimizationIgnored(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

@Composable
private fun AutoStartControl() {
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "系统没有统一的自启动状态。可打开厂商管理页，允许 easyTodo 自启动。",
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            style = MaterialTheme.typography.labelSmall,
            color = ArchiveMuted,
        )
        SettingsPaperButton("厂商设置", false) { openAutoStartSettings(context) }
    }
}

private fun openAutoStartSettings(context: Context) {
    val manufacturer = Build.MANUFACTURER.lowercase()
    val component = when (manufacturer) {
        "xiaomi", "redmi", "poco" -> "com.miui.securitycenter/com.miui.permcenter.autostart.AutoStartManagementActivity"
        "huawei", "honor" -> "com.huawei.systemmanager/com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
        "oppo" -> "com.coloros.safecenter/com.coloros.safecenter.permission.startup.StartupAppListActivity"
        "vivo", "iqoo" -> "com.vivo.permissionmanager/com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
        "samsung" -> "com.samsung.android.lool/com.samsung.android.sm.ui.battery.BatteryActivity"
        else -> null
    }
    if (component == null) {
        startSettings(context, appDetailsIntent(context))
        return
    }
    val intent = Intent().setComponent(android.content.ComponentName.unflattenFromString(component)!!)
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { startSettings(context, appDetailsIntent(context)) }
}

private fun hasNotificationPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun canScheduleExactAlarms(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

private fun openNotificationChannelSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_CHANNEL_ID, SystemNotificationPresenter.CHANNEL_IMMEDIATE)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }
    startSettings(context, intent)
}

private fun openExactAlarmSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        appDetailsIntent(context)
    }
    startSettings(context, intent)
}

private fun startSettings(context: Context, intent: Intent) {
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { runCatching { context.startActivity(appDetailsIntent(context)) } }
}

private fun appDetailsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        .setData(Uri.fromParts("package", context.packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

@Composable
private fun SettingsPreviewPaper(section: SettingsSection, index: Int) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = maxHeight * 0.22f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .background(ArchiveBrown, RoundedCornerShape(2.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "资料 · ${settingsArchiveNumber(index)}",
                    color = EasyTodoColors.PaperText,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                )
            }
            Text(
                text = section.title,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .testTag("settings-preview-title-${section.name}"),
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleLarge,
                color = EasyTodoColors.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = maxHeight * 0.78f)
                .fillMaxWidth(0.72f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            listOf(0.78f, 0.82f, 0.64f, 0.73f).forEach { width ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth(width)
                        .height(8.dp)
                        .background(ArchiveBrown.copy(alpha = 0.18f), RoundedCornerShape(4.dp)),
                )
            }
        }
    }
}

internal fun settingsArchiveNumber(index: Int): String = (index + 1).toString().padStart(2, '0')

internal data class SettingsPaperPose(val x: Dp, val y: Dp)

internal fun settingsPaperPose(
    slot: SettingsPaperSlot,
    narrow: Boolean,
    width: Dp,
    height: Dp,
    paperWidth: Dp,
    paperHeight: Dp,
    baseScale: Float = 1f,
): SettingsPaperPose {
    var x = width.value * slot.x
    var y = height.value * slot.y
    val centerWidth = paperWidth.value * baseScale
    val centerHeight = paperHeight.value * baseScale
    if (slot.y <= -0.15f) {
        y = maxOf(minOf(y, -(centerHeight / 2 + 34f)), -height.value / 2 + 30f)
    } else if (slot.y >= 0.4f) {
        y = minOf(maxOf(y, centerHeight / 2 + 34f), height.value / 2 - if (narrow) 56f else 26f)
    } else {
        x = if (x < 0f) minOf(x, -(centerWidth / 2 + 46f)) else maxOf(x, centerWidth / 2 + 46f)
    }
    return SettingsPaperPose(x.dp, y.dp)
}
