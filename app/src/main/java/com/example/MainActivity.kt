package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.ai.configureAppCheck
import com.example.core.ai.isFirebaseCloudConfigured
import com.example.core.auth.SessionManager
import com.example.core.database.BbmProfDatabase
import com.example.core.designsystem.BbmNavy
import com.example.core.designsystem.BbmProfTheme
import com.example.core.designsystem.BbmTeal
import com.example.data.repository.BbmProfRepository
import com.example.data.repository.DualPedagogicalAiRepository
import com.example.feature.auth.PhoneAuthScreen
import com.example.feature.dashboard.DashboardScreen
import com.example.feature.documents.DocumentsScreen
import com.example.feature.editor.EditorScreen
import com.example.feature.generator.GeneratorScreen
import com.example.feature.library.LibraryScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.slideshow.SlideshowScreen
import com.example.feature.templates.TemplatesScreen
import com.example.feature.welcome.WelcomeDuaDialog

private object Routes {
    const val DASHBOARD = "dashboard"
    const val LIBRARY = "library"
    const val GENERATOR = "generator"
    const val DOCUMENTS = "documents"
    const val TEMPLATES = "templates"
    const val SETTINGS = "settings"
    const val EDITOR = "editor/{docId}"
    const val SLIDESHOW = "slideshow/{docId}"

