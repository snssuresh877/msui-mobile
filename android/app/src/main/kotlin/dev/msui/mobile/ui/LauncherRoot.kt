package dev.msui.mobile.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.msui.mobile.core.AppEntry
import dev.msui.mobile.core.SortMode
import dev.msui.mobile.system.SystemActions
import dev.msui.mobile.ui.components.AlphabetEdgeRail
import dev.msui.mobile.ui.components.AppActionDialog
import dev.msui.mobile.ui.theme.LocalMsuiTokens

@Composable
fun LauncherRoot(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
) {
    val tokens = LocalMsuiTokens.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var actionTarget by remember { mutableStateOf<AppEntry?>(null) }

    val appsCfg = state.persisted.config.apps
    val showPersistentRail = appsCfg.showAlphabetRail &&
        appsCfg.sort == SortMode.ALPHABETICAL &&
        state.alphabetIndex.isNotEmpty() &&
        (state.screen == LauncherScreen.HOME ||
            (state.screen == LauncherScreen.DRAWER && state.searchQuery.isBlank()))

    LaunchedEffect(state.statusMessage) {
        val message = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearStatus()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.background),
    ) {
        if (tokens.reducedMotion) {
            ScreenContent(
                screen = state.screen,
                state = state,
                viewModel = viewModel,
                onOpenAppActions = { actionTarget = it },
            )
        } else {
            AnimatedContent(
                targetState = state.screen,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "msui_screen",
            ) { screen ->
                ScreenContent(
                    screen = screen,
                    state = state,
                    viewModel = viewModel,
                    onOpenAppActions = { actionTarget = it },
                )
            }
        }

        // Persistent A–Z wave rail anchored above Home and Drawer so scrubbing
        // continues seamlessly from first touch on Home into the Drawer list.
        if (showPersistentRail) {
            AlphabetEdgeRail(
                entries = state.alphabetIndex,
                onSelectIndex = { targetAppIndex ->
                    viewModel.scrubToDrawerIndex(targetAppIndex)
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .systemBarsPadding()
                    .padding(top = 112.dp, bottom = 72.dp),
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp),
        )
    }

    val target = actionTarget
    if (target != null) {
        val shortcuts = remember(target.instanceKey) {
            viewModel.getAppShortcuts(target)
        }
        AppActionDialog(
            app = target,
            shortcuts = shortcuts,
            folders = state.persisted.folders,
            isFavourite = target.packageName in state.persisted.favourites,
            isHidden = target.packageName in state.persisted.hiddenPackages,
            isUserInstalled = viewModel.isUserInstalled(target.packageName),
            onDismiss = { actionTarget = null },
            onLaunch = { viewModel.launchApp(target) },
            onLaunchShortcut = { shortcut -> viewModel.launchShortcut(target, shortcut) },
            onToggleFavourite = { viewModel.toggleFavourite(target.packageName) },
            onToggleFolder = { folderId -> viewModel.togglePackageInFolder(folderId, target.packageName) },
            onCreateFolderWithApp = { name -> viewModel.createFolder(name, target.packageName) },
            onRename = { newName -> viewModel.renameApp(target.packageName, newName) },
            onToggleHidden = { viewModel.toggleHidden(target.packageName) },
            onOpenInfo = { SystemActions.openAppInfo(context, target.packageName) },
            onUninstall = { SystemActions.requestUninstall(context, target.packageName) },
        )
    }
}

@Composable
private fun ScreenContent(
    screen: LauncherScreen,
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    onOpenAppActions: (AppEntry) -> Unit,
) {
    val context = LocalContext.current
    when (screen) {
        LauncherScreen.HOME -> HomeScreen(
            state = state,
            getIconBitmap = { viewModel.getAppIconBitmap(it) },
            onLaunchApp = { viewModel.launchApp(it) },
            onOpenAppActions = onOpenAppActions,
            onToggleFolder = viewModel::toggleFolderExpanded,
            onOpenDrawer = { viewModel.navigateTo(LauncherScreen.DRAWER, focusSearch = false) },
            onOpenSearch = { viewModel.navigateTo(LauncherScreen.DRAWER, focusSearch = true) },
            onOpenSettings = { viewModel.navigateTo(LauncherScreen.SETTINGS) },
            onOpenWellbeing = { viewModel.navigateTo(LauncherScreen.WELLBEING) },
            onGestureAction = { action -> viewModel.executeGesture(action, context) },
        )
        LauncherScreen.DRAWER -> AppDrawerScreen(
            state = state,
            getIconBitmap = { viewModel.getAppIconBitmap(it) },
            onQueryChange = viewModel::onSearchQueryChanged,
            onClearSearch = viewModel::clearSearch,
            onClearRecentSearches = viewModel::clearRecentSearches,
            onSearchWeb = viewModel::searchWeb,
            onConsumeScrollTarget = viewModel::consumeDrawerScrollTarget,
            onToggleShowHidden = viewModel::toggleShowHiddenInDrawer,
            onLaunchApp = { viewModel.launchApp(it) },
            onOpenAppActions = onOpenAppActions,
            onNotify = viewModel::showStatus,
            onBack = { viewModel.navigateTo(LauncherScreen.HOME) },
        )
        LauncherScreen.SETTINGS -> SettingsScreen(
            state = state,
            viewModel = viewModel,
            onBack = { viewModel.navigateTo(LauncherScreen.HOME) },
        )
        LauncherScreen.WELLBEING -> WellbeingScreen(
            state = state,
            viewModel = viewModel,
            onBack = { viewModel.navigateTo(LauncherScreen.HOME) },
        )
    }
}
