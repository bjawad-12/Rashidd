package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.core.firebase.signOutResearcher
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearcherProfile
import com.example.ui.state.UiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    profileState: UiState<ResearcherProfile?>,
    availableApprovedGuides: List<String> = emptyList(),
    isSaving: Boolean,
    errorMessage: String?,
    feedbackMessage: String?,
    onSaveProfile: (
        displayName: String,
        university: String,
        college: String,
        department: String,
        degreeLevel: DegreeLevel,
        discipline: DisciplineCategory,
        fineSpecialty: String,
        researchLanguage: ResearchLanguage,
        approvedGuideName: String
    ) -> Unit,
    onOpenAiSettings: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val existing = (profileState as? UiState.Success)?.data
    var displayName by remember(existing?.id) { mutableStateOf(existing?.displayName.orEmpty()) }
    var university by remember(existing?.id) { mutableStateOf(existing?.university.orEmpty()) }
    var college by remember(existing?.id) { mutableStateOf(existing?.college.orEmpty()) }
    var department by remember(existing?.id) { mutableStateOf(existing?.department.orEmpty()) }
    var degreeLevel by remember(existing?.id) { mutableStateOf(existing?.degreeEnum() ?: DegreeLevel.MASTER) }
    var discipline by remember(existing?.id) { mutableStateOf(existing?.disciplineEnum() ?: DisciplineCategory.LAW) }
    var fineSpecialty by remember(existing?.id) { mutableStateOf(existing?.fineSpecialty.orEmpty()) }
    var language by remember(existing?.id) { mutableStateOf(existing?.languageEnum() ?: ResearchLanguage.ARABIC) }
    var approvedGuide by remember(existing?.id) { mutableStateOf(existing?.approvedGuideName.orEmpty()) }

    LaunchedEffect(existing) {
        if (existing != null && displayName.isEmpty()) {
            displayName = existing.displayName
            university = existing.university.orEmpty()
            college = existing.college.orEmpty()
            department = existing.department.orEmpty()
            degreeLevel = existing.degreeEnum()
            discipline = existing.disciplineEnum()
            fineSpecialty = existing.fineSpecialty.orEmpty()
            language = existing.languageEnum()
            approvedGuide = existing.approvedGuideName.orEmpty()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("ملف الباحث الأكاديمي") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "يُستخدم هذا الملف لتخصيص الإعدادات الأكاديمية لمشاريعك، دون طلب أي بيانات شخصية غير لازمة.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }

                if (errorMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (feedbackMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = feedbackMessage,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("الاسم المعتمد في المشروع البحثي *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input")
                )

                OutlinedTextField(
                    value = university,
                    onValueChange = { university = it },
                    label = { Text("الجامعة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = college,
                        onValueChange = { college = it },
                        label = { Text("الكلية أو المعهد") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = department,
                        onValueChange = { department = it },
                        label = { Text("القسم أو الاختصاص") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("الدرجة العلمية", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DegreeLevel.entries.forEach { level ->
                        FilterChip(
                            selected = degreeLevel == level,
                            onClick = { degreeLevel = level },
                            label = { Text(level.labelAr) }
                        )
                    }
                }

                Text("التخصص الأساسي", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DisciplineCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = discipline == cat,
                            onClick = { discipline = cat },
                            label = { Text(cat.labelAr) }
                        )
                    }
                }

                OutlinedTextField(
                    value = fineSpecialty,
                    onValueChange = { fineSpecialty = it },
                    label = { Text("التخصص الدقيق (مثل: القانون الخاص / الفقه المالكي)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("لغة البحث", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ResearchLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = language == lang,
                            onClick = { language = lang },
                            label = { Text(lang.labelAr) }
                        )
                    }
                }

                var guideMenuExpanded by remember { mutableStateOf(false) }
                val guideOptions = remember(availableApprovedGuides, approvedGuide) {
                    (availableApprovedGuides + listOfNotNull(approvedGuide.takeIf { it.isNotBlank() }))
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                }

                ExposedDropdownMenuBox(
                    expanded = guideMenuExpanded,
                    onExpandedChange = { guideMenuExpanded = !guideMenuExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = approvedGuide.ifBlank { "اختر دليلاً جامعياً معتمداً" },
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("دليل الباحث المعتمد") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = guideMenuExpanded)
                        },
                        supportingText = if (availableApprovedGuides.isEmpty()) {
                            {
                                Text("لا توجد أدلة جامعية مرفوعة ومعتمدة بعد؛ ارفع الدليل واعتمد قواعده من وحدة «دليل الباحث».")
                            }
                        } else null,
                        singleLine = true,
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("profile_approved_guide_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = guideMenuExpanded,
                        onDismissRequest = { guideMenuExpanded = false },
                        modifier = Modifier.testTag("profile_approved_guide_menu")
                    ) {
                        if (approvedGuide.isNotBlank()) {
                            DropdownMenuItem(
                                text = { Text("بدون دليل محدد") },
                                onClick = {
                                    approvedGuide = ""
                                    guideMenuExpanded = false
                                },
                                modifier = Modifier.testTag("profile_approved_guide_clear_option")
                            )
                        }
                        if (guideOptions.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("لا توجد أدلة معتمدة متاحة حالياً") },
                                onClick = { guideMenuExpanded = false },
                                enabled = false
                            )
                        } else {
                            guideOptions.forEachIndexed { index, title ->
                                DropdownMenuItem(
                                    text = { Text(title) },
                                    onClick = {
                                        approvedGuide = title
                                        guideMenuExpanded = false
                                    },
                                    modifier = Modifier.testTag("profile_approved_guide_option_$index")
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        onSaveProfile(
                            displayName,
                            university,
                            college,
                            department,
                            degreeLevel,
                            discipline,
                            fineSpecialty,
                            language,
                            approvedGuide
                        )
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_profile_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(4.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("حفظ ملف الباحث")
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                OutlinedButton(
                    onClick = onOpenAiSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_ai_settings_from_profile")
                ) {
                    Icon(Icons.Default.VpnKey, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.padding(4.dp))
                    Text("إعدادات الذكاء الاصطناعي ومفاتيح API")
                }

                OutlinedButton(
                    onClick = {
                        signOutResearcher(
                            credentialManager = credentialManager,
                            scope = scope,
                            context = context
                        )
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(modifier = Modifier.padding(4.dp))
                    Text("تسجيل الخروج من الحساب")
                }
            }
        }
    }
}
