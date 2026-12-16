package id.danar.saku

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.*
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

// Each navigation level owns its origin, so nested editors cannot overwrite it.
internal class LaunchOrigin {
    var bounds = androidx.compose.ui.geometry.Rect.Zero
    var color = Color.Transparent
    var radius = 18f
    fun copyFrom(other: LaunchOrigin) {
        bounds = other.bounds
        color = other.color
        radius = other.radius
    }
}
internal val LocalLaunch = staticCompositionLocalOf { LaunchOrigin() }

@Composable
internal fun launchPoint(color: Color, radius: Float = 18f, click: () -> Unit): Pair<Modifier, () -> Unit> {
    val origin = LocalLaunch.current
    val point = remember { LaunchOrigin() }
    val track = Modifier.onGloballyPositioned { point.bounds = it.boundsInRoot() }
    return track to {
        origin.bounds = point.bounds
        origin.color = color
        origin.radius = radius
        click()
    }
}

@Composable
internal fun AnimatedVisibilityScope.containerSurface(origin: LaunchOrigin): Modifier {
    val amount = transition.animateFloat(
        transitionSpec = { tween(if (targetState == EnterExitState.Visible) 370 else 300,
            easing = CubicBezierEasing(.2f, 0f, .15f, 1f)) }, label = "Bentuk halaman"
    ) { if (it == EnterExitState.Visible) 1f else 0f }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val surface = MaterialTheme.colorScheme.background
    return Modifier.fillMaxSize().onGloballyPositioned { offset = it.positionInRoot() }
        .drawWithContent {
            val t = amount.value
            if (t >= 1f || origin.bounds.isEmpty) {
                drawRect(surface)
                drawContent()
            } else if (t > 0f) {
                val from = origin.bounds.translate(-offset)
                val rect = androidx.compose.ui.geometry.lerp(from, Rect(Offset.Zero, size), t)
                val radius = minOf(origin.radius.dp.toPx() * (1f - t), rect.height / 2f, rect.width / 2f)
                val outline = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(radius))) }
                clipPath(outline) {
                    drawRect(surface)
                    val reveal = ((t - .32f) / .68f).coerceIn(0f, 1f)
                    if (reveal > 0f) {
                        scale(.94f + .06f * reveal, pivot = rect.center) { this@drawWithContent.drawContent() }
                    }
                    val tint = androidx.compose.ui.graphics.lerp(origin.color, surface, t)
                    drawRect(tint, alpha = 1f - reveal)
                }
            }
        }
}

// Keep the source mounted, including scroll position, until the reverse animation finishes.
@Composable
internal fun ContainerPages(value: String, root: String, content: @Composable (String) -> Unit) {
    val source = remember { LaunchOrigin() }
    var last by remember { mutableStateOf(value) }
    val open = value != root
    if (open) SideEffect { last = value }
    val visible = remember { MutableTransitionState(open) }
    visible.targetState = open
    Box(Modifier.fillMaxSize()) {
        val covered = open || visible.currentState
        Box(if (covered) Modifier.fillMaxSize().clearAndSetSemantics {} else Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalLaunch provides source) { content(root) }
        }
        if (covered) Box(Modifier.matchParentSize().pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent() }
        })
        androidx.compose.animation.AnimatedVisibility(visibleState = visible, enter = EnterTransition.None, exit = ExitTransition.None) {
            Box(containerSurface(source)) {
                content(if (open) value else last)
            }
        }
        if (!visible.isIdle) Box(Modifier.matchParentSize().pointerInput(Unit) {
            awaitPointerEventScope { while (true) awaitPointerEvent() }
        })
    }
}
