package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.ResearchRepository
import com.example.domain.model.DegreeLevel
import com.example.domain.model.DisciplineCategory
import com.example.domain.model.GuideExtractionStatus
import com.example.domain.model.ProjectStatus
import com.example.domain.model.ResearchLanguage
import com.example.domain.model.ResearchProject
import com.example.domain.model.ResearcherProfile
import com.example.domain.model.RuleApprovalStatus
import com.example.domain.model.TitleStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: ResearchRepository,
    private val currentUserId: String
) : ViewModel() {

    val profileState: StateFlow<UiState<ResearcherProfile?>> =
        repository.observeProfile(currentUserId)
            .asUiStateFlow(viewModelScope, TAG, "تعذر تحميل ملف الباحث.")

    val projectsState: StateFlow<UiState<List<ResearchProject>>> =
        repository.observeProjects(currentUserId)
            .asUiStateFlow(viewModelScope, TAG, "تعذر تحميل قائمة المشاريع البحثية.")

    @OptIn(ExperimentalCoroutinesApi::class)
    val approvedGuideTitles: StateFlow<List<String>> =
        repository.observeProjects(currentUserId)
            .flatMapLatest { projects ->
                if (projects.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    combine(
                        projects.map { project ->
                            combine(
                                repository.observeUniversityGuides(currentUserId, project.id)
                                    .catch { emit(emptyList()) },
                                repository.observeExtractedGuideRules(currentUserId, project.id)
                                    .catch { emit(emptyList()) },
                                repository.observeGuideRules(currentUserId, project.id)
                                    .catch { emit(emptyList()) }
                            ) { guides, extractedRules, legacyRules ->
                                val approvedIds = extractedRules
                                    .filter { it.approvalEnum() == RuleApprovalStatus.APPROVED }
                                    .map { it.guideId }
                                    .toSet()
                                val approvedDocTitles = guides
                                    .filter { guide ->
                                        guide.statusEnum() !in setOf(
                                            GuideExtractionStatus.QUEUED,
                                            GuideExtractionStatus.EXTRACTING,
                                            GuideExtractionStatus.FAILED
                                        ) && guide.resolvedGuideId() in approvedIds
                                    }
                                    .map { it.title.trim() }
                                val legacyTitles = legacyRules
                                    .filter { it.confirmedByResearcher }
                                    .map { it.guideName.trim() }
                                (approvedDocTitles + legacyTitles).filter { it.isNotEmpty() }
                            }
                        }
                    ) { perProject ->
                        perProject.flatMap { it }.distinct().sorted()
                    }
                }
            }
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun clearMessages() {
        _feedbackMessage.value = null
        _errorMessage.value = null
    }

    fun saveProfile(
        displayName: String,
        university: String,
        college: String,
        department: String,
        degreeLevel: DegreeLevel,
        discipline: DisciplineCategory,
        fineSpecialty: String,
        researchLanguage: ResearchLanguage,
        approvedGuideName: String,
        onSuccess: () -> Unit = {}
    ) {
        val cleanName = displayName.trim()
        if (cleanName.isEmpty() || cleanName.length > 80) {
            _errorMessage.value = "يرجى إدخال اسم الباحث (بين 1 و80 حرفاً)."
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            _errorMessage.value = null
            val profile = ResearcherProfile(
                userId = currentUserId,
                displayName = cleanName,
                university = university.trim(),
                college = college.trim(),
                department = department.trim(),
                degreeLevel = degreeLevel.name,
                discipline = discipline.name,
                fineSpecialty = fineSpecialty.trim(),
                researchLanguage = researchLanguage.name,
                approvedGuideName = approvedGuideName.trim()
            )
            repository.saveProfile(currentUserId, profile)
                .onSuccess {
                    _feedbackMessage.value = "تم حفظ ملف الباحث الأكاديمي بنجاح."
                    onSuccess()
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "تعذر حفظ ملف الباحث."
                }
            _isSaving.value = false
        }
    }

    fun createProject(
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
        initialPrimarySources: String,
        onCreated: (String) -> Unit
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.length < 2 || cleanTitle.length > 240) {
            _errorMessage.value = "عنوان البحث يجب أن يكون بين حرفين و240 حرفاً."
            return
        }
        val cleanMethodology = primaryMethodology.trim()
        if (cleanMethodology.isEmpty() || cleanMethodology.length > 120) {
            _errorMessage.value = "يرجى تحديد المنهج الرئيسي للبحث."
            return
        }
        val secondaryList = secondaryMethodologiesRaw
            .split("،", ",", "\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(6)

        viewModelScope.launch {
            _isSaving.value = true
            _errorMessage.value = null
            val project = ResearchProject(
                userId = currentUserId,
                title = cleanTitle,
                titleStatus = titleStatus.name,
                degreeLevel = degreeLevel.name,
                discipline = discipline.name,
                subDiscipline = subDiscipline.trim().ifEmpty { null },
                legalSystemOrMadhhab = legalSystemOrMadhhab.trim().ifEmpty { null },
                university = university.trim().ifEmpty { null },
                college = college.trim().ifEmpty { null },
                department = department.trim().ifEmpty { null },
                researchTopic = researchTopic.trim(),
                initialProblematic = initialProblematic.trim(),
                temporalScope = temporalScope.trim().ifEmpty { null },
                spatialScope = spatialScope.trim().ifEmpty { null },
                primaryMethodology = cleanMethodology,
                secondaryMethodologies = secondaryList,
                language = language.name,
                initialPrimarySources = initialPrimarySources.trim().ifEmpty { null },
                status = ProjectStatus.PLANNING.name
            )
            repository.createProject(currentUserId, project)
                .onSuccess { projectId ->
                    _feedbackMessage.value = "تم إنشاء المشروع البحثي بنجاح."
                    onCreated(projectId)
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "تعذر إنشاء المشروع البحثي."
                }
            _isSaving.value = false
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.deleteProject(currentUserId, projectId)
                .onSuccess {
                    _feedbackMessage.value = "تم حذف المشروع البحثي."
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "تعذر حذف المشروع."
                }
            _isSaving.value = false
        }
    }

    private companion object {
        const val TAG = "MainViewModel"
    }
}
