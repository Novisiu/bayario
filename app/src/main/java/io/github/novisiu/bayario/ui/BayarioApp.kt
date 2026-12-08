package io.github.novisiu.bayario.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.github.novisiu.bayario.ui.main.MainScreen
import io.github.novisiu.bayario.ui.permissions.PermissionsScreen
import io.github.novisiu.bayario.ui.settings.SettingsScreen

private enum class Screen { MAIN, SETTINGS, PERMISSIONS }

/**
 * The three screens of the app. Three screens do not need a navigation library:
 * a saved state value and the back button are enough.
 */
@Composable
fun BayarioApp(
    introSeen: Boolean,
    focusGroupId: String?,
    onFocusHandled: () -> Unit,
    onIntroDone: () -> Unit,
) {
    var screen by rememberSaveable { mutableStateOf(if (introSeen) Screen.MAIN else Screen.PERMISSIONS) }

    // A tapped notification always lands on the main screen.
    LaunchedEffect(focusGroupId) {
        if (focusGroupId != null && screen == Screen.SETTINGS) screen = Screen.MAIN
    }

    when (screen) {
        Screen.MAIN -> MainScreen(
            onOpenSettings = { screen = Screen.SETTINGS },
            focusGroupId = focusGroupId,
            onFocusHandled = onFocusHandled,
        )

        Screen.SETTINGS -> {
            BackHandler { screen = Screen.MAIN }
            SettingsScreen(onBack = { screen = Screen.MAIN })
        }

        Screen.PERMISSIONS -> PermissionsScreen(
            onDone = {
                onIntroDone()
                screen = Screen.MAIN
            },
        )
    }
}
