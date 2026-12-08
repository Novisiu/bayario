package io.github.novisiu.bayario.ui.motion

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/**
 * true when the user turned animations off (on Samsung: Ajustes → Accesibilidad →
 * Mejoras de visibilidad → "Quitar animaciones", which sets the animator duration scale to 0).
 *
 * Compose already makes its own animations instant then; this is for the app's own steps,
 * such as the drops filling one by one, which use delays that Compose does not know about.
 */
val LocalReduceMotion = staticCompositionLocalOf { false }

/** Reads the setting, and again every time the app comes back to the front. */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    var reduce by remember { mutableStateOf(readReduceMotion(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { reduce = readReduceMotion(context) }
    return reduce
}

private fun readReduceMotion(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/** [spec] normally; an instant change when the user asked for less motion. */
@Composable
fun <T> motionSpec(spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> =
    if (LocalReduceMotion.current) snap() else spec

/** For things that open: fade + grow, or appear at once with less motion. */
@Composable
fun openTransition(): EnterTransition =
    if (LocalReduceMotion.current) EnterTransition.None else fadeIn() + expandVertically()

/** For things that close: fade + shrink, or disappear at once with less motion. */
@Composable
fun closeTransition(): ExitTransition =
    if (LocalReduceMotion.current) ExitTransition.None else fadeOut() + shrinkVertically()
