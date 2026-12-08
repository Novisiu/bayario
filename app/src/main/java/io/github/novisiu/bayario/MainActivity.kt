package io.github.novisiu.bayario

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import io.github.novisiu.bayario.data.Settings
import io.github.novisiu.bayario.data.ThemeMode
import io.github.novisiu.bayario.ui.BayarioApp
import io.github.novisiu.bayario.ui.motion.LocalReduceMotion
import io.github.novisiu.bayario.ui.motion.rememberReduceMotion
import io.github.novisiu.bayario.ui.theme.BayarioTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    /** Section to scroll to when the app is opened from a notification. */
    private var focusGroupId by mutableStateOf<String?>(null)

    /** The splash stays until the settings (theme, first launch) are loaded. */
    @Volatile
    private var ready = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // Must run before super.onCreate(): shows the splash and then switches
        // to Theme.Bayario (postSplashScreenTheme).
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { !ready }
        focusGroupId = intent?.getStringExtra(EXTRA_GROUP_ID)

        val container = (application as BayarioApplication).container
        setContent {
            val settings: Settings? by container.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
            val current = settings ?: return@setContent
            SideEffect { ready = true }

            val dark = when (current.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // Status and navigation bar icons follow the app theme, not only the system's.
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
                )
                onDispose {}
            }

            BayarioTheme(darkTheme = dark) {
                // "Quitar animaciones" in the phone's accessibility settings.
                CompositionLocalProvider(LocalReduceMotion provides rememberReduceMotion()) {
                    BayarioApp(
                        introSeen = current.introSeen,
                        focusGroupId = focusGroupId,
                        onFocusHandled = { focusGroupId = null },
                        onIntroDone = {
                            lifecycleScope.launch {
                                container.settingsRepository.update { it.copy(introSeen = true) }
                            }
                        },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        focusGroupId = intent.getStringExtra(EXTRA_GROUP_ID)
    }

    companion object {
        const val EXTRA_GROUP_ID = "group_id"
        private val LIGHT_SCRIM = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
        private val DARK_SCRIM = Color.argb(0x80, 0x1B, 0x1B, 0x1B)
    }
}
