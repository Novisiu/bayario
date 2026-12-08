package io.github.novisiu.bayario.ui.main

import io.github.novisiu.bayario.core.Alert
import io.github.novisiu.bayario.core.Planting
import io.github.novisiu.bayario.core.QuietAdvice
import io.github.novisiu.bayario.core.QuietHours
import io.github.novisiu.bayario.core.SectionSnapshot
import io.github.novisiu.bayario.core.WateringRejection
import io.github.novisiu.bayario.core.WateringWarning
import java.time.Instant
import java.time.ZoneId

/**
 * Everything the main screen draws. Produced by [MainViewModel], drawn by MainContent.
 *
 * @property quiet the user's quiet hours, or null when they are off.
 * @property advice per group id: when to water to avoid the quiet hours (only sections that
 *   still need water and have not missed their deadline).
 */
data class MainUiState(
    val now: Instant,
    val zone: ZoneId,
    val sections: List<SectionSnapshot>,
    val nextAlert: Alert?,
    val dialog: MainDialog? = null,
    val loading: Boolean = false,
    val quiet: QuietHours? = null,
    val advice: Map<String, QuietAdvice> = emptyMap(),
)

/** The two buttons that accept another time with a long press. */
enum class TimedAction { PLANT, WATER }

/** Dialogs that need an answer from the user before anything is saved. */
sealed interface MainDialog {

    /** Watering with WATERLOGGING, TOO_EARLY or NO_MORE_NEEDED: confirm first. */
    data class ConfirmWatering(
        val groupId: String,
        val at: Instant,
        val warnings: Set<WateringWarning>,
        val totalBefore: Int,
        val totalAfter: Int,
        val ripeAt: Instant,
    ) : MainDialog

    /** Watering that cannot be recorded. [reference] is the time the message points to, if any. */
    data class WateringRejected(
        val groupId: String,
        val reason: WateringRejection,
        val reference: Instant?,
    ) : MainDialog

    /** Planting over a planting that has not withered yet. */
    data class ConfirmReplant(val groupId: String, val at: Instant) : MainDialog

    /** Long press: choose another time for the action. */
    data class PickTime(val groupId: String, val action: TimedAction) : MainDialog

    /** Right after planting: some watering will fall in the quiet hours no matter what. */
    data class QuietWarning(val groupId: String, val advice: QuietAdvice) : MainDialog

    /** Card menu → "Quitar el último riego": the watering at [at] goes away. */
    data class ConfirmRemoveWatering(val groupId: String, val at: Instant) : MainDialog

    /** Card menu → "Borrar plantación": planted at [plantedAt], with [waterings] waterings. */
    data class ConfirmDeletePlanting(val groupId: String, val plantedAt: Instant, val waterings: Int) : MainDialog
}

/** What a snackbar's "Deshacer" puts back: the section as it was before the action. */
data class UndoAction(val groupId: String, val previous: Planting?)

/** One-off messages shown as snackbars. */
sealed interface UserMessage {
    val undo: UndoAction?

    data class Watered(
        val groupId: String,
        val at: Instant,
        val coveredUntil: Instant,
        val late: Boolean,
        override val undo: UndoAction,
    ) : UserMessage

    data class Planted(val groupId: String, val ripeAt: Instant, override val undo: UndoAction) : UserMessage

    data class Cleared(val groupId: String, override val undo: UndoAction) : UserMessage

    data class WateringRemoved(val groupId: String, override val undo: UndoAction) : UserMessage

    data class PlantingDeleted(val groupId: String, override val undo: UndoAction) : UserMessage

    data object FutureTime : UserMessage {
        override val undo: UndoAction? = null
    }
}

/** Every user action of the main screen, so MainContent stays stateless and previewable. */
data class MainActions(
    val onWater: (groupId: String) -> Unit,
    val onPlant: (groupId: String) -> Unit,
    val onHarvest: (groupId: String) -> Unit,
    val onChooseTime: (groupId: String, action: TimedAction) -> Unit,
    val onTimeChosen: (hour: Int, minute: Int) -> Unit,
    val onConfirmWatering: () -> Unit,
    val onConfirmReplant: () -> Unit,
    val onDismissDialog: () -> Unit,
    /** Card menu: ask before removing the last watering / deleting the planting. */
    val onRemoveLastWatering: (groupId: String) -> Unit = {},
    val onDeletePlanting: (groupId: String) -> Unit = {},
    val onConfirmRemoveWatering: () -> Unit = {},
    val onConfirmDeletePlanting: () -> Unit = {},
) {
    companion object {
        val None = MainActions({}, {}, {}, { _, _ -> }, { _, _ -> }, {}, {}, {})
    }
}
