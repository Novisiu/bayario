package io.github.novisiu.bayario.ui.main

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.novisiu.bayario.R
import io.github.novisiu.bayario.core.Alert
import io.github.novisiu.bayario.core.AlertType
import io.github.novisiu.bayario.core.BerryConfig
import io.github.novisiu.bayario.core.SectionSnapshot
import io.github.novisiu.bayario.core.SectionStatus
import io.github.novisiu.bayario.core.WateringRejection
import io.github.novisiu.bayario.core.WateringWarning
import io.github.novisiu.bayario.ui.components.TimePickerDialog
import io.github.novisiu.bayario.ui.format.TimeFormatter
import io.github.novisiu.bayario.ui.permissions.PermissionIntents
import io.github.novisiu.bayario.ui.permissions.PermissionStatus
import io.github.novisiu.bayario.ui.permissions.rememberPermissionStatus
import io.github.novisiu.bayario.ui.theme.BayarioTextStyles
import io.github.novisiu.bayario.ui.theme.BayarioTheme
import kotlinx.coroutines.flow.collectLatest

/**
 * Stateful entry point: wires the ViewModel to the stateless [MainContent].
 * [focusGroupId]: a notification was tapped, scroll to that section.
 */
@Composable
fun MainScreen(
    onOpenSettings: () -> Unit,
    focusGroupId: String? = null,
    onFocusHandled: () -> Unit = {},
    viewModel: MainViewModel = viewModel(factory = MainViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val permissions by rememberPermissionStatus()
    val snackbarHostState = remember { SnackbarHostState() }
    val gridState = rememberLazyStaggeredGridState()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(focusGroupId, state.loading) {
        val groupId = focusGroupId ?: return@LaunchedEffect
        if (state.loading) return@LaunchedEffect
        val index = state.sections.indexOfFirst { it.groupId == groupId }
        if (index >= 0) gridState.animateScrollToItem(firstSectionIndex(permissions) + index)
        onFocusHandled()
    }

    // A short "no" vibration when Bayario refuses a watering.
    val rejected = state.dialog is MainDialog.WateringRejected
    LaunchedEffect(rejected) {
        if (rejected) haptics.performHapticFeedback(HapticFeedbackType.Reject)
    }

    LaunchedEffect(viewModel) {
        // collectLatest: a new message replaces the snackbar that is on screen.
        viewModel.messages.collectLatest { message ->
            // A short vibration confirms that the watering / planting was saved.
            haptics.performHapticFeedback(
                if (message == UserMessage.FutureTime) HapticFeedbackType.Reject else HapticFeedbackType.Confirm,
            )
            val result = snackbarHostState.showSnackbar(
                message = messageText(
                    context,
                    message,
                    TimeFormatter.forLanguage(state.zone, context.getString(R.string.language_tag)),
                ),
                actionLabel = message.undo?.let { context.getString(R.string.undo) },
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                message.undo?.let(viewModel::onUndo)
            }
        }
    }

    MainContent(
        state = state,
        actions = viewModel.actions,
        snackbarHostState = snackbarHostState,
        permissions = permissions,
        gridState = gridState,
        onOpenSettings = onOpenSettings,
        onFixNotifications = { context.startActivity(PermissionIntents.notificationSettings(context)) },
        onFixAlarms = { context.startActivity(PermissionIntents.exactAlarmSettings(context)) },
    )
}

/** Items above the first section: the summary and one banner per missing permission. */
private fun firstSectionIndex(permissions: PermissionStatus): Int =
    1 + (if (permissions.notifications) 0 else 1) + (if (permissions.exactAlarms) 0 else 1)

/**
 * The whole main screen, without ViewModel: what the @Previews draw.
 * One column of cards on a phone held upright; two (or more) when there is room, for example
 * with the phone turned sideways. The summary and the banners always take the full width.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainContent(
    state: MainUiState,
    actions: MainActions,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    permissions: PermissionStatus = PermissionStatus.AllGranted,
    gridState: LazyStaggeredGridState = rememberLazyStaggeredGridState(),
    onOpenSettings: () -> Unit = {},
    onFixNotifications: () -> Unit = {},
    onFixAlarms: () -> Unit = {},
) {
    val language = stringResource(R.string.language_tag)
    val formatter = remember(state.zone, language) { TimeFormatter.forLanguage(state.zone, language) }
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        // safeDrawing also keeps the content away from the camera hole with the phone sideways.
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(painterResource(R.drawable.ic_settings), contentDescription = stringResource(R.string.settings_title))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        if (state.loading) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(padding)) {
                CircularProgressIndicator()
            }
        } else {
            val direction = LocalLayoutDirection.current
            Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize()) {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Adaptive(CARD_MIN_WIDTH),
                    state = gridState,
                    modifier = Modifier
                        .widthIn(max = MAX_CONTENT_WIDTH)
                        .fillMaxSize(),
                    verticalItemSpacing = 16.dp,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(
                        start = padding.calculateStartPadding(direction) + 16.dp,
                        end = padding.calculateEndPadding(direction) + 16.dp,
                        top = padding.calculateTopPadding() + 8.dp,
                        bottom = padding.calculateBottomPadding() + 24.dp,
                    ),
                ) {
                    item(key = "summary", span = StaggeredGridItemSpan.FullLine) {
                        SummaryCard(state, formatter)
                    }
                    if (!permissions.notifications) {
                        item(key = "banner-notifications", span = StaggeredGridItemSpan.FullLine) {
                            PermissionBanner(
                                text = stringResource(R.string.banner_notifications),
                                action = stringResource(R.string.banner_enable),
                                onAction = onFixNotifications,
                            )
                        }
                    }
                    if (!permissions.exactAlarms) {
                        item(key = "banner-alarms", span = StaggeredGridItemSpan.FullLine) {
                            PermissionBanner(
                                text = stringResource(R.string.banner_alarms),
                                action = stringResource(R.string.permission_review),
                                onAction = onFixAlarms,
                            )
                        }
                    }
                    items(state.sections, key = { it.groupId }) { snapshot ->
                        val callbacks = remember(snapshot.groupId, actions) { sectionCallbacks(snapshot.groupId, actions) }
                        SectionCard(
                            snapshot = snapshot,
                            formatter = formatter,
                            callbacks = callbacks,
                            advice = state.advice[snapshot.groupId],
                            quiet = state.quiet,
                        )
                    }
                }
            }
        }
    }
    MainDialogs(state, formatter, actions)
}

/** Cards are at least this wide: one column on a phone held upright, two when turned sideways. */
private val CARD_MIN_WIDTH = 330.dp

/** On very wide screens the content stays centred instead of stretching from edge to edge. */
private val MAX_CONTENT_WIDTH = 1100.dp

private fun sectionCallbacks(groupId: String, actions: MainActions) = SectionCallbacks(
    onWater = { actions.onWater(groupId) },
    onWaterAtTime = { actions.onChooseTime(groupId, TimedAction.WATER) },
    onPlant = { actions.onPlant(groupId) },
    onPlantAtTime = { actions.onChooseTime(groupId, TimedAction.PLANT) },
    onHarvest = { actions.onHarvest(groupId) },
    onRemoveLastWatering = { actions.onRemoveLastWatering(groupId) },
    onDeletePlanting = { actions.onDeletePlanting(groupId) },
)

/** Missing permission: what it breaks, and a button to fix it. Colour + icon + text. */
@Composable
private fun PermissionBanner(text: String, action: String, onAction: () -> Unit, modifier: Modifier = Modifier) {
    val colors = BayarioTheme.colors
    Surface(
        color = colors.statusTint(SectionStatus.URGENT),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Icon(
                painterResource(R.drawable.ic_warning),
                contentDescription = null,
                tint = colors.status(SectionStatus.URGENT),
                modifier = Modifier.size(24.dp),
            )
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = onAction) { Text(action) }
        }
    }
}

