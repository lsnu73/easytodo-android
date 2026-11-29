package com.easytodo.wang.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.easytodo.wang.data.ai.AiJson
import com.easytodo.wang.data.ai.AiModelConfig
import com.easytodo.wang.data.ai.AiParamDef
import com.easytodo.wang.data.ai.AiProviderConfig
import com.easytodo.wang.data.ai.AiProviderTemplates
import com.easytodo.wang.data.ai.AiThinkingLevel
import com.easytodo.wang.ui.theme.ArchivePaper
import com.easytodo.wang.ui.theme.EasyTodoColors
import com.easytodo.wang.ui.theme.SettingsActive
import com.easytodo.wang.ui.theme.SettingsBrown
import com.easytodo.wang.ui.theme.SettingsFormRow
import com.easytodo.wang.ui.theme.SettingsInk
import com.easytodo.wang.ui.theme.SettingsMuted
import com.easytodo.wang.ui.theme.SettingsPaperButton
import com.easytodo.wang.ui.theme.SettingsSectionHeading
import com.easytodo.wang.ui.theme.settingsTextFieldColors
import kotlinx.serialization.json.JsonNull

private val AiInk = SettingsInk
private val AiMuted = SettingsMuted
private val AiLine = SettingsBrown
private val AiActive = SettingsActive

