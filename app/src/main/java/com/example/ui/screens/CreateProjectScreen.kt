package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearcherProfile
import com.example.domain.model.TitleStatus

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateProjectScreen(
    profile: ResearcherProfile?,
    isSaving: Boolean,
    errorMessage: String?,
    onCreateProject: (
        title: String,
        titleStatus: TitleStatus,
        degreeLevel: DegreeLevel,
        discipline: DisciplineCategory,
        subDiscipline: String,
        legalSystemOrMadhhab: String,
        university: String,
        college: String,
        department: String,
        researchTopic: String,
        initialProblematic: String,
        temporalScope: String,
        spatialScope: String,
        primaryMethodology: String,
        secondaryMethodologiesRaw: String,
        language: ResearchLanguage,
        initialPrimarySources: String
    ) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var title by remember { mutableStateOf("") }
    var titleStatus by remember { mutableStateOf(TitleStatus.TEMPORARY) }
    var degreeLevel by remember { mutableStateOf(profile?.degreeEnum() ?: DegreeLevel.MASTER) }
    var discipline by remember { mutableStateOf(profile?.disciplineEnum() ?: DisciplineCategory.LAW) }
    var subDiscipline by remember { mutableStateOf(profile?.fineSpecialty.orEmpty()) }
    var legalSystemOrMadhhab by remember {
        mutableStateOf(
            when (discipline) {
                DisciplineCategory.LAW -> "القانون التونسي"
                DisciplineCategory.ISLAMIC_STUDIES -> "الفقه المالكي"
                DisciplineCategory.COMPARATIVE -> "القانون التونسي والفقه المالكي"
            }
        )
    }
    var university by remember { mutableStateOf(profile?.university.orEmpty()) }
    var college by remember { mutableStateOf(profile?.college.orEmpty()) }
    var department by remember { mutableStateOf(profile?.department.orEmpty()) }
    var researchTopic by remember { mutableStateOf("") }
    var initialProblematic by remember { mutableStateOf("") }
    var temporalScope by remember { mutableStateOf("") }
    var spatialScope by remember { mutableStateOf("") }
    var primaryMethodology by remember {
        mutableStateOf(
            when (discipline) {
                DisciplineCategory.COMPARATIVE -> "المنهج المقارن"
                else -> "المنهج التحليلي"
            }
        )
    }
    var secondaryMethodologies by remember { mutableStateOf("المنهج الوصفي") }
    var language by remember { mutableStateOf(profile?.languageEnum() ?: ResearchLanguage.ARABIC) }
    var initialPrimarySources by remember { mutableStateOf("") }

    val suggestedMethodologies = listOf(
        "المنهج التحليلي",
        "المنهج المقارن",
        "المنهج الوصفي",
        "المنهج الاستقرائي",
        "المنهج الاستنباطي",
        "المنهج التاريخي"
    )

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("إنشاء مشروع بحثي جديد") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("create_project_back_button")) {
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
                modifier = Modifier.widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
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

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان البحث *") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_title_input")
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TitleStatus.entries.forEach { st ->
                        FilterChip(
                            selected = titleStatus == st,
                            onClick = { titleStatus = st },
                            label = { Text(st.labelAr) }
                        )
                    }
                }

                Text("الدرجة العلمية", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DegreeLevel.entries.forEach { deg ->
                        FilterChip(
                            selected = degreeLevel == deg,
                            onClick = { degreeLevel = deg },
                            label = { Text(deg.labelAr) }
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = degreeLevel.guidanceSummaryAr,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Text("التخصص العلمي", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DisciplineCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = discipline == cat,
                            onClick = {
                                discipline = cat
                                if (cat == DisciplineCategory.COMPARATIVE && primaryMethodology == "المنهج التحليلي") {
                                    primaryMethodology = "المنهج المقارن"
                                }
                                legalSystemOrMadhhab = when (cat) {
                                    DisciplineCategory.LAW -> "القانون التونسي"
                                    DisciplineCategory.ISLAMIC_STUDIES -> "الفقه المالكي"
                                    DisciplineCategory.COMPARATIVE -> "القانون التونسي والفقه المالكي"
                                }
                            },
                            label = { Text(cat.labelAr) },
                            modifier = Modifier.testTag("discipline_chip_${cat.name.lowercase()}")
                        )
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = discipline.focusSummaryAr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = subDiscipline,
                        onValueChange = { subDiscipline = it },
                        label = { Text("التخصص الدقيق") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = legalSystemOrMadhhab,
                        onValueChange = { legalSystemOrMadhhab = it },
                        label = { Text("النظام القانوني / المذهب المعتمد") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = university,
                        onValueChange = { university = it },
                        label = { Text("المؤسسة الجامعية") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = college,
                        onValueChange = { college = it },
                        label = { Text("الكلية / المعهد") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = department,
                    onValueChange = { department = it },
                    label = { Text("القسم") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = researchTopic,
                    onValueChange = { researchTopic = it },
                    label = { Text("موضوع البحث") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = initialProblematic,
                    onValueChange = { initialProblematic = it },
                    label = { Text("الإشكالية الأولية") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_problematic_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = temporalScope,
                        onValueChange = { temporalScope = it },
                        label = { Text("المجال الزمني (عند الاقتضاء)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = spatialScope,
                        onValueChange = { spatialScope = it },
                        label = { Text("المجال المكاني (عند الاقتضاء)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("المنهج الرئيسي والمناهج المساعدة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    suggestedMethodologies.forEach { m ->
                        FilterChip(
                            selected = primaryMethodology == m,
                            onClick = { primaryMethodology = m },
                            label = { Text(m) }
                        )
                    }
                }

                OutlinedTextField(
                    value = primaryMethodology,
                    onValueChange = { primaryMethodology = it },
                    label = { Text("المنهج الرئيسي *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = secondaryMethodologies,
                    onValueChange = { secondaryMethodologies = it },
                    label = { Text("المناهج المساعدة (مفصولة بفاصلة)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("لغة الرسالة", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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

                OutlinedTextField(
                    value = initialPrimarySources,
                    onValueChange = { initialPrimarySources = it },
                    label = { Text("المصادر الأولية المعتمدة (إن وجدت)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        onCreateProject(
                            title,
                            titleStatus,
                            degreeLevel,
                            discipline,
                            subDiscipline,
                            legalSystemOrMadhhab,
                            university,
                            college,
                            department,
                            researchTopic,
                            initialProblematic,
                            temporalScope,
                            spatialScope,
                            primaryMethodology,
                            secondaryMethodologies,
                            language,
                            initialPrimarySources
                        )
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("submit_create_project_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("إنشاء المشروع البحثي وفتح مساحة العمل")
                    }
                }
            }
        }
    }
}
