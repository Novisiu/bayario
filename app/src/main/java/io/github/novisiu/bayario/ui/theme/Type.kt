package io.github.novisiu.bayario.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** System font (respects the user's font choice); Material 3 scale. */
internal val BayarioTypography = Typography()

/** Text styles of the app that Material 3 does not have. */
object BayarioTextStyles {

    /** Tabular figures: numbers keep the same width, so countdowns don't jump around. */
    private const val TABULAR = "tnum"

    val CountdownMain = TextStyle(fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR)
    val CountdownSecond = TextStyle(fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = TABULAR)
    val GroupTitle = TextStyle(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
    val NextActionValue = TextStyle(fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TABULAR)
    val Numbers = TextStyle(fontFeatureSettings = TABULAR)
}
