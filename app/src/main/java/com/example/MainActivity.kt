package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.firebase.LocalAuthSession
import com.example.core.firebase.authStateFlow
import com.example.core.firebase.configureAppCheck
import com.example.core.firebase.isFirebaseConfigured
import com.example.data.ai.AIConfigManager
import com.example.data.ai.AIEngineFactory
import com.example.data.guides.GuideDocumentProcessor
import com.example.data.guides.LocalGuideStorage
import com.example.data.repository.InMemoryResearchRepository
import com.example.data.repository.ResearchRepository
import com.example.data.sources.LocalSourceStorage
import com.example.data.sources.SourceDocumentProcessor
import com.example.ui.screens.AISettingsModule
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreateProjectScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.WorkspaceModule
import com.example.ui.screens.WorkspaceShell
import com.example.ui.state.MainViewModel
import com.example.ui.state.UiState
import com.example.ui.state.WorkspaceViewModel
import com.example.ui.theme.RasheedTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must run before setContent, ViewModels, or any Firebase operation.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            RasheedTheme {
                AppContent()
            }
        }
    }
}

private object RasheedRoutes {
    const val DASHBOARD = "dashboard"
    const val PROFILE = "profile"
    const val CREATE_PROJECT = "create_project"
    const val AI_SETTINGS = "ai_settings"
    const val WORKSPACE = "workspace/{projectId}/{module}"

    fun workspace(projectId: String, module: WorkspaceModule): String =
        "workspace/$projectId/${module.name}"
}

@Composable
fun AppContent(auth: FirebaseAuth? = null) {
    val context = LocalContext.current
    val firebaseReady = remember(context, auth) {
        auth != null || isFirebaseConfigured(context)
    }

    if (firebaseReady) {
        val resolvedAuth = remember(auth) { auth ?: Firebase.auth }
        val currentUser by resolvedAuth.authStateFlow()
            .collectAsStateWithLifecycle(initialValue = resolvedAuth.currentUser)
        val user = currentUser

        if (user == null) {
            AuthScreen(onAuthSuccess = {})
        } else {
            key(user.uid) {
                AuthenticatedRasheedApp(currentUserId = user.uid, useFirebase = true)
            }
        }
    } else {
        val localUserId by LocalAuthSession.currentUserId.collectAsStateWithLifecycle()
        val userId = localUserId

        if (userId == null) {
            AuthScreen(onAuthSuccess = {})
        } else {
            key(userId) {
                AuthenticatedRasheedApp(currentUserId = userId, useFirebase = false)
            }
        }
    }
}

