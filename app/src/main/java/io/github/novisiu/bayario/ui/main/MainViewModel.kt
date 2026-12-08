package io.github.novisiu.bayario.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.novisiu.bayario.BayarioApplication
import io.github.novisiu.bayario.core.ActionChecks
import io.github.novisiu.bayario.core.AlertPlanner
import io.github.novisiu.bayario.core.BerryConfig
import io.github.novisiu.bayario.core.Planting
import io.github.novisiu.bayario.core.PlantingCheck
import io.github.novisiu.bayario.core.QuietAdvice
import io.github.novisiu.bayario.core.QuietPlanner
import io.github.novisiu.bayario.core.SectionEvaluator
import io.github.novisiu.bayario.core.SectionStatus
import io.github.novisiu.bayario.core.WateringCheck
import io.github.novisiu.bayario.core.WateringPlanner
import io.github.novisiu.bayario.core.WateringRejection
import io.github.novisiu.bayario.core.WateringWarning
import io.github.novisiu.bayario.data.PlantingRepository
import io.github.novisiu.bayario.data.Settings
import io.github.novisiu.bayario.data.SettingsRepository
import io.github.novisiu.bayario.ui.format.lastOccurrence
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime

/**
 * Main screen logic: turns the stored plantings and settings into [MainUiState]
 * (recomputed every minute so countdowns move), validates every button with
 * [ActionChecks] and saves through the [PlantingRepository]. No Android UI classes here.
 */