@Composable
internal fun SettingsAiDocument(viewModel: AiSettingsViewModel, armed: MutableMap<String, Boolean>) {
    val state by viewModel.uiState.collectAsState()
    var showTemplates by remember { mutableStateOf(false) }
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    val advancedExpanded = remember { mutableStateMapOf<String, Boolean>() }

    Column(modifier = Modifier.fillMaxWidth().testTag("ai-settings-document"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        state.config.vendors.forEach { provider ->
            ProviderCard(provider, state, expanded, advancedExpanded, armed, viewModel)
        }
        AiButton("＋ 添加模型厂商   ▾", false, Modifier.fillMaxWidth().testTag("ai-add-provider")) { showTemplates = true }
        state.message?.let { message ->
            Text(message, style = MaterialTheme.typography.labelSmall, color = AiMuted, modifier = Modifier.testTag("ai-status-message"))
        }
    }

    if (showTemplates) {
        Dialog(
            onDismissRequest = { showTemplates = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            ArchivePaper(
                modifier = Modifier.fillMaxWidth(0.86f).heightIn(max = 520.dp).testTag("ai-provider-menu"),
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Text(
                        "选择模型厂商",
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = AiInk,
                    )
                    Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        AiProviderTemplates.all.forEach { template ->
                            Text(
                                template.label,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    viewModel.addProvider(template) { id -> expanded[id] = true }
                                    showTemplates = false
                                }.border(1.dp, AiLine).padding(horizontal = 10.dp, vertical = 12.dp).testTag("ai-provider-template-${template.id}"),
                                color = AiInk,
                                fontFamily = FontFamily.Serif,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                    AiButton("取消", false, Modifier.align(Alignment.End).padding(top = 8.dp)) { showTemplates = false }
                }
            }
        }
    }

}

@Composable
private fun ProviderCard(
    provider: AiProviderConfig,
    state: AiSettingsUiState,
    expanded: MutableMap<String, Boolean>,
    advancedExpanded: MutableMap<String, Boolean>,
    armed: MutableMap<String, Boolean>,
    viewModel: AiSettingsViewModel,
) {
    val isActive = state.config.activeProvider?.id == provider.id
    val isExpanded = expanded[provider.id] == true
    Column(
        modifier = Modifier.fillMaxWidth()
            .border(if (isActive) 1.5.dp else 1.dp, if (isActive) Color(0xFF8A6D1A) else Color(0xFFC7AE7C), RoundedCornerShape(5.dp))
            .background(Color(0x38FFFDF6))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().background(if (isExpanded) AiActive else Color.Transparent).padding(horizontal = 3.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${if (isExpanded) "▾" else "▸"}  ${provider.label.ifBlank { provider.id }}",
                modifier = Modifier.weight(1f).clickable { expanded[provider.id] = !isExpanded }.testTag("ai-provider-header-${provider.id}"),
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                color = AiInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            AiButton(if (isActive) "已生效" else "设为生效", isActive, enabled = !isActive) { viewModel.selectProvider(provider.id) }
            Box(Modifier.width(5.dp))
            val deleteKey = "provider:${provider.id}"
            AiButton(if (armed[deleteKey] == true) "再点删除" else "删除", armed[deleteKey] == true) {
                if (armed[deleteKey] == true) {
                    viewModel.deleteProvider(provider.id)
                    armed[deleteKey] = false
                } else armed[deleteKey] = true
            }
        }
        if (isExpanded) ProviderEditor(provider, state, advancedExpanded, armed, viewModel)
    }
}

@Composable
private fun ProviderEditor(
    provider: AiProviderConfig,
    state: AiSettingsUiState,
    advancedExpanded: MutableMap<String, Boolean>,
    armed: MutableMap<String, Boolean>,
    viewModel: AiSettingsViewModel,
) {
    var key by remember(provider.id) { mutableStateOf("") }
    fun save(newKey: String? = null, transform: (AiProviderConfig) -> AiProviderConfig) {
        viewModel.saveProvider(transform(provider), newKey)
    }

    AiFormRow("名称") {
        AiCompactField(provider.label, Modifier.testTag("ai-provider-name-${provider.id}")) { value -> save { it.copy(label = value) } }
    }
    AiFormRow("Base URL") {
        AiCompactField(provider.baseUrl, Modifier.testTag("ai-base-url-${provider.id}")) { value -> save { it.copy(baseUrl = value) } }
    }
    AiFormRow("鉴权类型") {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("bearer" to "Bearer", "x-api-key" to "X-Api-Key", "none" to "无鉴权").forEach { (type, label) ->
                AiButton(label, provider.authType == type) { save { it.copy(authType = type) } }
            }
        }
    }
    if (provider.authType == "x-api-key") {
        AiFormRow("Key 请求头") {
            AiCompactField(provider.effectiveHeaderName) { value -> save { it.copy(headerName = value) } }
        }
    }
    if (provider.authType != "none") {
        AiFormRow("API Key") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    placeholder = { if (provider.apiKeyCipher != null) Text("********") },
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RectangleShape,
                    colors = settingsTextFieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    textStyle = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f).onFocusChanged { focus ->
                        if (!focus.isFocused && key.isNotBlank()) {
                            viewModel.saveProvider(provider, key)
                            key = ""
                        }
                    }.testTag("ai-api-key-${provider.id}"),
                )
                Box(Modifier.width(5.dp))
                AiButton(if (state.busyProviderId == provider.id) "连接中…" else "测试连接", false) { viewModel.testConnection(provider, key) }
            }
        }
    } else {
        AiFormRow("连接") {
            AiButton(if (state.busyProviderId == provider.id) "连接中…" else "测试连接", false) { viewModel.testConnection(provider, key) }
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        AiButton("获取模型列表", false) { viewModel.fetchModels(provider, key) }
        Box(Modifier.width(6.dp))
        AiButton("添加模型", true, Modifier.testTag("ai-add-model-${provider.id}")) { viewModel.addModel(provider.id) }
    }

    val fetchedModels = state.availableModels[provider.id].orEmpty()
    if (fetchedModels.isNotEmpty() || provider.models.isNotEmpty()) {
        AiSectionLabel("可用模型")
        fetchedModels.forEach { modelId ->
            val added = provider.models.any { it.id == modelId }
            Row(modifier = Modifier.fillMaxWidth().border(1.dp, AiLine), verticalAlignment = Alignment.CenterVertically) {
                Text(modelId, modifier = Modifier.weight(1f).padding(8.dp), style = MaterialTheme.typography.labelSmall, color = AiInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!added) AiButton("添加", false) { viewModel.addFetchedModel(provider.id, modelId) }
            }
        }
    }

    provider.models.forEach { model ->
        val active = provider.defaultModelId == model.id
        Row(modifier = Modifier.fillMaxWidth().border(1.dp, AiLine), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${if (model.id.startsWith("new-")) "新模型" else model.id}${if (model.label.isNotBlank() && model.label != model.id) " · ${model.label}" else ""}",
                modifier = Modifier.weight(1f).padding(8.dp),
                style = MaterialTheme.typography.labelSmall,
                color = AiInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            AiButton(if (active) "已生效" else "设为生效", active, enabled = !active && !model.id.startsWith("new-")) { viewModel.selectModel(provider.id, model.id) }
            AiButton("修改", false, Modifier.testTag("ai-edit-model-${model.id}")) { viewModel.editModel(model.id) }
            val deleteKey = "model:${provider.id}:${model.id}"
            AiButton(if (armed[deleteKey] == true) "再点删除" else "删除", armed[deleteKey] == true) {
                if (armed[deleteKey] == true) {
                    viewModel.deleteModel(provider.id, model.id)
                    armed[deleteKey] = false
                } else armed[deleteKey] = true
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().clickable { advancedExpanded[provider.id] = advancedExpanded[provider.id] != true }.padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = EasyTodoColors.Red)
        Text(
            if (advancedExpanded[provider.id] == true) "▾  高级设置" else "▸  高级设置",
            modifier = Modifier.padding(horizontal = 8.dp).testTag("ai-advanced-${provider.id}"),
            fontFamily = FontFamily.Serif,
            color = EasyTodoColors.Red,
            style = MaterialTheme.typography.labelMedium,
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = EasyTodoColors.Red)
    }

    if (advancedExpanded[provider.id] == true) {
        AiSectionLabel("自定义参数")
        ParamEditor(provider.staticParams, viewModel::saveParam, viewModel::toggleParam, viewModel::addParam, viewModel::deleteParam, provider.id, null, armed)
        AiSectionLabel("厂商默认思考强度")
        ThinkingEditor(provider.ladder, provider.activeLevelId, viewModel::saveLevel, viewModel::addLevel, viewModel::deleteLevel, viewModel::selectLevel, viewModel::saveLadderPath, provider.id, null, armed)
        AiSectionLabel("全部模型高级设置")
        provider.models.forEach { model ->
            val summary = "${model.label.ifBlank { model.id }} · 参数 ${model.staticParams.size} · ${model.ladder?.let { "思考 ${it.path}" } ?: "无思考阶梯"}"
            Row(modifier = Modifier.fillMaxWidth().border(1.dp, AiLine), verticalAlignment = Alignment.CenterVertically) {
                Text(summary, modifier = Modifier.weight(1f).padding(8.dp), style = MaterialTheme.typography.labelSmall, color = AiInk)
                AiButton("修改模型", false) { viewModel.editModel(model.id) }
            }
        }
    }
}

@Composable
internal fun SettingsAiModelDocument(
    provider: AiProviderConfig,
    model: AiModelConfig,
    viewModel: AiSettingsViewModel,
    armed: MutableMap<String, Boolean>,
    onClose: () -> Unit,
) {
    fun save(transform: (AiModelConfig) -> AiModelConfig) = viewModel.saveModel(provider.id, model.id, transform(model))
    Column(modifier = Modifier.fillMaxSize().testTag("ai-model-editor-content")) {
        Row(
            modifier = Modifier.fillMaxWidth().background(AiActive).padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("▾  ${provider.label}", modifier = Modifier.weight(1f), fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, color = AiInk)
            AiButton("返回 AI 设置", false) { onClose() }
        }
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AiFormRow("模型 ID") {
                AiCompactField(model.id.takeUnless { it.startsWith("new-") }.orEmpty(), Modifier.testTag("ai-model-id")) { value -> save { it.copy(id = value) } }
            }
            AiFormRow("显示名称") {
                AiCompactField(model.label) { value -> save { it.copy(label = value) } }
            }
            AiSectionLabel("自定义参数")
            ParamEditor(model.staticParams, viewModel::saveParam, viewModel::toggleParam, viewModel::addParam, viewModel::deleteParam, provider.id, model.id, armed)
            AiSectionLabel("思考强度")
            ThinkingEditor(model.ladder, model.activeLevelId, viewModel::saveLevel, viewModel::addLevel, viewModel::deleteLevel, viewModel::selectLevel, viewModel::saveLadderPath, provider.id, model.id, armed)
        }
    }
}

