package dev.msui.mobile.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import dev.msui.mobile.system.SystemActions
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
            ScreenSwitch(
                state = state,
                viewModel = viewModel,
                onLongPressApp = { actionTarget = it },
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
                    onLongPressApp = { actionTarget = it },
                )
            }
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
        AppActionDialog(
            app = target,
            isFavourite = target.packageName in state.persisted.favourites,
            isHidden = target.packageName in state.persisted.hiddenPackages,
            isUserInstalled = viewModel.isUserInstalled(target.packageName),
            onDismiss = { actionTarget = null },
            onLaunch = { viewModel.launchApp(target) },
            onToggleFavourite = { viewModel.toggleFavourite(target.packageName) },
            onRename = { newName -> viewModel.renameApp(target.packageName, newName) },
            onToggleHidden = { viewModel.toggleHidden(target.packageName) },
            onOpenInfo = { SystemActions.openAppInfo(context, target.packageName) },
            onUninstall = { SystemActions.requestUninstall(context, target.packageName) },
        )
    }
}

@Composable
private fun ScreenSwitch(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    onLongPressApp: (AppEntry) -> Unit,
) {
    ScreenContent(
        screen = state.screen,
        state = state,
        viewModel = viewModel,
        onLongPressApp = onLongPressApp,
    )
}

@Composable
private fun ScreenContent(
    screen: LauncherScreen,
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    onLongPressApp: (AppEntry) -> Unit,
) {
    val context = LocalContext.current
    when (screen) {
        LauncherScreen.HOME -> HomeScreen(
            state = state,
            getIcon = { viewModel.getAppIcon(it) },
            onLaunchApp = { viewModel.launchApp(it) },
            onLongPressApp = onLongPressApp,
            onOpenDrawer = { viewModel.navigateTo(LauncherScreen.DRAWER, focusSearch = false) },
            onOpenSearch = { viewModel.navigateTo(LauncherScreen.DRAWER, focusSearch = true) },
            onOpenSettings = { viewModel.navigateTo(LauncherScreen.SETTINGS) },
            onOpenWellbeing = { viewModel.navigateTo(LauncherScreen.WELLBEING) },
            onGestureAction = { action -> viewModel.executeGesture(action, context) },
        )
        LauncherScreen.DRAWER -> AppDrawerScreen(
            state = state,
            getIcon = { viewModel.getAppIcon(it) },
            onQueryChange = viewModel::onSearchQueryChanged,
            onClearSearch = viewModel::clearSearch,
            onClearRecentSearches = viewModel::clearRecentSearches,
            onToggleShowHidden = viewModel::toggleShowHiddenInDrawer,
            onLaunchApp = { viewModel.launchApp(it) },
            onLongPressApp = onLongPressApp,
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
