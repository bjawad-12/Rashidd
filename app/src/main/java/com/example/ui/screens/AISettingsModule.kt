package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.ai.AIConfigManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private data class ProviderOption(val code: String, val labelAr: String)
private data class ModelOption(val id: String, val labelAr: String)

private val PROVIDER_OPTIONS = listOf(
    ProviderOption(AIConfigManager.PROVIDER_FIREBASE, "Firebase AI Logic (افتراضي)"),
    ProviderOption(AIConfigManager.PROVIDER_REST, "Google AI Studio (مباشر - REST API)"),
    ProviderOption(AIConfigManager.PROVIDER_LOCAL, "Local Model (Bundled Qwen)")
)

private val MODEL_OPTIONS = listOf(
    ModelOption("gemini-3.8-flash-lite", "gemini-3.8-flash-lite (سريع، حصة أعلى)"),
    ModelOption("gemini-4-hydrogen", "gemini-4-hydrogen (تحليل معمق، حصة أقل)"),
    ModelOption("gemini-1.5-flash", "gemini-1.5-flash (تقليدي، حصة مرتفعة)"),
    ModelOption("custom", "مخصص (إدخال يدوي)")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AISettingsModule(
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val configManager = remember(context) { AIConfigManager(context) }
    val scope = rememberCoroutineScope()

    var provider by remember { mutableStateOf(configManager.provider) }
    var model by remember { mutableStateOf(configManager.model) }
    var useCustomModel by remember {
        mutableStateOf(MODEL_OPTIONS.take(3).none { it.id == configManager.model })
    }
    var autoRotate by remember { mutableStateOf(configManager.autoRotate) }
    var apiKeys by remember { mutableStateOf(configManager.getApiKeys()) }
    var newKeyInput by remember { mutableStateOf("") }
    var showKeyInput by remember { mutableStateOf(false) }

    var providerMenuExpanded by remember { mutableStateOf(false) }
    var modelMenuExpanded by remember { mutableStateOf(false) }

    var testingKeyIndex by remember { mutableStateOf<Int?>(null) }
    var testStatusMessage by remember { mutableStateOf<String?>(null) }
    var testStatusSuccess by remember { mutableStateOf(false) }
    var savedMessage by remember { mutableStateOf<String?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("إعدادات الذكاء الاصطناعي") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("ai_settings_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع"
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Column(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "مزود خدمة الذكاء الاصطناعي",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    val selectedProviderLabel = PROVIDER_OPTIONS
                        .firstOrNull { it.code.equals(provider, ignoreCase = true) }
                        ?.labelAr ?: PROVIDER_OPTIONS.first().labelAr

                    ExposedDropdownMenuBox(
                        expanded = providerMenuExpanded,
                        onExpandedChange = { providerMenuExpanded = !providerMenuExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = selectedProviderLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("اختر المزود") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = providerMenuExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("dropdown_ai_provider")
                        )
                        ExposedDropdownMenu(
                            expanded = providerMenuExpanded,
                            onDismissRequest = { providerMenuExpanded = false }
                        ) {
                            PROVIDER_OPTIONS.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.labelAr) },
                                    onClick = {
                                        provider = option.code
                                        providerMenuExpanded = false
                                        testStatusMessage = null
                                        savedMessage = null
                                    },
                                    modifier = Modifier.testTag("option_provider_${option.code.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            if (provider.equals(AIConfigManager.PROVIDER_LOCAL, ignoreCase = true)) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                            .testTag("local_model_info_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Memory,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "سيتم استخدام النموذج المحلي المضمن في مجلد الأصول (assets/models/model.gguf).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                item {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                            .testTag("local_model_warning_box")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = "تنبيه: تشغيل النماذج المحلية يتطلب ذاكرة عالية وقد يكون أبطأ.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            if (provider.equals(AIConfigManager.PROVIDER_REST, ignoreCase = true)) {
                item {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "نموذج الذكاء الاصطناعي (REST)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        val selectedModelLabel = if (useCustomModel) {
                            MODEL_OPTIONS.last().labelAr
                        } else {
                            MODEL_OPTIONS.firstOrNull { it.id == model }?.labelAr
                                ?: MODEL_OPTIONS.first().labelAr
                        }

                        ExposedDropdownMenuBox(
                            expanded = modelMenuExpanded,
                            onExpandedChange = { modelMenuExpanded = !modelMenuExpanded },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = selectedModelLabel,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("النموذج") },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = modelMenuExpanded)
                                },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("dropdown_ai_model")
                            )
                            ExposedDropdownMenu(
                                expanded = modelMenuExpanded,
                                onDismissRequest = { modelMenuExpanded = false }
                            ) {
                                MODEL_OPTIONS.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.labelAr) },
                                        onClick = {
                                            if (option.id == "custom") {
                                                useCustomModel = true
                                                if (MODEL_OPTIONS.take(3).any { it.id == model }) {
                                                    model = ""
                                                }
                                            } else {
                                                useCustomModel = false
                                                model = option.id
                                            }
                                            modelMenuExpanded = false
                                            savedMessage = null
                                        },
                                        modifier = Modifier.testTag("option_model_${option.id}")
                                    )
                                }
                            }
                        }

                        if (useCustomModel) {
                            OutlinedTextField(
                                value = model,
                                onValueChange = {
                                    model = it
                                    savedMessage = null
                                },
                                label = { Text("اسم النموذج المخصص") },
                                placeholder = { Text("مثال: gemini-2.5-flash") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_custom_model")
                            )
                        }
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "التبديل التلقائي عند نفاذ الحصة",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "عند تلقي HTTP 429 يتم الانتقال تلقائياً إلى المفتاح التالي في القائمة لمرة واحدة لكل مفتاح.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = autoRotate,
                                onCheckedChange = {
                                    autoRotate = it
                                    savedMessage = null
                                },
                                modifier = Modifier.testTag("switch_auto_rotate")
                            )
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HorizontalDivider()
                        Text(
                            text = "قائمة مفاتيح API الخاصة بك (تُحفظ مشفّرة محلياً على الجهاز فقط)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newKeyInput,
                                onValueChange = { newKeyInput = it },
                                label = { Text("أدخل مفتاح API جديد") },
                                singleLine = true,
                                visualTransformation = if (showKeyInput) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    IconButton(onClick = { showKeyInput = !showKeyInput }) {
                                        Icon(
                                            imageVector = if (showKeyInput) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showKeyInput) "إخفاء المفتاح" else "إظهار المفتاح"
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("input_api_key")
                            )
                            Button(
                                onClick = {
                                    val trimmed = newKeyInput.trim()
                                    if (trimmed.isNotEmpty() && !apiKeys.contains(trimmed)) {
                                        apiKeys = apiKeys + trimmed
                                        newKeyInput = ""
                                        savedMessage = null
                                    }
                                },
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("button_add_api_key")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("إضافة")
                            }
                        }
                    }
                }

                if (apiKeys.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .widthIn(max = 720.dp)
                                .fillMaxWidth()
                        ) {
                            Text(
                                text = "لم تتم إضافة أي مفتاح بعد. في حال عدم وجود مفاتيح سيعود التطبيق تلقائياً إلى Firebase AI Logic.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                itemsIndexed(apiKeys) { index, keyItem ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(12.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VpnKey,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = maskApiKey(keyItem),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        testingKeyIndex = index
                                        testStatusMessage = null
                                        scope.launch {
                                            val success = testApiKey(keyItem, model)
                                            testingKeyIndex = null
                                            testStatusSuccess = success
                                            testStatusMessage = if (success) {
                                                "المفتاح #${index + 1} يعمل بنجاح!"
                                            } else {
                                                "فشل اختبار المفتاح #${index + 1} (خطأ في الصلاحية أو الاتصال أو الحصة)"
                                            }
                                        }
                                    },
                                    enabled = testingKeyIndex == null,
                                    modifier = Modifier.testTag("button_test_api_key_$index")
                                ) {
                                    if (testingKeyIndex == index) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Text("اختبار")
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        apiKeys = apiKeys.filterIndexed { i, _ -> i != index }
                                        savedMessage = null
                                    },
                                    modifier = Modifier.testTag("button_delete_api_key_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "حذف المفتاح",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (testStatusMessage != null) {
                item {
                    Surface(
                        color = if (testStatusSuccess) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                    ) {
                        Text(
                            text = testStatusMessage.orEmpty(),
                            color = if (testStatusSuccess) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (savedMessage != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = savedMessage.orEmpty(),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        configManager.provider = provider
                        configManager.model = model.trim().ifBlank { "gemini-3.8-flash-lite" }
                        configManager.autoRotate = autoRotate
                        configManager.setApiKeys(apiKeys)
                        savedMessage = "تم حفظ إعدادات الذكاء الاصطناعي بنجاح."
                    },
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("button_save_ai_settings")
                ) {
                    Text("حفظ الإعدادات", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

private fun maskApiKey(key: String): String {
    return if (key.length > 10) {
        "${key.take(6)}...${key.takeLast(4)}"
    } else {
        "••••${key.takeLast(2)}"
    }
}

private suspend fun testApiKey(apiKey: String, modelName: String): Boolean = withContext(Dispatchers.IO) {
    try {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .build()
        val model = modelName.trim().ifBlank { "gemini-3.8-flash-lite" }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val jsonBody = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", "Test"))))
            })
        }
        val request = Request.Builder()
            .url(url)
            .post(jsonBody.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            response.isSuccessful
        }
    } catch (_: Exception) {
        false
    }
}
