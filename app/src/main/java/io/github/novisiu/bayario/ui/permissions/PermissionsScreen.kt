package io.github.novisiu.bayario.ui.permissions

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.novisiu.bayario.R
import io.github.novisiu.bayario.ui.preview.LightDarkPreviews
import io.github.novisiu.bayario.ui.preview.PreviewSurface

/**
 * Shown on first launch: explains why Bayario needs each permission before asking.
 * Notifications are a runtime permission (Android 13+); exact alarms are granted
 * automatically on Android 13+ (USE_EXACT_ALARM) and only need a look if Android blocks them.
 */
@Composable
fun PermissionsScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val status by rememberPermissionStatus()
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { asked = true }

    PermissionsContent(
        status = status,
        askedNotifications = asked,
        onAllowNotifications = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !asked) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                context.startActivity(PermissionIntents.notificationSettings(context))
            }
        },
        onReviewAlarms = { context.startActivity(PermissionIntents.exactAlarmSettings(context)) },
        onDone = onDone,
    )
}

@Composable
fun PermissionsContent(
    status: PermissionStatus,
    askedNotifications: Boolean,
    onAllowNotifications: () -> Unit,
    onReviewAlarms: () -> Unit,
    onDone: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            ) {
                Icon(
                    painterResource(R.drawable.ic_bell),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(44.dp),
                )
            }
            Text(
                text = stringResource(R.string.permissions_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.permissions_intro),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.widthIn(max = 520.dp),
            )

            PermissionItem(
                icon = R.drawable.ic_bell,
                title = stringResource(R.string.permission_notifications),
                body = stringResource(R.string.permission_notifications_why),
                granted = status.notifications,
                actionLabel = stringResource(
                    if (askedNotifications) R.string.permission_open_settings else R.string.permission_allow,
                ),
                onAction = onAllowNotifications,
            )
            PermissionItem(
                icon = R.drawable.ic_state_urgent,
                title = stringResource(R.string.permission_alarms),
                body = stringResource(R.string.permission_alarms_why),
                granted = status.exactAlarms,
                actionLabel = stringResource(R.string.permission_review),
                onAction = onReviewAlarms,
            )

            Spacer(Modifier.size(4.dp))
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp).heightIn(min = 48.dp)) {
                Text(stringResource(if (status.allGood) R.string.permissions_continue else R.string.permissions_later))
            }
        }
    }
}

@Composable
private fun PermissionItem(
    @DrawableRes icon: Int,
    title: String,
    body: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(24.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                StatusLabel(granted)
            }
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!granted) {
                OutlinedButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) { Text(actionLabel) }
            }
        }
    }
}

/** "Activado" / "Desactivado", with icon: never colour alone. */
@Composable
fun StatusLabel(granted: Boolean) {
    val color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(
            painterResource(if (granted) R.drawable.ic_state_ready else R.drawable.ic_warning),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = stringResource(if (granted) R.string.permission_granted else R.string.permission_missing),
            style = MaterialTheme.typography.labelLarge,
            color = color,
        )
    }
}

@LightDarkPreviews
@Composable
private fun PermissionsPreview() {
    PreviewSurface(padding = false) {
        PermissionsContent(
            status = PermissionStatus(notifications = false, exactAlarms = true, batteryUnrestricted = false),
            askedNotifications = false,
            onAllowNotifications = {},
            onReviewAlarms = {},
            onDone = {},
        )
    }
}
