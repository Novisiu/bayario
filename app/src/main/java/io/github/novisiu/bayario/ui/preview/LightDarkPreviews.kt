package io.github.novisiu.bayario.ui.preview

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.novisiu.bayario.ui.theme.BayarioTheme

/** Shows a @Composable twice: light theme and dark theme. */
@Preview(name = "Claro", group = "Bayario", widthDp = 392)
@Preview(
    name = "Oscuro",
    group = "Bayario",
    widthDp = 392,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
annotation class LightDarkPreviews

/** Theme + background for previews (follows the preview's light/dark mode). */
@Composable
fun PreviewSurface(padding: Boolean = true, content: @Composable () -> Unit) {
    BayarioTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Box(modifier = if (padding) Modifier.padding(16.dp) else Modifier) { content() }
        }
    }
}
