package com.easytodo.wang.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.easytodo.wang.data.AnimationMode
import com.easytodo.wang.ui.theme.ArchivePaper
import com.easytodo.wang.ui.theme.EasyTodoColors

private enum class SettingsSection(val title: String, val hint: String) {
    SYNC("同步与桌面组件", "本机数据与电脑端能力的边界"),
    AI("AI 任务生成", "当前版本仅保留本地任务能力"),
    SHORTCUTS("快捷键", "电脑端操作口径与安卓触控说明"),
    ABOUT("关于", "通知、动画与应用信息"),
}

private val ArchiveBrown = Color(0xFF5B4C31)
private val ArchiveBody = Color(0xFF443627)
private val ArchiveMuted = Color(0xFF786A55)

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onDismiss: () -> Unit) {
    val settings by viewModel.uiState.collectAsState()
    var section by remember { mutableStateOf(SettingsSection.ABOUT) }
    var appeared by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val versionName = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    val duration = paperMotionDuration(settings.animationMode)
    val scale by animateFloatAsState(if (appeared) 1f else 0.93f, tween(duration), label = "settingsOpen")
    BackHandler(onBack = onDismiss)
    androidx.compose.runtime.LaunchedEffect(Unit) { appeared = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            ),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val narrow = maxWidth < 760.dp
            val paperWidth = if (narrow) maxWidth - 12.dp else minOf(620.dp, maxWidth - 48.dp)
            val paperHeight = minOf(maxHeight - 112.dp, 680.dp)
            val previews = SettingsSection.entries.filter { it != section }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = 48.dp)
                    .width(paperWidth)
                    .height(paperHeight)
                    .scale(scale),
            ) {
                ArchivePaper(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = section,
                        transitionSpec = {
                            (fadeIn(tween(duration / 2)) + scaleIn(tween(duration), initialScale = 0.98f)) togetherWith
                                (fadeOut(tween(duration / 2)) + scaleOut(tween(duration), targetScale = 0.98f))
                        },
                        label = "settingsSection",
                    ) { current ->
                        SettingsDocument(
                            section = current,
                            index = SettingsSection.entries.indexOf(current),
                            settings = settings,
                            versionName = versionName,
                            dataDirectory = context.filesDir.absolutePath,
                            onInstantNotifications = viewModel::setInstantNotifications,
                            onAnimationMode = viewModel::setAnimationMode,
                        )
                    }
                }
            }
            SettingsPreviewDeck(
                views = previews,
                onClick = { section = it },
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(92.dp),
            )
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.align(Alignment.TopStart).padding(top = 4.dp, start = 8.dp)
                .background(Color(0xE0301F0D), RoundedCornerShape(12.dp))
                .testTag("settings-close-button"),
        ) {
            Icon(Icons.Default.Settings, contentDescription = "关闭设置", tint = EasyTodoColors.BrassLight)
        }
    }
}