@Composable
private fun ParamEditor(
    params: List<AiParamDef>,
    onSave: (String, String?, Int, AiParamDef) -> Unit,
    onToggle: (String, String?, Int) -> Unit,
    onAdd: (String, String?) -> Unit,
    onDelete: (String, String?, Int) -> Unit,
    providerId: String,
    modelId: String?,
    armed: MutableMap<String, Boolean>,
) {
    params.forEachIndexed { index, param ->
        Column(modifier = Modifier.fillMaxWidth().border(1.dp, AiLine).padding(4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            var invalid by remember(param.key) { mutableStateOf(false) }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                AiCompactField(param.key, Modifier.weight(1f), "参数名") { value -> onSave(providerId, modelId, index, param.copy(key = value)) }
                AiCompactField(param.value?.toString().orEmpty(), Modifier.weight(1f), "参数值") { value ->
                    val parsed = runCatching { AiJson.parseValue(value.ifBlank { "null" }) }.getOrNull()
                    invalid = parsed == null
                    if (parsed != null) onSave(providerId, modelId, index, param.copy(value = parsed.takeUnless { it == JsonNull }))
                }
            }
            if (invalid) Text("参数值必须是合法 JSON", style = MaterialTheme.typography.labelSmall, color = EasyTodoColors.Red)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                AiButton(if (param.enabled) "已启用" else "启用", param.enabled) { onToggle(providerId, modelId, index) }
                val deleteKey = "param:${modelId ?: providerId}:$index"
                AiButton(if (armed[deleteKey] == true) "再点删除" else "删除", armed[deleteKey] == true) {
                    if (armed[deleteKey] == true) {
                        onDelete(providerId, modelId, index)
                        armed[deleteKey] = false
                    } else armed[deleteKey] = true
                }
            }
        }
    }
    AiButton("添加参数", false, Modifier.fillMaxWidth()) { onAdd(providerId, modelId) }
}