@Composable
private fun AuthenticatedRasheedApp(currentUserId: String, useFirebase: Boolean) {
    val navController = rememberNavController()
    val mainViewModel: MainViewModel = viewModel(
        key = "main_${useFirebase}_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val repo = if (useFirebase) ResearchRepository(app) else InMemoryResearchRepository.shared
                MainViewModel(
                    repository = repo,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val profileState by mainViewModel.profileState.collectAsStateWithLifecycle()
    val projectsState by mainViewModel.projectsState.collectAsStateWithLifecycle()
    val approvedGuideTitles by mainViewModel.approvedGuideTitles.collectAsStateWithLifecycle()
    val isSaving by mainViewModel.isSaving.collectAsStateWithLifecycle()
    val feedbackMessage by mainViewModel.feedbackMessage.collectAsStateWithLifecycle()
    val errorMessage by mainViewModel.errorMessage.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = RasheedRoutes.DASHBOARD
    ) {
        composable(RasheedRoutes.DASHBOARD) {
            DashboardScreen(
                profileState = profileState,
                projectsState = projectsState,
                onOpenProfile = {
                    mainViewModel.clearMessages()
                    navController.navigate(RasheedRoutes.PROFILE)
                },
                onOpenAiSettings = {
                    navController.navigate(RasheedRoutes.AI_SETTINGS)
                },
                onCreateProject = {
                    mainViewModel.clearMessages()
                    navController.navigate(RasheedRoutes.CREATE_PROJECT)
                },
                onOpenProject = { projectId, module ->
                    navController.navigate(RasheedRoutes.workspace(projectId, module))
                },
                onDeleteProject = { projectId ->
                    mainViewModel.deleteProject(projectId)
                }
            )
        }

        composable(RasheedRoutes.PROFILE) {
            LaunchedEffect(Unit) { mainViewModel.clearMessages() }
            ProfileScreen(
                profileState = profileState,
                availableApprovedGuides = approvedGuideTitles,
                isSaving = isSaving,
                errorMessage = errorMessage,
                feedbackMessage = feedbackMessage,
                onSaveProfile = { name, univ, coll, dept, deg, disc, fine, lang, guide ->
                    mainViewModel.saveProfile(name, univ, coll, dept, deg, disc, fine, lang, guide)
                },
                onOpenAiSettings = {
                    navController.navigate(RasheedRoutes.AI_SETTINGS)
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(RasheedRoutes.AI_SETTINGS) {
            AISettingsModule(
                onBack = { navController.popBackStack() }
            )
        }

        composable(RasheedRoutes.CREATE_PROJECT) {
            LaunchedEffect(Unit) { mainViewModel.clearMessages() }
            val profile = (profileState as? UiState.Success)?.data
            CreateProjectScreen(
                profile = profile,
                isSaving = isSaving,
                errorMessage = errorMessage,
                onCreateProject = { title, titleStatus, deg, disc, subDisc, sys, univ, coll, dept, topic, prob, temp, spat, prim, sec, lang, src ->
                    mainViewModel.createProject(
                        title, titleStatus, deg, disc, subDisc, sys, univ, coll, dept,
                        topic, prob, temp, spat, prim, sec, lang, src
                    ) { createdProjectId ->
                        navController.navigate(
                            RasheedRoutes.workspace(createdProjectId, WorkspaceModule.OVERVIEW)
                        ) {
                            popUpTo(RasheedRoutes.DASHBOARD)
                        }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = RasheedRoutes.WORKSPACE,
            arguments = listOf(
                navArgument("projectId") { type = NavType.StringType },
                navArgument("module") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val projectId = backStackEntry.arguments?.getString("projectId").orEmpty()
            val moduleName = backStackEntry.arguments?.getString("module").orEmpty()
            val initialModule = remember(moduleName) {
                WorkspaceModule.entries.firstOrNull { it.name == moduleName }
                    ?: WorkspaceModule.OVERVIEW
            }

            val workspaceContext = LocalContext.current
            var activeProvider by remember(workspaceContext) {
                mutableStateOf(AIConfigManager(workspaceContext).providerEnum)
            }
            DisposableEffect(backStackEntry, workspaceContext) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        activeProvider = AIConfigManager(workspaceContext).providerEnum
                    }
                }
                backStackEntry.lifecycle.addObserver(observer)
                onDispose {
                    backStackEntry.lifecycle.removeObserver(observer)
                }
            }

            val workspaceViewModel: WorkspaceViewModel = viewModel(
                key = "ws_${useFirebase}_${currentUserId}_${projectId}_${activeProvider.code}",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val aiService = AIEngineFactory.createService(app)
                        val guideStorage = LocalGuideStorage(app)
                        val guideProcessor = GuideDocumentProcessor(
                            appContext = app,
                            storage = guideStorage,
                            aiService = aiService
                        )
                        val sourceStorage = LocalSourceStorage(app)
                        val sourceProcessor = SourceDocumentProcessor(
                            appContext = app,
                            storage = sourceStorage,
                            aiService = aiService
                        )
                        val repo = if (useFirebase) ResearchRepository(app) else InMemoryResearchRepository.shared
                        WorkspaceViewModel(
                            repository = repo,
                            aiService = aiService,
                            currentUserId = currentUserId,
                            projectId = projectId,
                            savedStateHandle = createSavedStateHandle(),
                            localGuideStorage = guideStorage,
                            guideDocumentProcessor = guideProcessor,
                            localSourceStorage = sourceStorage,
                            sourceDocumentProcessor = sourceProcessor
                        )
                    }
                }
            )

            WorkspaceShell(
                viewModel = workspaceViewModel,
                initialModule = initialModule,
                onOpenAiSettings = {
                    navController.navigate(RasheedRoutes.AI_SETTINGS)
                },
                onExitWorkspace = { navController.popBackStack() }
            )
        }
    }
}

