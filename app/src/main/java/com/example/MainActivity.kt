package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.ui.screens.DrawingPadScreen
import com.example.ui.screens.LanguagesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupHomeScreen
import com.example.ui.theme.AtifiyahTheme
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            val viewModel: MainViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            AtifiyahTheme(themeMode = settings.themeMode) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AtifiyahAppShell(viewModel = viewModel)
                }
            }
        }
    }
}

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_DESTINATIONS = listOf(
    NavDestination(AppTab.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    NavDestination(AppTab.LANGUAGES, R.string.nav_languages, Icons.Rounded.Language, Icons.Outlined.Language, "nav_languages"),
    NavDestination(AppTab.DRAW, R.string.nav_draw, Icons.Rounded.Draw, Icons.Outlined.Draw, "nav_draw"),
    NavDestination(AppTab.SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
)

@Composable
private fun AtifiyahAppShell(viewModel: MainViewModel) {
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val keyboards by viewModel.keyboards.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val imeStatus by viewModel.imeStatus.collectAsStateWithLifecycle()
    val analysisState by viewModel.analysisState.collectAsStateWithLifecycle()
    val analysisMode by viewModel.analysisMode.collectAsStateWithLifecycle()
    val selectedDrawKbId by viewModel.selectedDrawKeyboardId.collectAsStateWithLifecycle()
    val selectedDrawRowIdx by viewModel.selectedDrawRowIndex.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Refresh real Android IME enabled/default status whenever returning from System Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshImeStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(enabled = activeTab != AppTab.HOME) {
        viewModel.selectTab(AppTab.HOME)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        NAV_DESTINATIONS.forEach { dest ->
                            val selected = activeTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag)
                            )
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
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        NAV_DESTINATIONS.forEach { dest ->
                            val selected = activeTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    Crossfade(
                        targetState = activeTab,
                        animationSpec = tween(180),
                        label = "tab_crossfade"
                    ) { tab ->
                        when (tab) {
                            AppTab.HOME -> SetupHomeScreen(
                                imeStatus = imeStatus,
                                keyboards = keyboards,
                                settings = settings,
                                onRefreshStatus = { viewModel.refreshImeStatus() },
                                onSwitchActiveKeyboard = { viewModel.cycleActiveKeyboard() },
                                onOpenLanguages = { viewModel.selectTab(AppTab.LANGUAGES) },
                                onOpenDrawPad = { viewModel.selectTab(AppTab.DRAW) },
                                onShowMessage = { viewModel.emitMessage(it) }
                            )

                            AppTab.LANGUAGES -> LanguagesScreen(
                                keyboards = keyboards,
                                activeKeyboardId = settings.activeKeyboardId,
                                onAddKeyboard = { name, shortLabel, rows ->
                                    viewModel.addKeyboard(name, shortLabel, rows)
                                },
                                onUpdateKeyboard = { id, name, shortLabel, rows ->
                                    viewModel.updateKeyboard(id, name, shortLabel, rows)
                                },
                                onDeleteKeyboard = { viewModel.deleteKeyboard(it) },
                                onDuplicateKeyboard = { viewModel.duplicateKeyboard(it) },
                                onResetAtifiyah = { viewModel.resetAtifiyah() },
                                onSetActiveKeyboard = { viewModel.setActiveKeyboard(it) },
                                onOpenDrawPadFor = { kbId, rowIdx ->
                                    viewModel.openDrawPadForKeyboard(kbId, rowIdx)
                                }
                            )

                            AppTab.DRAW -> DrawingPadScreen(
                                keyboards = keyboards,
                                selectedKeyboardId = selectedDrawKbId,
                                selectedRowIndex = selectedDrawRowIdx,
                                analysisMode = analysisMode,
                                analysisState = analysisState,
                                onSelectTarget = { kbId, rowIdx ->
                                    viewModel.setDrawTarget(kbId, rowIdx)
                                },
                                onAnalysisModeChange = { viewModel.setAnalysisMode(it) },
                                onAnalyzeBitmap = { bmp -> viewModel.analyzeDrawing(bmp) },
                                onClearAnalysis = { viewModel.clearAnalysis() },
                                onAddSymbol = { sym, kbId, rowIdx ->
                                    viewModel.addSymbolToTargetKeyboard(sym, kbId, rowIdx)
                                },
                                onShowMessage = { viewModel.emitMessage(it) }
                            )

                            AppTab.SETTINGS -> SettingsScreen(
                                settings = settings,
                                onThemeModeChange = { viewModel.setThemeMode(it) },
                                onHapticChange = { viewModel.setHapticFeedback(it) },
                                onSoundChange = { viewModel.setSoundFeedback(it) },
                                onPreviewChange = { viewModel.setShowKeyPreview(it) },
                                onKeyHeightChange = { viewModel.setKeyHeightMode(it) },
                                onDefaultAnalysisModeChange = { viewModel.setAnalysisMode(it) }
                            )
                        }
                    }
                }
            }
        }
    }
}