class MainViewModel(
    private val repository: PlantingRepository,
    private val settingsRepository: SettingsRepository,
    private val clock: Clock,
    ticker: Flow<Unit> = minuteTicker(clock),
) : ViewModel() {

    private val dialog = MutableStateFlow<MainDialog?>(null)

    private val messageChannel = Channel<UserMessage>(Channel.BUFFERED)

    /** Snackbars to show once. */
    val messages: Flow<UserMessage> = messageChannel.receiveAsFlow()

    val uiState: StateFlow<MainUiState> =
        combine(repository.plantings, settingsRepository.settings, ticker, dialog) { plantings, settings, _, openDialog ->
            buildState(plantings, settings, clock.instant(), openDialog)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = MainUiState(
                now = clock.instant(),
                zone = clock.zone,
                sections = emptyList(),
                nextAlert = null,
                loading = true,
            ),
        )

    private fun buildState(
        plantings: Map<String, Planting>,
        settings: Settings,
        now: Instant,
        openDialog: MainDialog?,
    ): MainUiState {
        val quiet = settings.quietHours
        // Quiet-hours advice first: the card status and texts follow the recommended times.
        val advice: Map<String, QuietAdvice> = if (quiet == null) {
            emptyMap()
        } else {
            plantings.mapNotNull { (groupId, planting) ->
                QuietPlanner.advise(planting, quiet, clock.zone, from = now, preferSleep = settings.quietPreferSleep)
                    ?.let { groupId to it }
            }.toMap()
        }
        val sections = BerryConfig.groups.map { group ->
            SectionEvaluator.evaluate(group.id, plantings[group.id], now, settings.warningMinutes, advice[group.id])
        }
        return MainUiState(
            now = now,
            zone = clock.zone,
            sections = sections,
            nextAlert = AlertPlanner.upcoming(
                plantings = plantings.values,
                now = now,
                warningMinutes = settings.warningMinutes,
                quiet = quiet,
                zone = clock.zone,
                preferSleep = settings.quietPreferSleep,
            ).firstOrNull(),
            dialog = openDialog,
            quiet = quiet,
            advice = advice.filterKeys { id ->
                val section = sections.first { it.groupId == id }
                section.status in NEEDS_WATER && !section.isOverdue
            },
        )
    }

    // ---- "Acabo de regar" -------------------------------------------------------------------

    fun onWater(groupId: String, at: Instant? = null) {
        viewModelScope.launch {
            val now = clock.instant()
            val time = at ?: now
            val planting = repository.plantings.first()[groupId]
            when (val check = ActionChecks.checkWatering(planting, time, now)) {
                is WateringCheck.Rejected -> dialog.value = MainDialog.WateringRejected(
                    groupId = groupId,
                    reason = check.reason,
                    reference = when (check.reason) {
                        WateringRejection.BEFORE_PLANTING -> planting?.plantedAt
                        WateringRejection.NOT_AFTER_LAST_WATERING -> planting?.lastWatering
                        else -> null
                    },
                )

                is WateringCheck.Accepted -> {
                    val current = requireNotNull(planting)
                    val warnings = withoutPlannedEarlyWatering(check.warnings, current, time)
                    if (warnings.any { it in NEEDS_CONFIRMATION }) {
                        val plan = WateringPlanner.plan(current)
                        dialog.value = MainDialog.ConfirmWatering(
                            groupId = groupId,
                            at = time,
                            warnings = warnings,
                            totalBefore = plan.totalWaterings,
                            totalAfter = plan.totalWaterings + check.extraWaterings,
                            ripeAt = plan.ripeAt,
                        )
                    } else {
                        recordWatering(current, time, late = WateringWarning.DEADLINE_MISSED in warnings)
                    }
                }
            }
        }
    }

    /**
     * "Aún no toca" is not asked when the watering follows the no-night plan: watering early
     * is exactly what that plan recommends.
     */
    private suspend fun withoutPlannedEarlyWatering(
        warnings: Set<WateringWarning>,
        planting: Planting,
        time: Instant,
    ): Set<WateringWarning> {
        if (WateringWarning.TOO_EARLY !in warnings) return warnings
        val settings = settingsRepository.settings.first()
        val quiet = settings.quietHours ?: return warnings
        if (!settings.quietPreferSleep) return warnings
        val advice = QuietPlanner.advise(planting, quiet, clock.zone, preferSleep = true) ?: return warnings
        val tolerance = Duration.ofMinutes(5)
        val planned = advice.extraWaterings > 0 &&
            advice.recommended.any { time >= it.from - tolerance && time <= it.to + tolerance }
        return if (planned) warnings - WateringWarning.TOO_EARLY else warnings
    }

    fun onConfirmWatering() {
        val pending = dialog.value as? MainDialog.ConfirmWatering ?: return
        dialog.value = null
        viewModelScope.launch {
            val planting = repository.plantings.first()[pending.groupId] ?: return@launch
            recordWatering(planting, pending.at, late = false)
        }
    }

    private suspend fun recordWatering(planting: Planting, at: Instant, late: Boolean) {
        repository.save(planting.withWatering(at))
        messageChannel.send(
            UserMessage.Watered(
                groupId = planting.groupId,
                at = at,
                coveredUntil = at + planting.group.limit,
                late = late,
                undo = UndoAction(planting.groupId, planting),
            ),
        )
    }

    // ---- "Acabo de plantar" -----------------------------------------------------------------

    fun onPlant(groupId: String, at: Instant? = null) {
        viewModelScope.launch {
            val now = clock.instant()
            val time = at ?: now
            val current = repository.plantings.first()[groupId]
            when (val check = ActionChecks.checkPlanting(current, time, now)) {
                PlantingCheck.RejectedInTheFuture -> messageChannel.send(UserMessage.FutureTime)
                is PlantingCheck.Accepted ->
                    if (check.replacesActivePlanting) {
                        dialog.value = MainDialog.ConfirmReplant(groupId, time)
                    } else {
                        recordPlanting(groupId, time, current)
                    }
            }
        }
    }

    fun onConfirmReplant() {
        val pending = dialog.value as? MainDialog.ConfirmReplant ?: return
        dialog.value = null
        viewModelScope.launch {
            recordPlanting(pending.groupId, pending.at, repository.plantings.first()[pending.groupId])
        }
    }

    private suspend fun recordPlanting(groupId: String, at: Instant, previous: Planting?) {
        val planting = Planting(groupId, at)
        repository.save(planting)
        messageChannel.send(
            UserMessage.Planted(groupId, at + planting.group.growth, UndoAction(groupId, previous)),
        )
        // "Si algún riego cae dentro sin remedio, avísame al plantar." Also tells when the
        // no-night plan needs extra waterings.
        val settings = settingsRepository.settings.first()
        val quiet = settings.quietHours ?: return
        val advice: QuietAdvice = QuietPlanner.advise(
            planting,
            quiet,
            clock.zone,
            from = clock.instant(),
            preferSleep = settings.quietPreferSleep,
        ) ?: return
        if (advice.quietWaterings > 0 || advice.extraWaterings > 0) {
            dialog.value = MainDialog.QuietWarning(groupId, advice)
        }
    }

    // ---- "Ya he recogido" / "Vaciar sección" -------------------------------------------------

    fun onHarvest(groupId: String) {
        viewModelScope.launch {
            val previous = repository.plantings.first()[groupId] ?: return@launch
            repository.clear(groupId)
            messageChannel.send(UserMessage.Cleared(groupId, UndoAction(groupId, previous)))
        }
    }

    // ---- Card menu: fix a mistake after the "Deshacer" is gone ------------------------------

    /** "Quitar el último riego": asks first, showing which watering goes away. */
    fun onRemoveLastWatering(groupId: String) {
        viewModelScope.launch {
            val planting = repository.plantings.first()[groupId] ?: return@launch
            val last = planting.lastWatering ?: return@launch
            dialog.value = MainDialog.ConfirmRemoveWatering(groupId, last)
        }
    }

    fun onConfirmRemoveWatering() {
        val pending = dialog.value as? MainDialog.ConfirmRemoveWatering ?: return
        dialog.value = null
        viewModelScope.launch {
            val planting = repository.plantings.first()[pending.groupId] ?: return@launch
            // Only the watering the dialog showed: if it changed meanwhile, touch nothing.
            if (planting.lastWatering != pending.at) return@launch
            repository.save(planting.copy(waterings = planting.waterings.dropLast(1)))
            messageChannel.send(UserMessage.WateringRemoved(pending.groupId, UndoAction(pending.groupId, planting)))
        }
    }

    /** "Borrar plantación": asks first; the section is left empty and its alarms go away. */
    fun onDeletePlanting(groupId: String) {
        viewModelScope.launch {
            val planting = repository.plantings.first()[groupId] ?: return@launch
            dialog.value = MainDialog.ConfirmDeletePlanting(groupId, planting.plantedAt, planting.waterings.size)
        }
    }

    fun onConfirmDeletePlanting() {
        val pending = dialog.value as? MainDialog.ConfirmDeletePlanting ?: return
        dialog.value = null
        viewModelScope.launch {
            val planting = repository.plantings.first()[pending.groupId] ?: return@launch
            if (planting.plantedAt != pending.plantedAt) return@launch
            repository.clear(pending.groupId)
            messageChannel.send(UserMessage.PlantingDeleted(pending.groupId, UndoAction(pending.groupId, planting)))
        }
    }

    fun onUndo(undo: UndoAction) {
        viewModelScope.launch {
            val previous = undo.previous
            if (previous == null) repository.clear(undo.groupId) else repository.save(previous)
        }
    }

    // ---- Long press: another time -----------------------------------------------------------

    fun onChooseTime(groupId: String, action: TimedAction) {
        dialog.value = MainDialog.PickTime(groupId, action)
    }

    fun onTimeChosen(hour: Int, minute: Int) {
        val pending = dialog.value as? MainDialog.PickTime ?: return
        dialog.value = null
        val at = lastOccurrence(hour, minute, ZonedDateTime.now(clock))
        when (pending.action) {
            TimedAction.WATER -> onWater(pending.groupId, at)
            TimedAction.PLANT -> onPlant(pending.groupId, at)
        }
    }

    fun onDismissDialog() {
        dialog.value = null
    }

    /** All callbacks for MainContent. */
    val actions = MainActions(
        onWater = { onWater(it) },
        onPlant = { onPlant(it) },
        onHarvest = ::onHarvest,
        onChooseTime = ::onChooseTime,
        onTimeChosen = ::onTimeChosen,
        onConfirmWatering = ::onConfirmWatering,
        onConfirmReplant = ::onConfirmReplant,
        onDismissDialog = ::onDismissDialog,
        onRemoveLastWatering = ::onRemoveLastWatering,
        onDeletePlanting = ::onDeletePlanting,
        onConfirmRemoveWatering = ::onConfirmRemoveWatering,
        onConfirmDeletePlanting = ::onConfirmDeletePlanting,
    )

    companion object {
        private val NEEDS_WATER = setOf(SectionStatus.GROWING, SectionStatus.WATER_NOW, SectionStatus.URGENT)

        private val NEEDS_CONFIRMATION = setOf(
            WateringWarning.WATERLOGGING,
            WateringWarning.TOO_EARLY,
            WateringWarning.NO_MORE_NEEDED,
        )

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as BayarioApplication
                MainViewModel(app.container.plantingRepository, app.container.settingsRepository, app.container.clock)
            }
        }
    }
}

/** Emits right away and then at the start of every minute, so countdowns stay exact. */
fun minuteTicker(clock: Clock): Flow<Unit> = flow {
    while (true) {
        emit(Unit)
        val millis = clock.millis()
        delay(60_000 - millis % 60_000 + 50)
    }
}
