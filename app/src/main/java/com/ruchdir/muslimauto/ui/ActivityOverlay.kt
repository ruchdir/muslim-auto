package com.ruchdir.muslimauto.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.ruchdir.muslimauto.ui.theme.MuslimAutoColors
import com.ruchdir.muslimauto.ui.theme.MuslimAutoDark
import com.ruchdir.muslimauto.ui.theme.SystemBarIcons

/*
 * Full-screen pages drawn in the activity window. A separate Dialog window can end up shifted below
 * the status bar on newer Android, which cuts off whatever sits at the bottom of the page.
 */

private val LocalOverlayLayers =
    staticCompositionLocalOf<MutableList<State<@Composable () -> Unit>>?> { null }

/** Wraps the whole screen; pages opened with [ActivityOverlay] are drawn above [content]. */
@Composable
fun ActivityOverlayRoot(content: @Composable () -> Unit) {
    val layers = remember { mutableStateListOf<State<@Composable () -> Unit>>() }
    CompositionLocalProvider(LocalOverlayLayers provides layers) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Only the top page is read out: what it covers is hidden from screen readers too.
            Box(modifier = coveredWhen(layers.isNotEmpty()), propagateMinConstraints = true) { content() }
            layers.forEachIndexed { index, layer ->
                key(layer) {
                    Box(modifier = coveredWhen(index < layers.lastIndex), propagateMinConstraints = true) {
                        layer.value()
                    }
                }
            }
        }
    }
}

internal fun coveredWhen(covered: Boolean): Modifier =
    if (covered) Modifier.fillMaxSize().clearAndSetSemantics {} else Modifier.fillMaxSize()

/** Shows [content] over the whole screen for as long as this call stays in the composition. */
@Composable
fun ActivityOverlay(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val page: @Composable () -> Unit = {
        BackHandler(onBack = onDismiss)
        // The Surface also stops touches from reaching the screen underneath.
        Surface(modifier = Modifier.fillMaxSize(), color = MuslimAutoColors.Canvas) { content() }
    }
    val layers = LocalOverlayLayers.current
    if (layers == null) {
        page()
        return
    }
    val latest = rememberUpdatedState(page)
    DisposableEffect(layers) {
        layers.add(latest)
        onDispose { layers.remove(latest) }
    }
}

/** An [ActivityOverlay] that stays dark in both themes, with status bar icons to match. */
@Composable
fun DarkActivityOverlay(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ActivityOverlay(onDismiss = onDismiss) {
        MuslimAutoDark {
            SystemBarIcons(onLightBackground = false)
            content()
        }
    }
}
