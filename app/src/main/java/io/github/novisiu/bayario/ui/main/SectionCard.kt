package io.github.novisiu.bayario.ui.main

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.novisiu.bayario.R
import io.github.novisiu.bayario.core.Berry
import io.github.novisiu.bayario.core.BerryConfig
import io.github.novisiu.bayario.core.BerryGroup
import io.github.novisiu.bayario.core.QuietAdvice
import io.github.novisiu.bayario.core.QuietHours
import io.github.novisiu.bayario.core.SectionSnapshot
import io.github.novisiu.bayario.core.SectionStatus
import io.github.novisiu.bayario.core.TimeRange
import io.github.novisiu.bayario.ui.components.HoldButton
import io.github.novisiu.bayario.ui.format.Countdown
import io.github.novisiu.bayario.ui.format.TimeFormatter
import io.github.novisiu.bayario.ui.motion.LocalReduceMotion
import io.github.novisiu.bayario.ui.motion.closeTransition
import io.github.novisiu.bayario.ui.motion.motionSpec
import io.github.novisiu.bayario.ui.motion.openTransition
import io.github.novisiu.bayario.ui.theme.BayarioTextStyles
import io.github.novisiu.bayario.ui.theme.BayarioTheme
import java.time.Duration
import kotlinx.coroutines.delay

/** Callbacks of one card, already bound to its group. */
data class SectionCallbacks(
    val onWater: () -> Unit,
    val onWaterAtTime: () -> Unit,
    val onPlant: () -> Unit,
    val onPlantAtTime: () -> Unit,
    val onHarvest: () -> Unit,
    /** Card menu (⋮): "Quitar el último riego" and "Borrar plantación". */
    val onRemoveLastWatering: () -> Unit = {},
    val onDeletePlanting: () -> Unit = {},
) {
    companion object {
        val None = SectionCallbacks({}, {}, {}, {}, {})
    }
}

/** One berry group: header, countdown ring, drops, next action, plan and buttons. */
@Composable
fun SectionCard(
    snapshot: SectionSnapshot,
    formatter: TimeFormatter,
    callbacks: SectionCallbacks,
    modifier: Modifier = Modifier,
    advice: QuietAdvice? = null,
    quiet: QuietHours? = null,
    planInitiallyOpen: Boolean = false,
) {
    val group = BerryConfig.group(snapshot.groupId)
    val colors = BayarioTheme.colors
    var showAllBerries by rememberSaveable(group.id) { mutableStateOf(false) }
    var planOpen by rememberSaveable(group.id) { mutableStateOf(planInitiallyOpen) }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.border),
        modifier = modifier.fillMaxWidth(),
    ) {
        BoxWithConstraints {
            val layout = cardLayout(contentWidth = maxWidth - CARD_PADDING * 2)
            Column(
                modifier = Modifier.padding(CARD_PADDING),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CardContent(
                    snapshot = snapshot,
                    formatter = formatter,
                    callbacks = callbacks,
                    advice = advice,
                    quiet = quiet,
                    layout = layout,
                    showAllBerries = showAllBerries,
                    planOpen = planOpen,
                    onToggleBerries = { showAllBerries = !showAllBerries },
                    onTogglePlan = { planOpen = !planOpen },
                )
            }
        }
    }
}

@Composable
private fun CardContent(
    snapshot: SectionSnapshot,
    formatter: TimeFormatter,
    callbacks: SectionCallbacks,
    advice: QuietAdvice?,
    quiet: QuietHours?,
    layout: CardLayout,
    showAllBerries: Boolean,
    planOpen: Boolean,
    onToggleBerries: () -> Unit,
    onTogglePlan: () -> Unit,
) {
    val group = BerryConfig.group(snapshot.groupId)
    val colors = BayarioTheme.colors
    SectionHeader(
        group = group,
        status = snapshot.status,
        stacked = layout.stackHeader,
        canRemoveWatering = (snapshot.plan?.wateringsDone ?: 0) > 0,
        callbacks = callbacks,
    )
    BerriesToggle(group, expanded = showAllBerries, onToggle = onToggleBerries)
    AnimatedVisibility(visible = showAllBerries, enter = openTransition(), exit = closeTransition()) {
        Text(
            text = berryNames(group.berries, ", "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.container)
                .padding(12.dp),
        )
    }
    if (snapshot.status == SectionStatus.EMPTY) {
        EmptySection()
    } else {
        GrowthRow(snapshot, formatter, layout)
        advice?.let { QuietAdviceBox(it, snapshot, quiet, formatter) }
        PlanSection(snapshot, advice, formatter, open = planOpen, onToggle = onTogglePlan)
    }
    SectionButtons(snapshot, callbacks, stacked = layout.stackButtons)
}

