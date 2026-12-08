package io.github.novisiu.bayario.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.novisiu.bayario.core.SectionStatus

// "Noche de riego" palette. Every text pair passes WCAG AA (4.5:1), graphics pass 3:1,
// in both themes, including inside the tinted chips (checked in phase 2).

internal object LightPalette {
    val Background = Color(0xFFF4F6F8)
    val Surface = Color(0xFFFFFFFF)
    val Container = Color(0xFFEAEFF4)
    val Border = Color(0xFFDCE3EA)
    val Text = Color(0xFF14202B)
    val TextSecondary = Color(0xFF4A5866)
    val Outline = Color(0xFF7D8B99)
    val Track = Color(0xFFE1E7ED)
    val Water = Color(0xFF0B6E99)
    val WaterContainer = Color(0xFFD6EEF8)
    val OnWaterContainer = Color(0xFF00374F)
    val OnAccent = Color(0xFFFFFFFF)
}

internal object DarkPalette {
    val Background = Color(0xFF0E1217)
    val Surface = Color(0xFF171D24)
    val Container = Color(0xFF212A34)
    val Border = Color(0xFF26303B)
    val Text = Color(0xFFE6EDF3)
    val TextSecondary = Color(0xFFA9B6C3)
    val Outline = Color(0xFF6E7C8B)
    val Track = Color(0xFF2A3440)
    val Water = Color(0xFF5CC8F0)
    val WaterContainer = Color(0xFF0C4A66)
    val OnWaterContainer = Color(0xFFCDEFFC)
    val OnAccent = Color(0xFF0E1217)
}

private val LightGroupAccents = mapOf(
    "h16" to Color(0xFFB8325A),
    "h20" to Color(0xFF8A5800),
    "h42" to Color(0xFF00705F),
    "h44" to Color(0xFF4352C4),
    "h67" to Color(0xFF7A3CC2),
)

private val DarkGroupAccents = mapOf(
    "h16" to Color(0xFFF08AA3),
    "h20" to Color(0xFFF0B25A),
    "h42" to Color(0xFF4FD1B5),
    "h44" to Color(0xFF9DA8FF),
    "h67" to Color(0xFFC9A2F7),
)

private val LightStatus = mapOf(
    SectionStatus.EMPTY to Color(0xFF5E6B78),
    SectionStatus.GROWING to Color(0xFF40607D),
    SectionStatus.WATER_NOW to Color(0xFF0B6E99),
    SectionStatus.URGENT to Color(0xFFA84B00),
    SectionStatus.READY to Color(0xFF1B6E36),
    SectionStatus.LAST_HOUR to Color(0xFFB3261E),
    SectionStatus.WITHERED to Color(0xFF62605E),
)

private val DarkStatus = mapOf(
    SectionStatus.EMPTY to Color(0xFFA9B6C3),
    SectionStatus.GROWING to Color(0xFFA3BEDA),
    SectionStatus.WATER_NOW to Color(0xFF5CC8F0),
    SectionStatus.URGENT to Color(0xFFFFB36B),
    SectionStatus.READY to Color(0xFF7EDB98),
    SectionStatus.LAST_HOUR to Color(0xFFFF8A80),
    SectionStatus.WITHERED to Color(0xFF9AA0A6),
)

/**
 * Colours Material 3 has no slot for: one accent per berry group, one colour per section
 * status, the drops and the progress ring. Read them with `BayarioTheme.colors`.
 */
@Immutable
class BayarioColors internal constructor(
    val surface: Color,
    val container: Color,
    val border: Color,
    val water: Color,
    val dropEmpty: Color,
    val track: Color,
    val onAccent: Color,
    private val tintAmount: Float,
    private val groupAccents: Map<String, Color>,
    private val statusColors: Map<SectionStatus, Color>,
) {
    /** Accent of a berry group: card title, ring, buttons. */
    fun accent(groupId: String): Color = groupAccents[groupId] ?: water

    /** Pale accent background (tonal button, badge). */
    fun accentTint(groupId: String): Color = mix(accent(groupId), surface, tintAmount)

    fun status(status: SectionStatus): Color = statusColors.getValue(status)

    /** Pale status background (chip, next-action box). */
    fun statusTint(status: SectionStatus): Color = mix(status(status), surface, tintAmount)

    private fun mix(foreground: Color, background: Color, amount: Float): Color = Color(
        red = foreground.red * amount + background.red * (1 - amount),
        green = foreground.green * amount + background.green * (1 - amount),
        blue = foreground.blue * amount + background.blue * (1 - amount),
        alpha = 1f,
    )
}

internal val LightBayarioColors = BayarioColors(
    surface = LightPalette.Surface,
    container = LightPalette.Container,
    border = LightPalette.Border,
    water = LightPalette.Water,
    dropEmpty = LightPalette.Outline,
    track = LightPalette.Track,
    onAccent = LightPalette.OnAccent,
    tintAmount = 0.14f,
    groupAccents = LightGroupAccents,
    statusColors = LightStatus,
)

internal val DarkBayarioColors = BayarioColors(
    surface = DarkPalette.Surface,
    container = DarkPalette.Container,
    border = DarkPalette.Border,
    water = DarkPalette.Water,
    dropEmpty = DarkPalette.Outline,
    track = DarkPalette.Track,
    onAccent = DarkPalette.OnAccent,
    tintAmount = 0.18f,
    groupAccents = DarkGroupAccents,
    statusColors = DarkStatus,
)

internal val LocalBayarioColors = staticCompositionLocalOf { LightBayarioColors }

/** Accent of a group as ARGB, for notifications (Android tints their icon with it). */
fun notificationAccentArgb(groupId: String): Int = (LightGroupAccents[groupId] ?: LightPalette.Water).toArgb()
