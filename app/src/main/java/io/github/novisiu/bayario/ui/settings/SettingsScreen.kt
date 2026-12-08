package io.github.novisiu.bayario.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.novisiu.bayario.R
import io.github.novisiu.bayario.data.Settings
import io.github.novisiu.bayario.data.ThemeMode
import io.github.novisiu.bayario.ui.components.TimePickerDialog
import io.github.novisiu.bayario.ui.permissions.PermissionIntents
import io.github.novisiu.bayario.ui.permissions.PermissionStatus
import io.github.novisiu.bayario.ui.permissions.StatusLabel
import io.github.novisiu.bayario.ui.permissions.rememberPermissionStatus
import io.github.novisiu.bayario.ui.preview.LightDarkPreviews
import io.github.novisiu.bayario.ui.preview.PreviewSurface
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val WARNING_OPTIONS = listOf(15, 30, 45, 60, 90)
private val HOUR_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

/** Every callback of the settings screen, so SettingsContent stays previewable. */
data class SettingsActions(
    val onBack: () -> Unit,
    val onWarningMinutes: (Int) -> Unit,
    val onQuietEnabled: (Boolean) -> Unit,
    val onQuietStart: (LocalTime) -> Unit,
    val onQuietEnd: (LocalTime) -> Unit,
    val onPreferSleep: (Boolean) -> Unit,
    val onTheme: (ThemeMode) -> Unit,
    val onTestNow: () -> Unit,
    val onTestLater: () -> Unit,
    val onFixNotifications: () -> Unit,
    val onFixAlarms: () -> Unit,
    val onFixBattery: () -> Unit,
    /** Opens Android's per-app language screen. null hides the row (Android 12 and older). */
    val onLanguage: (() -> Unit)? = null,
) {
    companion object {
        val None = SettingsActions({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val permissions by rememberPermissionStatus()
    val context = LocalContext.current
    val current = settings ?: return
    SettingsContent(
        settings = current,
        permissions = permissions,
        actions = SettingsActions(
            onBack = onBack,
            onWarningMinutes = viewModel::setWarningMinutes,
            onQuietEnabled = viewModel::setQuietEnabled,
            onQuietStart = viewModel::setQuietStart,
            onQuietEnd = viewModel::setQuietEnd,
            onPreferSleep = viewModel::setPreferSleep,
            onTheme = viewModel::setTheme,
            onTestNow = viewModel::testNow,
            onTestLater = viewModel::testInOneMinute,
            onFixNotifications = { context.startActivity(PermissionIntents.notificationSettings(context)) },
            onFixAlarms = { context.startActivity(PermissionIntents.exactAlarmSettings(context)) },
            onFixBattery = { context.startActivity(PermissionIntents.batterySettings(context)) },
            onLanguage = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                {
                    context.startActivity(
                        Intent(
                            android.provider.Settings.ACTION_APP_LOCALE_SETTINGS,
                            Uri.fromParts("package", context.packageName, null),
                        ),
                    )
                }
            } else {
                null
            },
        ),
    )
}

private enum class PickingTime { START, END }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(settings: Settings, permissions: PermissionStatus, actions: SettingsActions) {
    var picking by rememberSaveable { mutableStateOf<PickingTime?>(null) }
    var testScheduled by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // Also keeps the content away from the camera hole with the phone sideways.
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
            )
        },
    ) { padding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)),
            ) {
                // ---- Quiet hours: first, it is the one that matters most ----
                SettingsSection(stringResource(R.string.settings_quiet_title)) {
                    SwitchRow(
                        text = stringResource(R.string.settings_quiet_switch),
                        checked = settings.quietEnabled,
                        onChange = actions.onQuietEnabled,
                    )
                    if (settings.quietEnabled) {
                        TimeRow(stringResource(R.string.settings_quiet_from), settings.quietStart) { picking = PickingTime.START }
                        TimeRow(stringResource(R.string.settings_quiet_to), settings.quietEnd) { picking = PickingTime.END }
                        if (settings.quietStart == settings.quietEnd) {
                            Hint(stringResource(R.string.settings_quiet_same))
                        }
                    }
                    Hint(stringResource(R.string.settings_quiet_explanation))
                    if (settings.quietEnabled) {
                        HorizontalDivider()
                        SwitchRow(
                            text = stringResource(R.string.settings_quiet_prefer_sleep),
                            checked = settings.quietPreferSleep,
                            onChange = actions.onPreferSleep,
                        )
                        Hint(
                            stringResource(
                                if (settings.quietPreferSleep) R.string.settings_quiet_prefer_sleep_on else R.string.settings_quiet_prefer_sleep_off,
                            ),
                        )
                    }
                }

                // ---- Last-chance alert ----
                SettingsSection(stringResource(R.string.settings_warning_title)) {
                    Hint(stringResource(R.string.settings_warning_explanation))
                    ChipRow {
                        WARNING_OPTIONS.forEach { minutes ->
                            FilterChip(
                                selected = settings.warningMinutes == minutes,
                                onClick = { actions.onWarningMinutes(minutes) },
                                label = { Text(stringResource(R.string.duration_minutes, minutes)) },
                            )
                        }
                    }
                }

                // ---- Theme ----
                SettingsSection(stringResource(R.string.settings_theme_title)) {
                    ChipRow {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.theme == mode,
                                onClick = { actions.onTheme(mode) },
                                label = {
                                    Text(
                                        stringResource(
                                            when (mode) {
                                                ThemeMode.SYSTEM -> R.string.theme_system
                                                ThemeMode.LIGHT -> R.string.theme_light
                                                ThemeMode.DARK -> R.string.theme_dark
                                            },
                                        ),
                                    )
                                },
                            )
                        }
                    }
                }

                // ---- Language (Android 13+: Bayario can have its own language) ----
                actions.onLanguage?.let { onLanguage ->
                    SettingsSection(stringResource(R.string.settings_language_title)) {
                        Text(
                            stringResource(R.string.settings_language_explanation),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = onLanguage, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.settings_language_button))
                        }
                    }
                }

                // ---- Test ----
                SettingsSection(stringResource(R.string.settings_test_title)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = actions.onTestNow, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.settings_test_now))
                        }
                        OutlinedButton(
                            onClick = {
                                actions.onTestLater()
                                testScheduled = true
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.settings_test_later))
                        }
                    }
                    Hint(stringResource(if (testScheduled) R.string.settings_test_scheduled else R.string.settings_test_explanation))
                }

                // ---- Permissions ----
                SettingsSection(stringResource(R.string.settings_permissions_title)) {
                    PermissionRow(stringResource(R.string.permission_notifications), permissions.notifications, actions.onFixNotifications)
                    HorizontalDivider()
                    PermissionRow(stringResource(R.string.permission_alarms), permissions.exactAlarms, actions.onFixAlarms)
                    HorizontalDivider()
                    PermissionRow(stringResource(R.string.permission_battery), permissions.batteryUnrestricted, actions.onFixBattery)
                    Hint(stringResource(R.string.permission_battery_why))
                }
            }
        }
    }

    when (picking) {
        PickingTime.START -> TimePickerDialog(
            title = stringResource(R.string.settings_quiet_from_dialog),
            initial = settings.quietStart,
            onConfirm = {
                actions.onQuietStart(it)
                picking = null
            },
            onDismiss = { picking = null },
        )

        PickingTime.END -> TimePickerDialog(
            title = stringResource(R.string.settings_quiet_to_dialog),
            initial = settings.quietEnd,
            onConfirm = {
                actions.onQuietEnd(it)
                picking = null
            },
            onDismiss = { picking = null },
        )

        null -> Unit
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
            content()
        }
    }
}