// ---- Layout for the space and the font size --------------------------------------------------

private val CARD_PADDING = 16.dp
private const val STATE_FADE_MILLIS = 300
private val RING_SIZE = 120.dp
private val NEXT_ACTION_MIN_WIDTH = 150.dp
private val NARROW_CONTENT = 280.dp

/** From this font scale on (Ajustes → Pantalla → Tamaño de fuente), things go one under another. */
private const val LARGE_FONT_SCALE = 1.5f

/**
 * How one card arranges itself: side by side when there is room, one under the other on narrow
 * screens or with a large font. The ring grows with the font so its text still fits inside.
 */
private data class CardLayout(
    val stackHeader: Boolean,
    val stackGrowth: Boolean,
    val stackButtons: Boolean,
    val ringSize: Dp,
)

@Composable
private fun cardLayout(contentWidth: Dp): CardLayout {
    val fontScale = LocalDensity.current.fontScale
    val large = fontScale >= LARGE_FONT_SCALE
    // Android scales big text less than small text, so the ring does not need to grow as much as the font.
    val ringSize = RING_SIZE * (1f + (fontScale - 1f) * 0.6f).coerceIn(1f, 1.6f)
    val narrow = contentWidth < NARROW_CONTENT
    return CardLayout(
        stackHeader = large || narrow,
        stackGrowth = large || contentWidth < ringSize + 16.dp + NEXT_ACTION_MIN_WIDTH,
        stackButtons = large || narrow,
        ringSize = ringSize,
    )
}

// ---- Header ---------------------------------------------------------------------------------

/**
 * Icon, "44 h", featured berries and the status chip (below the title with a large font).
 * The ⋮ menu (only when something is planted) stays outside the heading, so TalkBack can
 * reach it on its own.
 */
@Composable
private fun SectionHeader(
    group: BerryGroup,
    status: SectionStatus,
    stacked: Boolean,
    canRemoveWatering: Boolean,
    callbacks: SectionCallbacks,
) {
    val label = groupLabel(group.id)
    val description = stringResource(R.string.group_description, label) + ". " +
        stringResource(R.string.status_state_description, statusLabel(status))
    // TalkBack reads the whole header as one heading: "Bayas de 44 h. Estado: Toca regar".
    val headerSemantics = Modifier.clearAndSetSemantics {
        heading()
        contentDescription = description
    }
    Row(verticalAlignment = if (stacked) Alignment.Top else Alignment.CenterVertically) {
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f).then(headerSemantics)) {
                GroupTitleRow(group, label)
                StatusChip(status)
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f).then(headerSemantics),
            ) {
                GroupTitleRow(group, label, Modifier.weight(1f))
                StatusChip(status)
            }
        }
        if (status != SectionStatus.EMPTY) CardMenu(group, canRemoveWatering, callbacks)
    }
}

/** ⋮ with "Quitar el último riego" (when there is one) and "Borrar plantación". */
@Composable
private fun CardMenu(group: BerryGroup, canRemoveWatering: Boolean, callbacks: SectionCallbacks) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                painter = painterResource(R.drawable.ic_more),
                contentDescription = stringResource(R.string.card_menu_description, groupLabel(group.id)),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (canRemoveWatering) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.menu_remove_watering)) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_undo), contentDescription = null) },
                    onClick = {
                        open = false
                        callbacks.onRemoveLastWatering()
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_delete_planting)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) },
                onClick = {
                    open = false
                    callbacks.onDeletePlanting()
                },
            )
        }
    }
}

