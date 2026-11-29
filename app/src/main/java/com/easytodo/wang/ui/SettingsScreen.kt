package com.easytodo.wang.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.easytodo.wang.data.AnimationMode
import com.easytodo.wang.ui.theme.DeskTopBar
import com.easytodo.wang.ui.theme.EasyTodoColors
import com.easytodo.wang.ui.theme.PaperHeader
import com.easytodo.wang.ui.theme.PaperSheet

private enum class SettingsSection(val title: String) {
    SYNC("同步与桌面组件"),
    AI("AI 任务生成"),
    SHORTCUTS("快捷键"),
    ABOUT("关于"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onDismiss: () -> Unit,
) {
    val settings by viewModel.uiState.collectAsState()
    var section by remember { mutableStateOf(SettingsSection.ABOUT) }
    val context = LocalContext.current
    val versionName = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            DeskTopBar(
                title = "设置资料卷",
                actions = {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = EasyTodoColors.BrassLight,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        PaperSheet(
            modifier = Modifier
                .padding(innerPadding)
                .padding(12.dp)
                .fillMaxSize(),
        ) {
            PaperHeader(title = "设置资料卷", count = "ET-SET")
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 64.dp,
                    end = 12.dp,
                    top = 8.dp,
                    bottom = 8.dp,
                ),
            ) {
                items(SettingsSection.entries.toList()) { item ->
                    FilterChip(
                        selected = section == item,
                        onClick = { section = item },
                        label = { Text(item.title) },
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 64.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                when (section) {
                    SettingsSection.SYNC -> PlaceholderSection(
                        title = "同步与桌面组件",
                        lines = listOf(
                            "安卓版当前只保存本机任务。",
                            "电脑与手机同步尚未开发，需要先确定同步协议、鉴权和冲突处理。",
                            "桌面组件只适用于电脑端，安卓版不提供。",
                        ),
                    )
                    SettingsSection.AI -> PlaceholderSection(
                        title = "AI 任务生成",
                        lines = listOf(
                            "当前版本不访问 AI 服务，也不保存 API Key。",
                            "厂商、模型列表、连接测试和思考参数将在同步方案确定后单独开发。",
                        ),
                    )
                    SettingsSection.SHORTCUTS -> PlaceholderSection(
                        title = "快捷键",
                        lines = listOf(
                            "电脑端使用数字键切换纸页、Esc 逐层收起、空格添加待办。",
                            "安卓版以触控为主，不提供全局快捷键和按键改绑。",
                            "返回键用于关闭设置、通知、编辑页或任务详情。",
                        ),
                    )
                    SettingsSection.ABOUT -> AboutSection(
                        settings = settings,
                        versionName = versionName,
                        dataDirectory = context.filesDir.absolutePath,
                        onInstantNotifications = viewModel::setInstantNotifications,
                        onAnimationMode = viewModel::setAnimationMode,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaceholderSection(
    title: String,
    lines: List<String>,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = EasyTodoColors.Ink,
    )
    lines.forEach { line ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = "·",
                color = EasyTodoColors.Red,
                modifier = Modifier.padding(end = 8.dp),
            )
            Text(
                text = line,
                style = MaterialTheme.typography.bodyMedium,
                color = EasyTodoColors.Ink2,
            )
        }
    }
}

@Composable
private fun AboutSection(
    settings: com.easytodo.wang.data.AppSettings,
    versionName: String,
    dataDirectory: String,
    onInstantNotifications: (Boolean) -> Unit,
    onAnimationMode: (AnimationMode) -> Unit,
) {
    Text("通知", style = MaterialTheme.typography.titleMedium, color = EasyTodoColors.Ink)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("即时弹出通知", color = EasyTodoColors.Ink)
            Text(
                "到期或逾期时优先显示通知",
                style = MaterialTheme.typography.bodySmall,
                color = EasyTodoColors.Ink2,
            )
        }
        Switch(
            checked = settings.instantNotifications,
            onCheckedChange = onInstantNotifications,
            colors = SwitchDefaults.colors(
                checkedTrackColor = EasyTodoColors.Green,
                checkedThumbColor = Color.White,
            ),
        )
    }
    HorizontalDivider(color = EasyTodoColors.PaperBorder)
    Text("动画", style = MaterialTheme.typography.titleMedium, color = EasyTodoColors.Ink)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AnimationMode.entries.forEach { mode ->
            FilterChip(
                selected = settings.animationMode == mode,
                onClick = { onAnimationMode(mode) },
                label = {
                    Text(
                        when (mode) {
                            AnimationMode.OFF -> "关闭"
                            AnimationMode.FAST -> "极速"
                            AnimationMode.FULL -> "完全"
                        },
                    )
                },
            )
        }
    }
    HorizontalDivider(color = EasyTodoColors.PaperBorder)
    SettingInfoRow("应用名称", "EasyTodo Android")
    SettingInfoRow("版本", versionName.ifBlank { "未知" })
    SettingInfoRow("数据目录", dataDirectory)
}

@Composable
private fun SettingInfoRow(
    label: String,
    value: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = EasyTodoColors.Ink3)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = EasyTodoColors.Ink)
    }
}
