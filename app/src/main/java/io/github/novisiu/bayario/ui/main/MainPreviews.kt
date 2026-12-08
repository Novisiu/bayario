package io.github.novisiu.bayario.ui.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import io.github.novisiu.bayario.core.SectionSnapshot
import io.github.novisiu.bayario.core.SectionStatus
import io.github.novisiu.bayario.ui.permissions.PermissionStatus
import io.github.novisiu.bayario.ui.preview.LightDarkPreviews
import io.github.novisiu.bayario.ui.preview.PreviewData
import io.github.novisiu.bayario.ui.preview.PreviewSurface

// Open this file and press "Split" (top right) to see every component without running the app.

/** The 44 h card in its 8 states (Sin plantar … Marchitas). */
class SectionStateProvider : PreviewParameterProvider<SectionSnapshot> {
    override val values: Sequence<SectionSnapshot> = PreviewData.states.asSequence()
}

@LightDarkPreviews
@Composable
private fun SectionCardPreview(@PreviewParameter(SectionStateProvider::class) snapshot: SectionSnapshot) {
    PreviewSurface {
        SectionCard(
            snapshot = snapshot,
            formatter = PreviewData.formatter,
            callbacks = SectionCallbacks.None,
            planInitiallyOpen = snapshot.status == SectionStatus.WATER_NOW,
        )
    }
}

@LightDarkPreviews
@Composable
private fun SectionCardQuietPreview() {
    PreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionCard(
                snapshot = PreviewData.quietSnapshot,
                formatter = PreviewData.formatter,
                callbacks = SectionCallbacks.None,
                advice = PreviewData.quietAdvice,
                quiet = PreviewData.quiet,
            )
            SectionCard(
                snapshot = PreviewData.forcedQuietSnapshot,
                formatter = PreviewData.formatter,
                callbacks = SectionCallbacks.None,
                advice = PreviewData.forcedQuietAdvice,
                quiet = PreviewData.longQuiet,
            )
        }
    }
}

/** "Regar más veces para no madrugar" on, and a watering due while already inside the quiet hours. */
@LightDarkPreviews
@Composable
private fun SectionCardSleepPlanPreview() {
    PreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionCard(
                snapshot = PreviewData.sleepPlanSnapshot,
                formatter = PreviewData.formatter,
                callbacks = SectionCallbacks.None,
                advice = PreviewData.sleepPlanAdvice,
                quiet = PreviewData.quiet,
                planInitiallyOpen = true,
            )
            SectionCard(
                snapshot = PreviewData.insideQuietSnapshot,
                formatter = PreviewData.formatter,
                callbacks = SectionCallbacks.None,
                advice = PreviewData.insideQuietAdvice,
                quiet = PreviewData.longQuiet,
            )
        }
    }
}

@LightDarkPreviews
@Composable
private fun StatusChipsPreview() {
    PreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionStatus.entries.forEach { StatusChip(it) }
        }
    }
}

@LightDarkPreviews
@Composable
private fun DropsRowPreview() {
    PreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (5 downTo 0).forEach { DropsRow(filled = it) }
        }
    }
}

@LightDarkPreviews
@Composable
private fun GrowthRingPreview() {
    PreviewSurface {
        GrowthRing(
            progress = 0.33f,
            color = io.github.novisiu.bayario.ui.theme.BayarioTheme.colors.accent("h44"),
            main = "29 h",
            second = "30 min",
            label = "until ripe",
            description = "29 h 30 min until ripe",
        )
    }
}

@LightDarkPreviews
@Composable
private fun SummaryCardPreview() {
    PreviewSurface { SummaryCard(PreviewData.mainState, PreviewData.formatter) }
}

@Preview(name = "Pantalla principal · claro", widthDp = 392, heightDp = 2300)
@Preview(
    name = "Pantalla principal · oscuro",
    widthDp = 392,
    heightDp = 2300,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES or android.content.res.Configuration.UI_MODE_TYPE_NORMAL,
)
@Composable
private fun MainContentPreview() {
    PreviewSurface(padding = false) {
        MainContent(
            state = PreviewData.mainState,
            actions = MainActions.None,
            snackbarHostState = remember { SnackbarHostState() },
        )
    }
}

@Preview(name = "Sin permisos", widthDp = 392, heightDp = 900)
@Composable
private fun MainContentBannersPreview() {
    PreviewSurface(padding = false) {
        MainContent(
            state = PreviewData.mainState,
            actions = MainActions.None,
            snackbarHostState = remember { SnackbarHostState() },
            permissions = PermissionStatus(notifications = false, exactAlarms = false, batteryUnrestricted = false),
        )
    }
}

// ---- Large font, narrow screen and phone sideways ---------------------------------------------

/** Font at 200 % (Ajustes → Pantalla → Tamaño y estilo de fuente): everything one under another. */
@Preview(name = "Letra 200 %", widthDp = 392, heightDp = 1700, fontScale = 2f)
@Composable
private fun SectionCardLargeFontPreview() {
    PreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionCard(PreviewData.states[2], PreviewData.formatter, SectionCallbacks.None)
            SectionCard(PreviewData.states[4], PreviewData.formatter, SectionCallbacks.None)
        }
    }
}

/** A small phone (320 dp wide): the ring goes above the next watering. */
@Preview(name = "Pantalla estrecha", widthDp = 320, heightDp = 1200)
@Composable
private fun SectionCardNarrowPreview() {
    PreviewSurface {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionCard(PreviewData.states[3], PreviewData.formatter, SectionCallbacks.None)
            SectionCard(
                snapshot = PreviewData.sleepPlanSnapshot,
                formatter = PreviewData.formatter,
                callbacks = SectionCallbacks.None,
                advice = PreviewData.sleepPlanAdvice,
                quiet = PreviewData.quiet,
            )
        }
    }
}

/** Phone sideways: two columns of cards; the summary takes the full width. */
@Preview(name = "Horizontal", widthDp = 891, heightDp = 1300)
@Preview(
    name = "Horizontal · oscuro",
    widthDp = 891,
    heightDp = 1300,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES or android.content.res.Configuration.UI_MODE_TYPE_NORMAL,
)
@Composable
private fun MainContentLandscapePreview() {
    PreviewSurface(padding = false) {
        MainContent(
            state = PreviewData.mainState,
            actions = MainActions.None,
            snackbarHostState = remember { SnackbarHostState() },
        )
    }
}

/** The main screen in Spanish (values-es), to check that every text has its translation. */
@Preview(name = "Español", locale = "es", widthDp = 392, heightDp = 2300)
@Composable
private fun MainContentSpanishPreview() {
    PreviewSurface(padding = false) {
        MainContent(
            state = PreviewData.mainState,
            actions = MainActions.None,
            snackbarHostState = remember { SnackbarHostState() },
        )
    }
}

/** The main screen in Simplified Chinese (values-b+zh+Hans). */
@Preview(name = "中文", locale = "zh-rCN", widthDp = 392, heightDp = 2300)
@Composable
private fun MainContentChinesePreview() {
    PreviewSurface(padding = false) {
        MainContent(
            state = PreviewData.mainState,
            actions = MainActions.None,
            snackbarHostState = remember { SnackbarHostState() },
        )
    }
}