@Composable
private fun SettingsDocument(
    section: SettingsSection,
    index: Int,
    settings: com.easytodo.wang.data.AppSettings,
    versionName: String,
    dataDirectory: String,
    onInstantNotifications: (Boolean) -> Unit,
    onAnimationMode: (AnimationMode) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().testTag("settings-document")) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "ET-SET-${(index + 1).toString().padStart(2, '0')}  ·  本地配置",
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.labelSmall,
                color = ArchiveMuted,
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                Box(
                    modifier = Modifier.background(ArchiveBrown, RoundedCornerShape(2.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text("资料 · ${(index + 1).toString().padStart(2, '0')}", color = EasyTodoColors.PaperText, style = MaterialTheme.typography.labelSmall)
                }
                Text(
                    text = section.title,
                    modifier = Modifier.padding(start = 12.dp),
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge,
                    color = ArchiveBody,
                )
            }
            Text(section.hint, modifier = Modifier.padding(top = 7.dp), style = MaterialTheme.typography.labelMedium, color = ArchiveMuted)
            Box(
                Modifier.fillMaxWidth().padding(top = 9.dp).height(2.4.dp).background(Color(0xE66F6247)),
            )
            Box(
                Modifier.fillMaxWidth().padding(top = 3.dp).height(0.8.dp).background(Color(0x8C6F6247)),
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(top = 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            when (section) {
                SettingsSection.SYNC -> {
                    item { SettingsSectionLabel("同步") }
                    item { SettingsFormRow("角色") { Text("本机", color = ArchiveBody) } }
                    item { SettingsFormRow("状态") { Text("仅保存到当前设备", color = ArchiveBody) } }
                    item { SettingsFormRow("说明") { Text("电脑与手机同步尚未开发，不访问网络。", color = ArchiveMuted) } }
                    item { SettingsSectionLabel("桌面组件") }
                    item { SettingsFormRow("适用范围") { Text("桌面组件仅适用于电脑端", color = ArchiveBody) } }
                }
                SettingsSection.AI -> {
                    item { SettingsSectionLabel("AI 任务生成") }
                    item { SettingsFormRow("服务") { Text("未配置", color = ArchiveMuted) } }
                    item { SettingsFormRow("说明") { Text("当前版本不访问 AI 服务，也不保存 API Key。", color = ArchiveMuted) } }
                }
                SettingsSection.SHORTCUTS -> {
                    item { SettingsSectionLabel("电脑端") }
                    item { SettingsFormRow("1—7") { Text("切换七张代办纸", color = ArchiveBody) } }
                    item { SettingsFormRow("1—4") { Text("设置打开时切换四卷资料", color = ArchiveBody) } }
                    item { SettingsFormRow("空格") { Text("添加代办", color = ArchiveBody) } }
                    item { SettingsFormRow("Esc") { Text("逐层收起右侧纸张", color = ArchiveBody) } }
                    item { SettingsSectionLabel("安卓端") }
                    item { SettingsFormRow("触控") { Text("点纸张切换，点任务抽出详情", color = ArchiveBody) } }
                    item { SettingsFormRow("返回") { Text("先收任务详情，再收当日纸", color = ArchiveBody) } }
                }
                SettingsSection.ABOUT -> {
                    item { SettingsSectionLabel("通知") }
                    item {
                        SettingsToggleRow(
                            label = "即时弹出",
                            description = "开启后通知发生时直接显示；关闭后仅在标题栏通知图标上累计未读数量",
                            checked = settings.instantNotifications,
                            onCheckedChange = onInstantNotifications,
                        )
                    }
                    item { SettingsNote("通知仅保留近 7 天且不会同步。") }
                    item { SettingsSectionLabel("动画") }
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
                    item { SettingsSectionLabel("应用") }
                    item { SettingsFormRow("应用") { Text("EasyTodo Android · 纸堆", color = ArchiveBody) } }
                    item { SettingsFormRow("版本") { Text("v${versionName.ifBlank { "1.0" }}", color = ArchiveBody) } }
                    item { SettingsFormRow("数据目录") { Text(dataDirectory, color = ArchiveMuted) } }
                    item {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(
                                "LOCAL · SAVED",
                                modifier = Modifier.rotate(-5f)
                                    .border(1.5.dp, EasyTodoColors.Red, RoundedCornerShape(2.dp))
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                                color = EasyTodoColors.Red,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPreviewDeck(
    views: List<SettingsSection>,
    onClick: (SettingsSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        views.forEachIndexed { index, section ->
            ArchivePaper(
                preview = true,
                modifier = Modifier
                    .offset(x = maxWidth * 0.20f * index, y = 6.dp * index)
                    .width(maxWidth * 0.58f)
                    .height(62.dp)
                    .testTag("settings-preview-${section.name}")
                    .zIndex((views.size - index).toFloat())
                    .clickable(onClick = { onClick(section) }),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 2.dp),
                    contentAlignment = if (index == 0) Alignment.Center else Alignment.CenterEnd,
                ) {
                    Text(
                        text = section.title,
                        textAlign = if (index == 0) TextAlign.Center else TextAlign.End,
                        fontFamily = FontFamily.Serif,
                        style = if (index == 0) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelSmall,
                        color = ArchiveBody,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.titleSmall,
        color = ArchiveBody,
    )
}

@Composable
private fun SettingsFormRow(label: String, value: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
            .border(1.dp, ArchiveBrown)
            .background(Color(0x8CFFFDF6)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(92.dp)
                .background(Color(0x2E8A6A3F))
                .border(0.8.dp, ArchiveBrown)
                .padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            Text(label, fontFamily = FontFamily.Serif, style = MaterialTheme.typography.labelMedium, color = ArchiveBody)
        }
        Box(modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 7.dp)) { value() }
    }
}

@Composable
private fun SettingsToggleRow(label: String, description: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).border(1.dp, ArchiveBrown),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.width(92.dp).background(Color(0x2E8A6A3F))
                .border(0.8.dp, ArchiveBrown).padding(horizontal = 8.dp, vertical = 10.dp),
        ) {
            Text(label, fontFamily = FontFamily.Serif, style = MaterialTheme.typography.labelMedium, color = ArchiveBody)
        }
        Text(
            text = description,
            modifier = Modifier.weight(1f).background(Color(0x8CFFFDF6)).padding(horizontal = 10.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelSmall,
            color = ArchiveMuted,
        )
        Box(
            modifier = Modifier.width(82.dp).background(Color(0x8CFFFDF6))
                .border(0.8.dp, ArchiveBrown).padding(5.dp),
        ) {
            SettingsPaperButton(if (checked) "已启用" else "启用", checked, { onCheckedChange(!checked) }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun SettingsPaperButton(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 32.dp),
        shape = RoundedCornerShape(2.dp),
        color = if (selected) Color(0x33B03A3A) else Color(0x66FFFDF6),
        contentColor = if (selected) EasyTodoColors.Red else ArchiveBody,
        border = androidx.compose.foundation.BorderStroke(1.5.dp, if (selected) EasyTodoColors.Red else ArchiveBrown),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
            Text(text, fontFamily = FontFamily.Serif, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SettingsNote(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = ArchiveMuted, modifier = Modifier.padding(horizontal = 2.dp))
}