@Composable
private fun ThinkingEditor(
    ladder: com.easytodo.wang.data.ai.AiThinkingLadder?,
    activeLevelId: String?,
    onSave: (String, String?, Int, AiThinkingLevel) -> Unit,
    onAdd: (String, String?) -> Unit,
    onDelete: (String, String?, Int) -> Unit,
    onSelect: (String, String?, String) -> Unit,
    onSavePath: (String, String?, String) -> Unit,
    providerId: String,
    modelId: String?,
    armed: MutableMap<String, Boolean>,
) {
    val levels = ladder?.levels.orEmpty()
    if (!ladder?.path.isNullOrBlank() || levels.isNotEmpty()) {
        AiFormRow("参数路径") {
            AiCompactField(ladder?.path.orEmpty()) { value -> onSavePath(providerId, modelId, value) }
        }
    }
    levels.forEachIndexed { index, level ->
        Column(modifier = Modifier.fillMaxWidth().border(1.dp, AiLine).padding(4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            var invalid by remember(level.id) { mutableStateOf(false) }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                AiCompactField(level.id, Modifier.weight(1f), "档位 ID") { value -> onSave(providerId, modelId, index, level.copy(id = value)) }
                AiCompactField(level.value?.toString().orEmpty(), Modifier.weight(1f), "参数值") { value ->
                    val parsed = runCatching { AiJson.parseValue(value.ifBlank { "null" }) }.getOrNull()
                    invalid = parsed == null
                    if (parsed != null) onSave(providerId, modelId, index, level.copy(value = parsed.takeUnless { it == JsonNull }))
                }
            }
            if (invalid) Text("参数值必须是合法 JSON", style = MaterialTheme.typography.labelSmall, color = EasyTodoColors.Red)
            val effective = activeLevelId ?: levels.firstOrNull()?.id
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                AiButton(if (effective == level.id) "已生效" else "设为生效", effective == level.id) { onSelect(providerId, modelId, level.id) }
                val deleteKey = "level:${modelId ?: providerId}:$index"
                AiButton(if (armed[deleteKey] == true) "再点删除" else "删除", armed[deleteKey] == true) {
                    if (armed[deleteKey] == true) {
                        onDelete(providerId, modelId, index)
                        armed[deleteKey] = false
                    } else armed[deleteKey] = true
                }
            }
        }
    }
    AiButton("添加档位", false, Modifier.fillMaxWidth()) { onAdd(providerId, modelId) }
}

@Composable
private fun AiFormRow(label: String, content: @Composable () -> Unit) {
    SettingsFormRow(label, value = content)
}

@Composable
private fun AiSectionLabel(text: String) {
    SettingsSectionHeading(text)
}

@Composable
private fun AiCompactField(value: String, modifier: Modifier = Modifier, label: String? = null, onCommit: (String) -> Unit) {
    var draft by remember(value) { mutableStateOf(value) }
    OutlinedTextField(
        value = draft,
        onValueChange = { draft = it },
        label = label?.let { { Text(it) } },
        singleLine = true,
        shape = RectangleShape,
        colors = settingsTextFieldColors(),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        textStyle = MaterialTheme.typography.bodySmall,
        modifier = modifier.fillMaxWidth().heightIn(min = 44.dp).onFocusChanged { focus ->
            if (!focus.isFocused && draft != value) onCommit(draft)
        },
    )
}

@Composable
private fun AiButton(text: String, selected: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    SettingsPaperButton(text, selected, modifier, enabled, onClick)
}
