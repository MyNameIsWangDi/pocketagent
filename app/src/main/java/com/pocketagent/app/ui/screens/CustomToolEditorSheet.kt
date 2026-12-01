package com.pocketagent.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.pocketagent.app.data.local.CustomToolEntity
import com.pocketagent.app.data.model.CustomToolParam
import com.pocketagent.app.ui.theme.LocalPocketColors
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 自定义工具编辑器：名称/描述/参数/HTTP 方法与 URL 模板/请求头/请求体，并支持测试调用。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomToolEditorSheet(
    initial: CustomToolEntity?,
    onDismiss: () -> Unit,
    onTest: suspend (CustomToolEntity, String) -> String,
    onSave: (CustomToolEntity) -> Unit
) {
    val extra = LocalPocketColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val json = remember { Json { ignoreUnknownKeys = true } }

    var name by remember { mutableStateOf(initial?.name ?: "get_weather") }
    var description by remember {
        mutableStateOf(initial?.description ?: "查询指定城市的当前天气")
    }
    var method by remember { mutableStateOf(initial?.httpMethod ?: "GET") }
    var urlTemplate by remember {
        mutableStateOf(initial?.urlTemplate ?: "https://api.example.com/weather?city={{city}}")
    }
    var headersJson by remember { mutableStateOf(initial?.headersJson ?: "{}") }
    var bodyTemplate by remember { mutableStateOf(initial?.bodyTemplate ?: "") }
    var paramsText by remember {
        mutableStateOf(
            initial?.parametersJson ?: """[{"name":"city","type":"string","description":"城市名称","required":true}]"""
        )
    }
    var testArgs by remember { mutableStateOf("""{"city":"北京"}""") }
    var testOutput by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }

    fun buildEntity(): CustomToolEntity? {
        val paramList = runCatching {
            json.decodeFromString<List<CustomToolParam>>(paramsText.ifBlank { "[]" })
        }.getOrNull() ?: return null

        return CustomToolEntity(
            id = initial?.id ?: 0,
            name = name.trim(),
            description = description.trim(),
            parametersJson = json.encodeToString(paramList),
            httpMethod = method,
            urlTemplate = urlTemplate.trim(),
            headersJson = headersJson.ifBlank { "{}" },
            bodyTemplate = bodyTemplate,
            enabled = initial?.enabled ?: true,
            resultMode = initial?.resultMode ?: "text",
            createdAt = initial?.createdAt ?: System.currentTimeMillis()
        )
    }

    val paramsValid = runCatching {
        json.decodeFromString<List<CustomToolParam>>(paramsText.ifBlank { "[]" })
    }.isSuccess

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "新建自定义工具" else "编辑自定义工具",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "工具名使用英文小写与下划线（如 get_weather）。参数用 {{name}} 在 URL / 请求体中占位。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.filter { c -> c.isLetterOrDigit() || c == '_' } },
                label = { Text("工具名 (英文)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("功能描述（告诉 AI 何时调用）") },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = paramsText,
                onValueChange = { paramsText = it },
                label = { Text("参数定义 (JSON 数组)") },
                minLines = 4,
                isError = !paramsValid,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            if (!paramsValid) {
                Text(
                    text = "参数 JSON 格式有误，示例：[{\"name\":\"city\",\"type\":\"string\",\"required\":true}]",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("GET", "POST").forEach { m ->
                    val selected = method == m
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (selected) extra.thinkingBg else extra.surfaceSoft,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else extra.borderSoft
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(0.dp),
                        onClick = { method = m }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                m,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = urlTemplate,
                onValueChange = { urlTemplate = it },
                label = { Text("URL 模板") },
                placeholder = { Text("https://api.example.com/search?q={{keyword}}") },
                minLines = 2,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = headersJson,
                onValueChange = { headersJson = it },
                label = { Text("请求头 (JSON，可留 {}）") },
                minLines = 2,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (method == "POST") {
                OutlinedTextField(
                    value = bodyTemplate,
                    onValueChange = { bodyTemplate = it },
                    label = { Text("请求体模板") },
                    placeholder = { Text("""{"city": "{{city}}"}""") },
                    minLines = 3,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = extra.surfaceSoft,
                border = BorderStroke(1.dp, extra.borderSoft),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("测试调用", style = MaterialTheme.typography.labelLarge)
                    OutlinedTextField(
                        value = testArgs,
                        onValueChange = { testArgs = it },
                        label = { Text("测试参数 (JSON)") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            val entity = buildEntity() ?: return@OutlinedButton
                            testing = true
                            scope.launch {
                                testOutput = onTest(entity, testArgs)
                                testing = false
                            }
                        },
                        enabled = !testing && paramsValid,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (testing) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("调用中...")
                        } else {
                            Text("测试请求")
                        }
                    }
                    testOutput?.let { out ->
                        Text(
                            text = out.take(1200),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f)
                ) { Text("取消") }
                Button(
                    onClick = {
                        buildEntity()?.let(onSave)
                    },
                    enabled = name.isNotBlank() && urlTemplate.isNotBlank() && paramsValid,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extra.coral,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1f)
                ) { Text("保存") }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