@Composable
private fun SwitchRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Switch) { on ->
                haptics.performHapticFeedback(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                onChange(on)
            },
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun TimeRow(label: String, time: LocalTime, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            text = HOUR_FORMAT.format(time),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Name, state and "Arreglar"; with a large font the button goes below so nothing gets squeezed. */
@Composable
private fun PermissionRow(label: String, granted: Boolean, onFix: () -> Unit) {
    val largeFont = LocalDensity.current.fontScale >= LARGE_FONT_SCALE
    val fix: @Composable () -> Unit = {
        OutlinedButton(onClick = onFix, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.permission_fix))
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            StatusLabel(granted)
            if (!granted && !largeFont) fix()
        }
        if (!granted && largeFont) fix()
    }
}

private const val LARGE_FONT_SCALE = 1.5f

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    // Wraps to a second line on narrow screens or with large fonts.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@LightDarkPreviews
@Composable
private fun SettingsPreview() {
    PreviewSurface(padding = false) {
        Box(Modifier.size(width = 392.dp, height = 1300.dp)) {
            SettingsContent(
                settings = Settings(quietEnabled = true, quietStart = LocalTime.of(23, 30), quietEnd = LocalTime.of(7, 30)),
                permissions = PermissionStatus(notifications = true, exactAlarms = true, batteryUnrestricted = false),
                actions = SettingsActions.None,
            )
        }
    }
}