// ---- Summary: "Próximo aviso" -----------------------------------------------------------------

private val ACTION_STATUSES = setOf(
    SectionStatus.WATER_NOW,
    SectionStatus.URGENT,
    SectionStatus.READY,
    SectionStatus.LAST_HOUR,
)

@Composable
fun SummaryCard(state: MainUiState, formatter: TimeFormatter, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val nextLine = state.nextAlert?.let { alertText(it, formatter) } ?: stringResource(R.string.summary_none)
    val nowLine = nowText(state.sections, formatter.locale)
    Surface(
        color = scheme.primaryContainer,
        contentColor = scheme.onPrimaryContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Icon(painterResource(R.drawable.ic_bell), contentDescription = null, modifier = Modifier.size(24.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.summary_title), style = MaterialTheme.typography.labelLarge)
                Text(nextLine, style = MaterialTheme.typography.titleMedium.merge(BayarioTextStyles.Numbers))
                Text(nowLine, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun alertText(alert: Alert, f: TimeFormatter): String {
    val group = groupLabel(alert.groupId)
    val time = f.dateTime(alert.at)
    return when (alert.type) {
        AlertType.WINDOW_OPENS -> stringResource(R.string.summary_window_opens, group, alert.wateringNumber, alert.wateringTotal, time)
        AlertType.LAST_CHANCE -> stringResource(R.string.summary_last_chance, group, time)
        AlertType.BEFORE_SLEEP -> stringResource(R.string.summary_before_sleep, group, time)
        AlertType.RIPE -> stringResource(R.string.summary_ripe, group, time)
        AlertType.LAST_CALL -> stringResource(R.string.summary_last_call, group, time)
    }
}

@Composable
private fun nowText(sections: List<SectionSnapshot>, locale: java.util.Locale): String {
    if (sections.all { it.status == SectionStatus.EMPTY }) return stringResource(R.string.summary_nothing_planted)
    val active = sections.filter { it.status in ACTION_STATUSES }
    if (active.isEmpty()) return stringResource(R.string.summary_all_quiet)
    val items = active.map {
        stringResource(
            R.string.summary_now_item,
            groupLabel(it.groupId),
            statusLabel(it.status).lowercase(locale),
        )
    }
    return stringResource(R.string.summary_now, items.joinToString(" · "))
}

// ---- Dialogs ----------------------------------------------------------------------------------

@Composable
private fun MainDialogs(state: MainUiState, f: TimeFormatter, actions: MainActions) {
    when (val dialog = state.dialog) {
        null -> Unit

        is MainDialog.ConfirmWatering -> AlertDialog(
            onDismissRequest = actions.onDismissDialog,
            icon = { Icon(painterResource(R.drawable.ic_state_water), contentDescription = null) },
            title = { Text(stringResource(R.string.dialog_water_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (WateringWarning.WATERLOGGING in dialog.warnings) {
                        Text(stringResource(R.string.dialog_waterlogging))
                    }
                    if (WateringWarning.TOO_EARLY in dialog.warnings) {
                        Text(stringResource(R.string.dialog_too_early, dialog.totalBefore, dialog.totalAfter))
                    }
                    if (WateringWarning.NO_MORE_NEEDED in dialog.warnings) {
                        Text(stringResource(R.string.dialog_no_more_needed, f.dateTime(dialog.ripeAt)))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = actions.onConfirmWatering) { Text(stringResource(R.string.dialog_water_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = actions.onDismissDialog) { Text(stringResource(R.string.dialog_cancel)) }
            },
        )

        is MainDialog.WateringRejected -> AlertDialog(
            onDismissRequest = actions.onDismissDialog,
            title = { Text(stringResource(R.string.dialog_rejected_title)) },
            text = { Text(rejectionText(dialog, f), modifier = Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = {
                TextButton(onClick = actions.onDismissDialog) { Text(stringResource(R.string.dialog_ok)) }
            },
        )

        is MainDialog.ConfirmReplant -> AlertDialog(
            onDismissRequest = actions.onDismissDialog,
            icon = { Icon(painterResource(R.drawable.ic_state_growing), contentDescription = null) },
            title = { Text(stringResource(R.string.dialog_replant_title)) },
            text = {
                Text(
                    stringResource(R.string.dialog_replant_body, groupLabel(dialog.groupId)),
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = actions.onConfirmReplant) { Text(stringResource(R.string.dialog_replant_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = actions.onDismissDialog) { Text(stringResource(R.string.dialog_cancel)) }
            },
        )

        is MainDialog.PickTime -> PickTimeDialog(dialog, state, actions)

        is MainDialog.ConfirmRemoveWatering -> AlertDialog(
            onDismissRequest = actions.onDismissDialog,
            icon = { Icon(painterResource(R.drawable.ic_undo), contentDescription = null) },
            title = { Text(stringResource(R.string.dialog_remove_watering_title)) },
            text = {
                Text(
                    stringResource(R.string.dialog_remove_watering_body, groupLabel(dialog.groupId), f.dateTime(dialog.at)),
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = actions.onConfirmRemoveWatering) {
                    Text(stringResource(R.string.dialog_remove_watering_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = actions.onDismissDialog) { Text(stringResource(R.string.dialog_cancel)) }
            },
        )

        is MainDialog.ConfirmDeletePlanting -> AlertDialog(
            onDismissRequest = actions.onDismissDialog,
            icon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) },
            title = { Text(stringResource(R.string.dialog_delete_planting_title)) },
            text = {
                val label = groupLabel(dialog.groupId)
                val planted = f.dateTime(dialog.plantedAt)
                Text(
                    text = when (dialog.waterings) {
                        0 -> stringResource(R.string.dialog_delete_planting_body_none, label, planted)
                        1 -> stringResource(R.string.dialog_delete_planting_body_one, label, planted)
                        else -> stringResource(R.string.dialog_delete_planting_body_many, label, planted, dialog.waterings)
                    },
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(onClick = actions.onConfirmDeletePlanting) {
                    Text(stringResource(R.string.dialog_delete_planting_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = actions.onDismissDialog) { Text(stringResource(R.string.dialog_cancel)) }
            },
        )

        is MainDialog.QuietWarning -> AlertDialog(
            onDismissRequest = actions.onDismissDialog,
            icon = { Icon(painterResource(R.drawable.ic_moon), contentDescription = null) },
            title = { Text(stringResource(R.string.dialog_quiet_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    val advice = dialog.advice
                    if (advice.extraWaterings > 0) {
                        // "Regar más veces para no madrugar" is on and needs extra waterings.
                        Text(
                            stringResource(
                                // Some night watering may be left anyway (e.g. planting late at night).
                                if (advice.quietWaterings == 0) R.string.dialog_sleep_plan_body else R.string.dialog_sleep_plan_body_fewer,
                                groupLabel(dialog.groupId),
                                advice.totalWaterings - advice.extraWaterings,
                                advice.totalWaterings,
                                rangesText(advice.recommended, f),
                            ),
                        )
                        if (advice.quietWaterings > 0) {
                            advice.firstQuietRange?.let { range ->
                                Text(
                                    stringResource(
                                        R.string.quiet_forced_later,
                                        advice.firstQuietNumber,
                                        advice.totalWaterings,
                                        f.dateTime(range.from),
                                    ),
                                )
                            }
                        }
                        Text(
                            stringResource(R.string.dialog_sleep_plan_off_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        advice.firstQuietRange?.let { range ->
                            Text(
                                stringResource(
                                    R.string.dialog_quiet_body,
                                    groupLabel(dialog.groupId),
                                    advice.firstQuietNumber,
                                    advice.totalWaterings,
                                    f.dateTime(range.from),
                                ),
                            )
                        }
                        val alternative = advice.alternative
                        if (alternative != null) {
                            val ranges = rangesText(alternative.recommended, f)
                            Text(
                                if (alternative.extraWaterings == 1) {
                                    stringResource(R.string.quiet_alternative_one, ranges)
                                } else {
                                    stringResource(R.string.quiet_alternative_many, ranges, alternative.extraWaterings)
                                },
                            )
                        } else {
                            Text(stringResource(R.string.dialog_quiet_no_alternative))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = actions.onDismissDialog) { Text(stringResource(R.string.dialog_ok)) }
            },
        )
    }
}

@Composable
private fun rejectionText(dialog: MainDialog.WateringRejected, f: TimeFormatter): String {
    val reference = dialog.reference?.let(f::dateTime) ?: "—"
    return when (dialog.reason) {
        WateringRejection.NOTHING_PLANTED -> stringResource(R.string.rejected_nothing_planted)
        WateringRejection.ALREADY_RIPE -> stringResource(R.string.rejected_already_ripe)
        WateringRejection.BEFORE_PLANTING -> stringResource(R.string.rejected_before_planting, reference)
        WateringRejection.IN_THE_FUTURE -> stringResource(R.string.rejected_in_the_future)
        WateringRejection.NOT_AFTER_LAST_WATERING -> stringResource(R.string.rejected_not_after_last, reference)
    }
}

/** Long press on "Acabo de regar" / "Acabo de plantar": choose the real time (24 h). */
@Composable
private fun PickTimeDialog(dialog: MainDialog.PickTime, state: MainUiState, actions: MainActions) {
    val initial = remember(dialog) { state.now.atZone(state.zone).toLocalTime() }
    TimePickerDialog(
        title = stringResource(
            if (dialog.action == TimedAction.WATER) R.string.dialog_time_water else R.string.dialog_time_plant,
            groupLabel(dialog.groupId),
        ),
        initial = initial,
        note = stringResource(R.string.dialog_time_note),
        onConfirm = { time -> actions.onTimeChosen(time.hour, time.minute) },
        onDismiss = actions.onDismissDialog,
    )
}

// ---- Snackbar texts ---------------------------------------------------------------------------

private fun messageText(context: Context, message: UserMessage, f: TimeFormatter): String {
    fun label(groupId: String) = context.getString(R.string.group_hours, BerryConfig.group(groupId).growthHours)
    return when (message) {
        is UserMessage.Watered -> if (message.late) {
            context.getString(R.string.msg_watered_late, label(message.groupId))
        } else {
            context.getString(R.string.msg_watered, label(message.groupId), f.dateTime(message.coveredUntil))
        }

        is UserMessage.Planted -> context.getString(R.string.msg_planted, label(message.groupId), f.dateTime(message.ripeAt))
        is UserMessage.Cleared -> context.getString(R.string.msg_cleared, label(message.groupId))
        is UserMessage.WateringRemoved -> context.getString(R.string.msg_watering_removed, label(message.groupId))
        is UserMessage.PlantingDeleted -> context.getString(R.string.msg_planting_deleted, label(message.groupId))
        UserMessage.FutureTime -> context.getString(R.string.msg_future_time)
    }
}