@Composable
private fun GroupTitleRow(group: BerryGroup, label: String, modifier: Modifier = Modifier) {
    val colors = BayarioTheme.colors
    val accent = colors.accent(group.id)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.accentTint(group.id)),
        ) {
            Icon(painterResource(R.drawable.ic_berry), contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = BayarioTextStyles.GroupTitle, color = accent)
            Text(
                text = berryNames(group.featured, " · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Status as colour + icon + text (never colour alone). */
@Composable
fun StatusChip(status: SectionStatus, modifier: Modifier = Modifier) {
    val colors = BayarioTheme.colors
    // When the state changes (Creciendo → Toca regar) the colours fade and the width follows.
    val color by animateColorAsState(colors.status(status), motionSpec(tween<Color>(STATE_FADE_MILLIS)), label = "chipColor")
    val tint by animateColorAsState(colors.statusTint(status), motionSpec(tween<Color>(STATE_FADE_MILLIS)), label = "chipTint")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .animateContentSize(motionSpec(spring<IntSize>(stiffness = Spring.StiffnessMediumLow)))
            .clip(RoundedCornerShape(percent = 50))
            .background(tint)
            .padding(start = 8.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Icon(painterResource(statusIcon(status)), contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(
            text = statusLabel(status),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun BerriesToggle(group: BerryGroup, expanded: Boolean, onToggle: () -> Unit) {
    val text = if (expanded) {
        stringResource(R.string.hide_berries)
    } else {
        stringResource(R.string.show_all_berries, group.berries.size)
    }
    ToggleRow(expanded = expanded, onToggle = onToggle) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Full-width row that opens or closes something, at least 48 dp tall. TalkBack reads its text + state. */
@Composable
private fun ToggleRow(
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    val state = stringResource(if (expanded) R.string.expanded else R.string.collapsed)
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, motionSpec(tween<Float>(250)), label = "chevron")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics { stateDescription = state }
            .padding(horizontal = 4.dp),
    ) {
        Box(modifier = Modifier.weight(1f)) { content() }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_down),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(20.dp)
                .rotate(rotation),
        )
    }
}

// ---- Empty section --------------------------------------------------------------------------

@Composable
private fun EmptySection() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 4.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(BayarioTheme.colors.container),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_state_growing),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp),
            )
        }
        Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            text = stringResource(R.string.empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.long_press_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

// ---- Ring, next action and drops ---------------------------------------------------------

/** Ring on the left and next action + drops on the right; one under the other when there is no room. */
@Composable
private fun GrowthRow(snapshot: SectionSnapshot, formatter: TimeFormatter, layout: CardLayout) {
    val ring = ringContent(snapshot)
    val next = nextAction(snapshot, formatter)
    val ringView: @Composable () -> Unit = {
        GrowthRing(
            progress = ring.progress,
            color = ring.color,
            main = ring.main,
            second = ring.second,
            label = ring.label,
            description = ring.description,
            diameter = layout.ringSize,
        )
    }
    val details: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            next?.let { NextActionBox(it, snapshot.status) }
            DropsInfo(snapshot, formatter)
        }
    }
    if (layout.stackGrowth) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ringView()
            details(Modifier.fillMaxWidth())
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            ringView()
            details(Modifier.weight(1f))
        }
    }
}

private data class RingContent(
    val progress: Float,
    val color: Color,
    val main: String,
    val second: String,
    val label: String,
    val description: String,
)

@Composable
private fun ringContent(snapshot: SectionSnapshot): RingContent {
    val plan = requireNotNull(snapshot.plan)
    val colors = BayarioTheme.colors
    return when (snapshot.status) {
        SectionStatus.WITHERED -> RingContent(
            progress = 0f,
            color = colors.dropEmpty,
            main = stringResource(R.string.ring_withered_value),
            second = "",
            label = stringResource(R.string.ring_withered),
            description = stringResource(R.string.ring_description_withered),
        )

        SectionStatus.READY, SectionStatus.LAST_HOUR -> countdownRing(
            progress = 1f,
            color = colors.status(snapshot.status),
            countdown = Countdown.between(snapshot.now, if (snapshot.isLosingYield) plan.witherAt else plan.losslessUntil),
            label = stringResource(if (snapshot.isLosingYield) R.string.ring_until_wither else R.string.ring_lossless),
        )

        else -> {
            val elapsed = Duration.between(plan.plantedAt, snapshot.now).toMillis().toFloat()
            countdownRing(
                progress = (elapsed / plan.group.growth.toMillis()).coerceIn(0f, 1f),
                color = colors.accent(snapshot.groupId),
                countdown = Countdown.between(snapshot.now, plan.ripeAt),
                label = stringResource(R.string.ring_until_ripe),
            )
        }
    }
}