    fun editor(docId: String): String = "editor/$docId"
    fun slideshow(docId: String): String = "slideshow/$docId"
}

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val bottomTabs = listOf(
    NavTab(Routes.DASHBOARD, "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home),
    NavTab(Routes.LIBRARY, "المكتبة", Icons.Filled.LibraryBooks, Icons.Outlined.LibraryBooks),
    NavTab(Routes.GENERATOR, "توليد", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavTab(Routes.DOCUMENTS, "الوثائق", Icons.Filled.Description, Icons.Outlined.Description),
    NavTab(Routes.TEMPLATES, "القوالب", Icons.Filled.Layers, Icons.Outlined.Layers),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val db = BbmProfDatabase.getInstance(applicationContext)
        val isCloudAiReady = isFirebaseCloudConfigured(applicationContext)
        val repository = BbmProfRepository(
            dao = db.dao(),
            aiRepository = DualPedagogicalAiRepository(isLiveGeminiEnabled = isCloudAiReady),
        )
        val sessionManager = SessionManager(applicationContext)

        setContent {
            BbmProfTheme {
                val vm: BbmProfViewModel = viewModel(
                    factory = BbmProfViewModel.Factory(repository, sessionManager),
                )
                BbmProfRoot(viewModel = vm)
            }
        }
    }
}

@Composable
private fun BbmProfRoot(viewModel: BbmProfViewModel) {
    val activeTeacherId by viewModel.activeTeacherId.collectAsStateWithLifecycle()
    val allProfiles by viewModel.allProfiles.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showWelcomeDua by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (activeTeacherId.isNullOrBlank()) {
        PhoneAuthScreen(
            existingProfiles = allProfiles,
            subjects = uiState.subjects,
            snackbarHostState = snackbarHostState,
            onSignIn = { authMethod, identifier, subjectId, subjectName, fullName, schoolName, directorate, onError ->
                viewModel.signInWithAccount(
                    authMethod = authMethod,
                    rawIdentifier = identifier,
                    primarySubjectId = subjectId,
                    primarySubjectName = subjectName,
                    fullName = fullName,
                    schoolName = schoolName,
                    directorate = directorate,
                    onError = onError,
                )
            },
        )
    } else {
        key(activeTeacherId) {
            BbmProfApp(
                viewModel = viewModel,
                snackbarHostState = snackbarHostState,
            )
        }
    }

    if (showWelcomeDua) {
        WelcomeDuaDialog(
            onDismiss = { showWelcomeDua = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BbmProfApp(
    viewModel: BbmProfViewModel,
    snackbarHostState: SnackbarHostState,
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val guardResult by viewModel.guardResult.collectAsStateWithLifecycle()
    val previewChunks by viewModel.previewChunks.collectAsStateWithLifecycle()
    val generatorState by viewModel.generatorState.collectAsStateWithLifecycle()
    val selectedDocType by viewModel.selectedGeneratorDocType.collectAsStateWithLifecycle()
    val generationMode by viewModel.generationMode.collectAsStateWithLifecycle()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.DASHBOARD
    val showTopLevelChrome = currentRoute in bottomTabs.map { it.route }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 700.dp

    val navigateTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(Routes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val topTitle = when (currentRoute) {
        Routes.DASHBOARD -> "bbm-prof"
        Routes.LIBRARY -> "المكتبة المرجعية"
        Routes.GENERATOR -> "مولد الوثائق"
        Routes.DOCUMENTS -> "وثائقي البيداغوجية"
        Routes.TEMPLATES -> "القوالب والمشاركات"
        else -> "bbm-prof"
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            if (showTopLevelChrome) {
                CenterAlignedTopAppBar(
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = BbmNavy,
                    ),
                    title = {
                        Text(
                            text = topTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { navController.navigate(Routes.SETTINGS) },
                            modifier = Modifier.testTag("top_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "الإعدادات",
                                tint = BbmNavy,
                            )
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (showTopLevelChrome && !useNavRail) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    bottomTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTab(tab.route) },
                            modifier = Modifier.testTag("nav_${tab.route}"),
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                )
                            },
                            label = { Text(tab.label, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = BbmTeal,
                                selectedTextColor = BbmNavy,
                                indicatorColor = BbmTeal.copy(alpha = 0.14f),
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (showTopLevelChrome && useNavRail) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                    bottomTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTab(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                )
                            },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.DASHBOARD,
                    modifier = if (showTopLevelChrome) {
                        Modifier.widthIn(max = 760.dp).fillMaxSize()
                    } else {
                        Modifier.fillMaxSize()
                    },
                ) {
                    composable(Routes.DASHBOARD) {
                        DashboardScreen(
                            uiState = uiState,
                            onNewDoc = { type ->
                                viewModel.selectGeneratorDocType(type)
                                navigateTab(Routes.GENERATOR)
                            },
                            onOpenLibrary = { navigateTab(Routes.LIBRARY) },
                            onOpenDocuments = { navigateTab(Routes.DOCUMENTS) },
                            onOpenTemplates = { navigateTab(Routes.TEMPLATES) },
                            onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                            onOpenEditor = { docId -> navController.navigate(Routes.editor(docId)) },
                            onSyncChild = { viewModel.syncChildWithParent(it) },
                        )
                    }

                    composable(Routes.LIBRARY) {
                        LibraryScreen(
                            uiState = uiState,
                            onSearchChunks = { query ->
                                viewModel.searchChunks(query, uiState.referenceDocuments, uiState.chunks)
                            },
                            onAddReference = viewModel::addReferenceDocument,
                            onToggleActive = viewModel::toggleReferenceActive,
                            onDeleteReference = viewModel::deleteReference,
                            onImportLevelPack = viewModel::importStarterPackForCurrentTeacher,
                        )
                    }

                    composable(Routes.GENERATOR) {
                        GeneratorScreen(
                            uiState = uiState,
                            selectedDocType = selectedDocType,
                            generationMode = generationMode,
                            guardResult = guardResult,
                            previewChunks = previewChunks,
                            generatorState = generatorState,
                            onSelectDocType = viewModel::selectGeneratorDocType,
                            onSelectMode = viewModel::setGenerationMode,
                            onRefreshContext = { subjectId, levelId, year, query, selectedRefIds ->
                                viewModel.refreshGeneratorContext(
                                    subjectId = subjectId,
                                    levelId = levelId,
                                    academicYear = year,
                                    query = query,
                                    selectedReferenceIds = selectedRefIds,
                                )
                            },
                            onUploadReference = { title, subjectId, levelId, year, docType, sourceFormat, sectionTitle, contentText, pageNumber, onCreated ->
                                viewModel.addReferenceDocument(
                                    title = title,
                                    subjectId = subjectId,
                                    levelId = levelId,
                                    academicYear = year,
                                    docType = docType,
                                    sourceFormat = sourceFormat,
                                    sectionTitle = sectionTitle,
                                    contentText = contentText,
                                    pageNumber = pageNumber,
                                    onCreated = onCreated,
                                )
                            },
                            onUploadTemplate = { name, description, docType, format, onCreated ->
                                viewModel.addCustomTemplate(
                                    name = name,
                                    description = description,
                                    docType = docType,
                                    format = format,
                                    isShared = false,
                                    onCreated = onCreated,
                                )
                            },
                            onShowMessage = viewModel::emitMessage,
                            onImportOfficialPack = viewModel::importStarterPackForCurrentTeacher,
                            onGenerate = { request ->
                                viewModel.generateDocument(request) { newDocId ->
                                    navController.navigate(Routes.editor(newDocId))
                                }
                            },
                            onGoToLibrary = { navigateTab(Routes.LIBRARY) },
                        )
                    }

                    composable(Routes.DOCUMENTS) {
                        DocumentsScreen(
                            uiState = uiState,
                            onOpenEditor = { docId -> navController.navigate(Routes.editor(docId)) },
                            onSyncChild = viewModel::syncChildWithParent,
                            onDeleteDocument = viewModel::deleteDocument,
                        )
                    }

                    composable(Routes.TEMPLATES) {
                        TemplatesScreen(
                            uiState = uiState,
                            onAddTemplate = viewModel::addCustomTemplate,
                            onDeleteTemplate = viewModel::deleteCustomTemplate,
                            onDeleteShare = viewModel::deleteShare,
                        )
                    }

                    composable(Routes.SETTINGS) {
                        val context = androidx.compose.ui.platform.LocalContext.current
                        SettingsScreen(
                            profile = uiState.profile,
                            subjects = uiState.subjects,
                            refsCount = uiState.referenceDocuments.size,
                            docsCount = uiState.pedagogicalDocuments.size,
                            onBack = { navController.popBackStack() },
                            onSaveProfile = viewModel::saveProfile,
                            onImportStarterPack = viewModel::importStarterPackForCurrentTeacher,
                            onExportBackupUri = { uri -> viewModel.exportBackupToUri(context, uri) },
                            onReadBackupUri = { uri, cb -> viewModel.readBackupBundleFromUri(context, uri, cb) },
                            onConfirmRestoreBackup = viewModel::confirmRestoreBackup,
                            onSignOut = viewModel::signOut,
                            onDeleteAccount = { viewModel.deleteCurrentAccount(context) },
                            onResetDemoData = viewModel::resetStarterAccountData,
                        )
                    }

                    composable(
                        route = Routes.EDITOR,
                        arguments = listOf(navArgument("docId") { type = NavType.StringType }),
                    ) { entry ->
                        val docId = entry.arguments?.getString("docId").orEmpty()
                        val doc = uiState.pedagogicalDocuments.firstOrNull { it.id == docId }
                        EditorScreen(
                            document = doc,
                            allDocuments = uiState.pedagogicalDocuments,
                            profile = uiState.profile,
                            onBack = { navController.popBackStack() },
                            onUpdateLesson = viewModel::updateLessonContent,
                            onUpdateGroupSheet = viewModel::updateGroupSheetContent,
                            onUpdatePresentation = viewModel::updatePresentationContent,
                            onSyncChild = viewModel::syncChildWithParent,
                            onShareCommunity = { d, target -> viewModel.shareDocument(d, target, isCommunity = true) },
                            onOpenSlideshow = { targetDocId -> navController.navigate(Routes.slideshow(targetDocId)) },
                            onNotify = viewModel::emitMessage,
                        )
                    }

                    composable(
                        route = Routes.SLIDESHOW,
                        arguments = listOf(navArgument("docId") { type = NavType.StringType }),
                    ) { entry ->
                        val docId = entry.arguments?.getString("docId").orEmpty()
                        val doc = uiState.pedagogicalDocuments.firstOrNull { it.id == docId }
                        SlideshowScreen(
                            document = doc,
                            profile = uiState.profile,
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
            }
        }
    }
    }
}
