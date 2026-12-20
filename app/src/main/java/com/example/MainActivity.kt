package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.AppDatabase
import com.example.data.db.ThemeRepository
import com.example.data.mtz.MtzArchiveEngine
import com.example.data.platform.ThemeManagerBridge
import com.example.ui.MtzViewModel
import com.example.ui.StudioPhase
import com.example.ui.StudioTab
import com.example.ui.components.WallpaperApplyDialog
import com.example.ui.components.XmlViewerSheet
import com.example.ui.screens.GuideScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.MtzStudioTheme
import com.example.ui.theme.MtzTheme
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: MtzViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val db = AppDatabase.getDatabase(applicationContext)
        val repository = ThemeRepository(db.themeDao())
        val archiveEngine = MtzArchiveEngine(applicationContext)
        val bridge = ThemeManagerBridge(applicationContext)
        val factory = MtzViewModel.Factory(application, repository, archiveEngine, bridge)
        viewModel = ViewModelProvider(this, factory)[MtzViewModel::class.java]

        handleIncomingIntent(intent)

        setContent {
            MtzStudioTheme {
                MtzStudioApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val uri = intent.data ?: return
            viewModel.importMtzUri(uri)
        }
    }
}

private data class NavDestination(
    val tab: StudioTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
private fun MtzStudioApp(viewModel: MtzViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val savedThemes by viewModel.savedThemes.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val openMtzLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importMtzUri(uri)
        }
    }

    val exportMtzLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { destUri ->
        viewModel.completeExport(destUri)
    }

    LaunchedEffect(uiState.pendingExportPath, uiState.pendingExportFileName) {
        val fileName = uiState.pendingExportFileName
        if (uiState.pendingExportPath != null && fileName != null) {
            exportMtzLauncher.launch(fileName)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Back handling for modals, sub-tabs, and conversion states
    val canHandleBack = uiState.xmlViewer != null ||
        uiState.selectedWallpaperPath != null ||
        uiState.themeToDelete != null ||
        uiState.activeTab != StudioTab.STUDIO ||
        uiState.phase is StudioPhase.Inspecting ||
        uiState.phase is StudioPhase.Converted ||
        uiState.phase is StudioPhase.Error

    BackHandler(enabled = canHandleBack) {
        when {
            uiState.themeToDelete != null -> viewModel.cancelDeleteTheme()
            uiState.xmlViewer != null -> viewModel.closeXmlViewer()
            uiState.selectedWallpaperPath != null -> viewModel.closeWallpaperSheet()
            uiState.activeTab != StudioTab.STUDIO -> viewModel.selectTab(StudioTab.STUDIO)
            uiState.phase is StudioPhase.Inspecting ||
                uiState.phase is StudioPhase.Converted ||
                uiState.phase is StudioPhase.Error -> viewModel.resetStudio()
        }
    }

    val destinations = remember {
        listOf(
            NavDestination(
                tab = StudioTab.STUDIO,
                labelRes = R.string.nav_studio,
                selectedIcon = Icons.Rounded.AutoFixHigh,
                unselectedIcon = Icons.Outlined.AutoFixHigh,
                testTag = "nav_tab_studio"
            ),
            NavDestination(
                tab = StudioTab.LIBRARY,
                labelRes = R.string.nav_library,
                selectedIcon = Icons.Rounded.FolderCopy,
                unselectedIcon = Icons.Outlined.FolderCopy,
                testTag = "nav_tab_library"
            ),
            NavDestination(
                tab = StudioTab.GUIDE,
                labelRes = R.string.nav_guide,
                selectedIcon = Icons.AutoMirrored.Rounded.MenuBook,
                unselectedIcon = Icons.AutoMirrored.Outlined.MenuBook,
                testTag = "nav_tab_guide"
            )
        )
    }

    val launchPicker = {
        openMtzLauncher.launch(arrayOf("*/*"))
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useRail = maxWidth >= 640.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(14.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MtzTheme.extended.borderSubtle
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars,
                            tonalElevation = 0.dp
                        ) {
                            destinations.forEach { dest ->
                                val selected = uiState.activeTab == dest.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(dest.tab) },
                                    modifier = Modifier.testTag(dest.testTag),
                                    icon = {
                                        val iconVector = if (selected) dest.selectedIcon else dest.unselectedIcon
                                        if (dest.tab == StudioTab.LIBRARY && savedThemes.isNotEmpty()) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(
                                                        containerColor = MaterialTheme.colorScheme.primary,
                                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                                    ) {
                                                        Text(savedThemes.size.toString())
                                                    }
                                                }
                                            ) {
                                                Icon(iconVector, contentDescription = null)
                                            }
                                        } else {
                                            Icon(iconVector, contentDescription = null)
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.statusBars,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        StudioBrandMark(modifier = Modifier.padding(vertical = 16.dp))
                        destinations.forEach { dest ->
                            val selected = uiState.activeTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                modifier = Modifier.testTag(dest.testTag),
                                icon = {
                                    val iconVector = if (selected) dest.selectedIcon else dest.unselectedIcon
                                    Icon(iconVector, contentDescription = null)
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    if (!useRail) {
                        StudioTopBar()
                    }

                    when (uiState.activeTab) {
                        StudioTab.STUDIO -> StudioScreen(
                            phase = uiState.phase,
                            options = uiState.options,
                            deviceInfo = uiState.deviceInfo,
                            onPickMtz = launchPicker,
                            onLoadSample = viewModel::loadSampleMtz,
                            onUpdateProfile = viewModel::updateProfile,
                            onUpdateTitle = viewModel::updateTitle,
                            onUpdateAuthor = viewModel::updateAuthor,
                            onUpdateDesigner = viewModel::updateDesigner,
                            onUpdateVersion = viewModel::updateVersion,
                            onToggleOption = viewModel::toggleOption,
                            onToggleComponent = viewModel::toggleComponent,
                            onConvert = viewModel::convertCurrentTheme,
                            onOpenInThemeManager = viewModel::openInThemeManager,
                            onExportMtz = viewModel::prepareExport,
                            onShareMtz = viewModel::shareMtz,
                            onInspectXml = viewModel::openXmlViewer,
                            onSelectWallpaper = viewModel::openWallpaperSheet,
                            onReset = viewModel::resetStudio,
                            modifier = Modifier.weight(1f)
                        )

                        StudioTab.LIBRARY -> LibraryScreen(
                            themes = savedThemes,
                            query = uiState.libraryQuery,
                            onQueryChange = viewModel::updateLibraryQuery,
                            onOpenTheme = viewModel::openSavedThemeInStudio,
                            onOpenInManager = { entity ->
                                viewModel.openInThemeManager(entity.outputFilePath)
                            },
                            onExportTheme = { entity ->
                                viewModel.prepareExport(entity.outputFilePath, entity.outputFileName)
                            },
                            onDeleteTheme = viewModel::requestDeleteTheme,
                            onGoPickMtz = {
                                viewModel.selectTab(StudioTab.STUDIO)
                                launchPicker()
                            },
                            modifier = Modifier.weight(1f)
                        )

                        StudioTab.GUIDE -> GuideScreen(
                            deviceInfo = uiState.deviceInfo,
                            onOpenNativeManager = viewModel::openNativeThemeManagerApp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    // Modal Overlays
    uiState.xmlViewer?.let { xmlState ->
        XmlViewerSheet(
            state = xmlState,
            onDismiss = viewModel::closeXmlViewer,
            onCopy = viewModel::copyXmlToClipboard
        )
    }

    uiState.selectedWallpaperPath?.let { wpPath ->
        WallpaperApplyDialog(
            imagePath = wpPath,
            onDismiss = viewModel::closeWallpaperSheet,
            onApply = { target -> viewModel.applyWallpaper(wpPath, target) }
        )
    }

    uiState.themeToDelete?.let { theme ->
        AlertDialog(
            onDismissRequest = viewModel::cancelDeleteTheme,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Temayı Sil",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = "“${theme.title}” arşivden ve cihaz içi dönüştürülmüş dosyalardan kaldırılacak.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmDeleteTheme,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_theme_button")
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::cancelDeleteTheme,
                    modifier = Modifier.testTag("cancel_delete_theme_button")
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun StudioTopBar() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StudioBrandMark()
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Xiaomi / Redmi • MTZ Converter",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StudioBrandMark(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.secondary
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Layers,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(20.dp)
        )
    }
}