@Composable
private fun countdownRing(progress: Float, color: Color, countdown: Countdown, label: String): RingContent {
    val main: String
    val second: String
    if (countdown.hours > 0) {
        main = stringResource(R.string.duration_hours, countdown.hours)
        second = stringResource(R.string.duration_minutes, countdown.minutes)
    } else {
        main = stringResource(R.string.duration_minutes, countdown.minutes)
        second = ""
    }
    return RingContent(
        progress = progress,
        color = color,
        main = main,
        second = second,
        label = label,
        description = stringResource(R.string.ring_description, durationText(countdown), label),
    )
}

@Composable
internal fun durationText(countdown: Countdown): String =
    if (countdown.hours > 0) {
        stringResource(R.string.duration_hours_minutes, countdown.hours, countdown.minutes)
    } else {
        stringResource(R.string.duration_minutes, countdown.minutes)
    }

/** Growth progress with the countdown in the middle (tabular figures, so it doesn't jump). */
@Composable
fun GrowthRing(
    progress: Float,
    color: Color,
    main: String,
    second: String,
    label: String,
    description: String,
    modifier: Modifier = Modifier,
    diameter: Dp = RING_SIZE,
) {
    val track = BayarioTheme.colors.track
    // The arc slides to its new length (every minute, and after planting) instead of jumping.
    val animated by animateFloatAsState(
        targetValue = progress,
        animationSpec = motionSpec(tween<Float>(durationMillis = 700, easing = FastOutSlowInEasing)),
        label = "growth",
    )
    val arcColor by animateColorAsState(color, motionSpec(tween<Color>(STATE_FADE_MILLIS)), label = "ringColor")
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(diameter)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokeWidth = 8.dp.toPx()
            val inset = strokeWidth / 2
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth),
            )
            if (animated > 0f) {
                drawArc(
                    color = arcColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animated,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(14.dp)) {
            Text(main, style = BayarioTextStyles.CountdownMain, maxLines = 1)
            if (second.isNotEmpty()) Text(second, style = BayarioTextStyles.CountdownSecond, maxLines = 1)
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private data class NextAction(val label: String, val value: String, val sub: String?, val emphasized: Boolean)

@Composable
private fun nextAction(snapshot: SectionSnapshot, f: TimeFormatter): NextAction? {
    val plan = snapshot.plan ?: return null
    val now = snapshot.now
    // The next watering as the card shows it: it follows the quiet-hours advice when there is one.
    val next = snapshot.nextWindow
    return when (snapshot.status) {
        SectionStatus.EMPTY -> null

        SectionStatus.GROWING -> if (next == null) {
            NextAction(
                label = stringResource(R.string.watering_label),
                value = stringResource(R.string.no_more_watering),
                sub = stringResource(R.string.ready_on, f.dateTime(plan.ripeAt)),
                emphasized = false,
            )
        } else {
            NextAction(
                label = stringResource(R.string.next_watering_label, next.number, next.total),
                value = stringResource(R.string.between_range, f.dateTime(next.opensAt), f.rangeEnd(next.opensAt, next.deadline)),
                sub = null,
                emphasized = false,
            )
        }

        SectionStatus.WATER_NOW -> {
            val window = requireNotNull(next)
            NextAction(
                label = stringResource(R.string.watering_n_of_m, window.number, window.total),
                value = stringResource(R.string.water_between, f.dateTime(window.opensAt), f.rangeEnd(window.opensAt, window.deadline)),
                sub = null,
                emphasized = true,
            )
        }

        SectionStatus.URGENT -> {
            val window = requireNotNull(next)
            if (snapshot.isOverdue) {
                NextAction(
                    label = stringResource(R.string.watering_overdue_label, window.number, window.total),
                    value = stringResource(R.string.water_now),
                    sub = stringResource(R.string.overdue_sub, f.dateTime(window.deadline)),
                    emphasized = true,
                )
            } else {
                NextAction(
                    label = stringResource(
                        R.string.watering_left_label,
                        window.number,
                        window.total,
                        durationText(Countdown.between(now, window.deadline)),
                    ),
                    value = if (f.sameDay(now, window.deadline)) {
                        stringResource(R.string.water_before_time, f.time(window.deadline))
                    } else {
                        stringResource(R.string.water_before_date, f.dateTime(window.deadline))
                    },
                    sub = stringResource(if (snapshot.deadlineSetByQuiet) R.string.after_you_must_wake else R.string.after_you_lose),
                    emphasized = true,
                )
            }
        }

        SectionStatus.READY -> NextAction(
            label = stringResource(R.string.harvest_lossless_label),
            value = stringResource(R.string.harvest_between, f.dateTime(plan.ripeAt), f.rangeEnd(plan.ripeAt, plan.losslessUntil)),
            sub = witherText(f, plan.losslessUntil, plan.witherAt),
            emphasized = true,
        )

        SectionStatus.LAST_HOUR -> if (!snapshot.isLosingYield) {
            NextAction(
                label = stringResource(R.string.last_hour_label),
                value = if (f.sameDay(now, plan.losslessUntil)) {
                    stringResource(R.string.harvest_before_time, f.time(plan.losslessUntil))
                } else {
                    stringResource(R.string.harvest_before_date, f.dateTime(plan.losslessUntil))
                },
                sub = witherText(f, now, plan.witherAt),
                emphasized = true,
            )
        } else {
            NextAction(
                label = stringResource(R.string.losing_label),
                value = stringResource(R.string.harvest_now),
                sub = witherText(f, now, plan.witherAt),
                emphasized = true,
            )
        }

        SectionStatus.WITHERED -> NextAction(
            label = stringResource(R.string.withered_label),
            value = f.dateTime(plan.witherAt),
            sub = stringResource(R.string.withered_sub),
            emphasized = true,
        )
    }
}

@Composable
private fun witherText(f: TimeFormatter, reference: java.time.Instant, witherAt: java.time.Instant): String =
    if (f.sameDay(reference, witherAt)) {
        stringResource(R.string.withers_at_time, f.time(witherAt))
    } else {
        stringResource(R.string.withers_on_date, f.dateTime(witherAt))
    }

@Composable
private fun NextActionBox(next: NextAction, status: SectionStatus) {
    val colors = BayarioTheme.colors
    val background by animateColorAsState(
        if (next.emphasized) colors.statusTint(status) else colors.container,
        motionSpec(tween<Color>(STATE_FADE_MILLIS)),
        label = "nextBackground",
    )
    val labelColor by animateColorAsState(
        if (next.emphasized) colors.status(status) else MaterialTheme.colorScheme.onSurfaceVariant,
        motionSpec(tween<Color>(STATE_FADE_MILLIS)),
        label = "nextLabel",
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            // TalkBack reads label, value and note in one go.
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = next.label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = labelColor,
        )
        Text(next.value, style = BayarioTextStyles.NextActionValue)
        next.sub?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DropsInfo(snapshot: SectionSnapshot, f: TimeFormatter) {
    val plan = snapshot.plan ?: return
    val colors = BayarioTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        when (snapshot.status) {
            SectionStatus.READY, SectionStatus.LAST_HOUR -> NoteText(stringResource(R.string.drops_ripe))
            SectionStatus.WITHERED -> NoteText(stringResource(R.string.drops_withered))
            else -> {
                DropsRow(filled = snapshot.filledDrops)
                val lasts = if (plan.waterings.isEmpty()) R.string.drops_planting_lasts else R.string.drops_watering_lasts
                NoteText(stringResource(lasts, f.dateTime(plan.coveredUntil)))
            }
        }
        if (snapshot.yieldLossLikely && snapshot.status != SectionStatus.WITHERED) {
            val warning = colors.status(SectionStatus.URGENT)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(painterResource(R.drawable.ic_warning), contentDescription = null, tint = warning, modifier = Modifier.size(16.dp))
                Text(stringResource(R.string.yield_loss_likely), style = MaterialTheme.typography.bodySmall, color = warning)
            }
        }
    }
}

// ---- Quiet hours ----------------------------------------------------------------------------

/**
 * What the quiet hours change for this section: the best times to water so as not to get up,
 * a watering that will fall in them anyway, and the alternative with extra waterings.
 * Shows nothing when the quiet hours do not affect the plan.
 */
@Composable
private fun QuietAdviceBox(advice: QuietAdvice, snapshot: SectionSnapshot, quiet: QuietHours?, f: TimeFormatter) {
    // The plant's own window: "narrowed" means the advice asks for less than the plant allows.
    val next = snapshot.plan?.nextWindow ?: return
    val colors = BayarioTheme.colors
    val earliest = if (next.opensAt > snapshot.now) next.opensAt else snapshot.now
    val slack = Duration.ofMinutes(5)
    val narrowed = advice.recommended.size > 1 ||
        advice.recommended.first().from > earliest + slack ||
        advice.recommended.last().to < next.deadline - slack
    val forcedNow = advice.firstQuietNumber == next.number
    val insideQuietNow = quiet?.contains(snapshot.now, f.zone) == true

    // What to do now first (in orange), then the plan, then what comes later.
    val lines = buildList {
        when {
            forcedNow && insideQuietNow -> add(stringResource(R.string.quiet_forced_now_inside) to true)
            forcedNow -> add(stringResource(R.string.quiet_forced_now) to true)
        }
        if (advice.extraWaterings > 0) add(sleepPlanText(advice) to false)
        if (!forcedNow && narrowed) {
            add(stringResource(R.string.quiet_best_times, rangesText(advice.recommended, f)) to false)
        }
        if (!forcedNow && advice.quietWaterings > 0) {
            advice.firstQuietRange?.let { range ->
                add(stringResource(R.string.quiet_forced_later, advice.firstQuietNumber, advice.totalWaterings, f.dateTime(range.from)) to true)
            }
        }
        advice.alternative?.let { alternative ->
            val ranges = rangesText(alternative.recommended, f)
            add(
                (
                    if (alternative.extraWaterings == 1) {
                        stringResource(R.string.quiet_alternative_one, ranges)
                    } else {
                        stringResource(R.string.quiet_alternative_many, ranges, alternative.extraWaterings)
                    }
                    ) to false,
            )
        }
    }
    if (lines.isEmpty()) return

    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.container)
            // One block for TalkBack: "Horario de descanso. Ya estás dentro…"
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_moon),
            contentDescription = stringResource(R.string.settings_quiet_title),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            lines.forEach { (text, warning) ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall.merge(BayarioTextStyles.Numbers),
                    color = if (warning) colors.status(SectionStatus.URGENT) else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/**
 * "Plan sin madrugar: 6 riegos en total (2 más que el mínimo), ninguno de noche." or, when one
 * night watering is left anyway, "Plan para madrugar menos: … y te ahorras 1 riego de noche."
 */
@Composable
internal fun sleepPlanText(advice: QuietAdvice): String {
    val more = if (advice.extraWaterings == 1) {
        stringResource(R.string.quiet_more_one)
    } else {
        stringResource(R.string.quiet_more_many, advice.extraWaterings)
    }
    return if (advice.quietWaterings == 0) {
        stringResource(R.string.quiet_sleep_plan_none, advice.totalWaterings, more)
    } else {
        val saved = if (advice.avoidedQuietWaterings == 1) {
            stringResource(R.string.quiet_saved_one)
        } else {
            stringResource(R.string.quiet_saved_many, advice.avoidedQuietWaterings)
        }
        stringResource(R.string.quiet_sleep_plan_fewer, advice.totalWaterings, more, saved)
    }
}

/** "entre sáb 5 dic, 20:00 y 23:55 o entre dom 6 dic, 08:00 y 09:00" */
@Composable
internal fun rangesText(ranges: List<TimeRange>, f: TimeFormatter): String =
    ranges.map { stringResource(R.string.quiet_range, f.dateTime(it.from), f.rangeEnd(it.from, it.to)) }
        .joinToString(stringResource(R.string.quiet_range_separator))

@Composable
private fun NoteText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * The 5 drops: filled in water blue, empty as an outline. TalkBack reads "3 de 5 gotas".
 * After watering they fill one by one with a small bounce (all at once with less motion).
 */
@Composable
fun DropsRow(filled: Int, modifier: Modifier = Modifier) {
    val reduceMotion = LocalReduceMotion.current
    val description = stringResource(R.string.drops_description, filled)
    // What is drawn walks towards [filled] one drop at a time.
    var shown by remember { mutableIntStateOf(filled) }
    LaunchedEffect(filled, reduceMotion) {
        if (reduceMotion) {
            shown = filled
        } else {
            while (shown != filled) {
                delay(DROP_STEP_MILLIS)
                shown += if (filled > shown) 1 else -1
            }
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
    ) {
        repeat(BerryConfig.DROPS_MAX) { index -> Drop(full = index < shown) }
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.drops_count, shown),
            style = MaterialTheme.typography.labelLarge.merge(BayarioTextStyles.Numbers),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private const val DROP_STEP_MILLIS = 110L

@Composable
private fun Drop(full: Boolean) {
    val colors = BayarioTheme.colors
    val reduceMotion = LocalReduceMotion.current
    val scale = remember { Animatable(1f) }
    // Only read inside the effect, so changing it does not recompose.
    val wasFull = remember { mutableStateOf(full) }
    LaunchedEffect(full) {
        val justFilled = full && !wasFull.value
        wasFull.value = full
        if (justFilled && !reduceMotion) {
            scale.snapTo(0.4f)
            scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
        }
    }
    val tint by animateColorAsState(
        if (full) colors.water else colors.dropEmpty,
        motionSpec(tween<Color>(150)),
        label = "drop",
    )
    Icon(
        painter = painterResource(if (full) R.drawable.ic_drop_full else R.drawable.ic_drop_empty),
        contentDescription = null,
        tint = tint,
        modifier = Modifier
            .size(22.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            },
    )
}

// ---- Watering plan --------------------------------------------------------------------------

private enum class PlanMark { DONE, NEXT, LATER }

@Composable
private fun PlanSection(
    snapshot: SectionSnapshot,
    advice: QuietAdvice?,
    f: TimeFormatter,
    open: Boolean,
    onToggle: () -> Unit,
) {
    val plan = snapshot.plan ?: return
    val colors = BayarioTheme.colors
    val done = plan.wateringsDone
    // With quiet hours the plan follows the advice: its total and its times.
    val schedule = advice?.schedule.orEmpty()
    val total = advice?.takeIf { schedule.isNotEmpty() }?.totalWaterings ?: plan.totalWaterings
    val title = stringResource(if (done == 1) R.string.plan_title_one else R.string.plan_title_many, done, total)
    Column {
        HorizontalDivider(color = colors.border)
        ToggleRow(expanded = open, onToggle = onToggle) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
        }
        AnimatedVisibility(visible = open, enter = openTransition(), exit = closeTransition()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp),
            ) {
                plan.waterings.forEachIndexed { index, time ->
                    PlanRow(PlanMark.DONE, stringResource(R.string.plan_done_row, index + 1, total, f.dateTime(time)), snapshot.status)
                }
                if (schedule.isNotEmpty()) {
                    // Only the first one is exact; the rest are recalculated after each watering.
                    schedule.forEachIndexed { index, range ->
                        val row = stringResource(
                            R.string.plan_window_row,
                            done + index + 1,
                            total,
                            f.dateTime(range.from),
                            f.rangeEnd(range.from, range.to),
                        )
                        if (index == 0) {
                            PlanRow(PlanMark.NEXT, row, snapshot.status)
                        } else {
                            PlanRow(PlanMark.LATER, stringResource(R.string.plan_estimated, row), snapshot.status)
                        }
                    }
                } else {
                    plan.upcoming.forEach { window ->
                        val row = stringResource(
                            R.string.plan_window_row,
                            window.number,
                            window.total,
                            f.dateTime(window.opensAt),
                            f.rangeEnd(window.opensAt, window.deadline),
                        )
                        if (window.isProjected) {
                            PlanRow(PlanMark.LATER, stringResource(R.string.plan_estimated, row), snapshot.status)
                        } else {
                            PlanRow(PlanMark.NEXT, row, snapshot.status)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanRow(mark: PlanMark, text: String, status: SectionStatus) {
    val colors = BayarioTheme.colors
    val textColor = if (mark == PlanMark.LATER) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    // The mark is only a drawing: TalkBack says "hecho" / "el siguiente" instead.
    val state = when (mark) {
        PlanMark.DONE -> stringResource(R.string.plan_state_done)
        PlanMark.NEXT -> stringResource(R.string.plan_state_next)
        PlanMark.LATER -> null
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.semantics(mergeDescendants = true) { state?.let { stateDescription = it } },
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(16.dp)) {
            when (mark) {
                PlanMark.DONE -> Icon(
                    painter = painterResource(R.drawable.ic_state_ready),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp),
                )

                PlanMark.NEXT -> Box(
                    Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            if (status == SectionStatus.GROWING) colors.water else colors.status(status),
                        ),
                )

                PlanMark.LATER -> Box(
                    Modifier
                        .size(10.dp)
                        .border(1.5.dp, colors.dropEmpty, CircleShape),
                )
            }
        }
        Text(text, style = MaterialTheme.typography.bodySmall.merge(BayarioTextStyles.Numbers), color = textColor)
    }
}

// ---- Buttons --------------------------------------------------------------------------------

private class ButtonSpec(
    val text: String,
    val onClick: () -> Unit,
    val container: Color,
    val content: Color,
    val onLongClick: (() -> Unit)? = null,
    val longClickLabel: String? = null,
)

/** Two buttons side by side, or one under the other on narrow screens / with a large font. */
@Composable
private fun SectionButtons(snapshot: SectionSnapshot, callbacks: SectionCallbacks, stacked: Boolean) {
    val colors = BayarioTheme.colors
    val accent = colors.accent(snapshot.groupId)
    val tint = colors.accentTint(snapshot.groupId)
    val otherTime = stringResource(R.string.action_other_time)
    val water = stringResource(R.string.action_water)
    val plant = stringResource(R.string.action_plant)
    val buttons = when (snapshot.status) {
        SectionStatus.EMPTY -> listOf(
            ButtonSpec(plant, callbacks.onPlant, accent, colors.onAccent, callbacks.onPlantAtTime, otherTime),
            ButtonSpec(water, callbacks.onWater, tint, accent, callbacks.onWaterAtTime, otherTime),
        )

        SectionStatus.READY, SectionStatus.LAST_HOUR, SectionStatus.WITHERED -> {
            val clear = stringResource(
                if (snapshot.status == SectionStatus.WITHERED) R.string.action_clear else R.string.action_harvested,
            )
            listOf(
                ButtonSpec(clear, callbacks.onHarvest, accent, colors.onAccent),
                ButtonSpec(plant, callbacks.onPlant, tint, accent, callbacks.onPlantAtTime, otherTime),
            )
        }

        else -> listOf(
            ButtonSpec(water, callbacks.onWater, accent, colors.onAccent, callbacks.onWaterAtTime, otherTime),
            ButtonSpec(plant, callbacks.onPlant, tint, accent, callbacks.onPlantAtTime, otherTime),
        )
    }
    if (stacked) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            buttons.forEach { SpecButton(it, Modifier.fillMaxWidth()) }
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            buttons.forEach { SpecButton(it, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun SpecButton(spec: ButtonSpec, modifier: Modifier) {
    HoldButton(
        text = spec.text,
        onClick = spec.onClick,
        containerColor = spec.container,
        contentColor = spec.content,
        modifier = modifier,
        onLongClick = spec.onLongClick,
        onLongClickLabel = spec.longClickLabel,
    )
}

// ---- Shared text helpers --------------------------------------------------------------------

/** Berry names in the app's language: "Cheri · Pecha" in English, "Zreza · Meloc" in Spanish. */
@Composable
private fun berryNames(berries: List<Berry>, separator: String): String {
    val language = stringResource(R.string.language_tag)
    return berries.joinToString(separator) { it.name(language) }
}

@Composable
fun groupLabel(groupId: String): String =
    stringResource(R.string.group_hours, BerryConfig.group(groupId).growthHours)

@Composable
fun statusLabel(status: SectionStatus): String = stringResource(
    when (status) {
        SectionStatus.EMPTY -> R.string.status_empty
        SectionStatus.GROWING -> R.string.status_growing
        SectionStatus.WATER_NOW -> R.string.status_water_now
        SectionStatus.URGENT -> R.string.status_urgent
        SectionStatus.READY -> R.string.status_ready
        SectionStatus.LAST_HOUR -> R.string.status_last_hour
        SectionStatus.WITHERED -> R.string.status_withered
    },
)

@DrawableRes
fun statusIcon(status: SectionStatus): Int = when (status) {
    SectionStatus.EMPTY -> R.drawable.ic_state_empty
    SectionStatus.GROWING -> R.drawable.ic_state_growing
    SectionStatus.WATER_NOW -> R.drawable.ic_state_water
    SectionStatus.URGENT -> R.drawable.ic_state_urgent
    SectionStatus.READY -> R.drawable.ic_state_ready
    SectionStatus.LAST_HOUR -> R.drawable.ic_state_last_hour
    SectionStatus.WITHERED -> R.drawable.ic_state_withered
}
