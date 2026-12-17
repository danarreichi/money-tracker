package id.danar.saku

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlin.math.*
import kotlinx.coroutines.launch

internal const val RIPPLE_FADE_MS = 460

// Place inside the shape clip, before the background. No delay from scrollable parents.
internal fun Modifier.touchRipple(onCard: Boolean = false, enabled: Boolean = true) = composed {
    val canPress by rememberUpdatedState(enabled)
    val rippleColor = if (onCard && androidx.compose.foundation.isSystemInDarkTheme()) Color.White else Color.Black
    var origin by remember { mutableStateOf(Offset.Zero) }
    var spread by remember { mutableFloatStateOf(0f) }
    var opacity by remember { mutableFloatStateOf(0f) }
    this.pointerInput(Unit) {
        try {
            coroutineScope {
                var grow: Job? = null
                var fade: Job? = null
                awaitEachGesture {
                    // Observe before Material controls consume the release.
                    val down = awaitFirstDown(false, PointerEventPass.Initial)
                    if (!canPress) return@awaitEachGesture
                    grow?.cancel()
                    fade?.cancel()
                    origin = down.position
                    spread = 0f
                    opacity = .15f
                    grow = launch {
                        animate(0f, 1f, animationSpec = tween(370, easing = LinearOutSlowInEasing)) { v, _ ->
                            spread = v
                        }
                    }
                    if (waitForUpOrCancellation(PointerEventPass.Initial) == null) {
                        grow?.cancel()
                        opacity = 0f
                    } else {
                        fade = launch {
                            animate(.15f, 0f, animationSpec = tween(RIPPLE_FADE_MS, delayMillis = 80, easing = LinearEasing)) { v, _ ->
                                opacity = v
                            }
                        }
                    }
                }
            }
        } finally {
            opacity = 0f
        }
    }.drawWithContent {
        drawContent()
        if (opacity > 0f) {
            val dx = max(origin.x, size.width - origin.x)
            val dy = max(origin.y, size.height - origin.y)
            val start = 12.dp.toPx()
            drawCircle(rippleColor, start + (hypot(dx, dy) - start) * spread, origin, alpha = opacity)
        }
    }
}

internal fun Modifier.rippleClick(enabled: Boolean = true, onClick: () -> Unit) = composed {
    clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null, enabled = enabled, onClick = onClick
    ).touchRipple(onCard = true, enabled = enabled)
}

// Observe without consuming. Clickable/selectable still own clicks and scroll cancellation.
internal fun Modifier.touchScale(depth: Float = .045f) = composed {
    var compression by remember { mutableFloatStateOf(0f) }
    this.pointerInput(Unit) {
        try {
            coroutineScope {
                var rebound: Job? = null
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    rebound?.cancel()
                    compression = 1f
                    val up = waitForUpOrCancellation()
                    if (up == null) {
                        compression = 0f
                    } else {
                        rebound = launch {
                            animate(1f, 0f, animationSpec = tween(155, easing = LinearOutSlowInEasing)) { value, _ ->
                                compression = value
                            }
                        }
                    }
                }
            }
        } finally {
            compression = 0f
        }
    }.graphicsLayer {
        val scale = 1f - depth * compression
        scaleX = scale
        scaleY = scale
    }
}

internal fun Modifier.homePress(click:()->Unit)=composed {
    val interactions=remember { MutableInteractionSource() }
    this.clickable(interactionSource=interactions,indication=null,role=Role.Button,onClick=click)
        .touchScale()
}

internal fun Modifier.arrive(clock:Animatable<Float,AnimationVector1D>,delay:Int)=graphicsLayer {
    val t=((clock.value-delay)/330f).coerceIn(0f,1f)
    val eased=1f-(1f-t)*(1f-t)*(1f-t)
    alpha=eased
    translationY=(1f-eased)*15.dp.toPx()
}

@Composable internal fun GreetingBuddy(clock:Animatable<Float,AnimationVector1D>) {
    val wave = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var waving by remember { mutableStateOf(false) }
    val arrived by remember(clock) {
        derivedStateOf { clock.value >= 100f + 445f }
    }
    fun greet() {
        if (!arrived || waving) return
        waving = true
        scope.launch {
            try {
                wave.snapTo(0f)
                wave.animateTo(1f, tween(850, easing = LinearEasing))
            } finally {
                waving = false
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(116.dp),contentAlignment=Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxSize()) {
            val progress=wave.value
            if(progress>0f && progress<1f) {
                for(i in 0..7) {
                    val t=((progress-.04f*(i%4))/.84f).coerceIn(0f,1f)
                    val side=if(i%2==0) -1f else 1f
                    val x=center.x+side*(68f+(1-(1-t)*(1-t))*(27+9*(i%4)))*density
                    val y=size.height-(24f+10f*(i/2)+45f*t+19f*sin(t*PI).toFloat())*density
                    val radius=sin(t*PI).toFloat().coerceAtLeast(0f)*(4+i%3)*density
                    val color=when(i%3){0->acid;1->lilac;else->orange}
                    if(i%3==2) drawCircle(color,radius*.6f,Offset(x,y))
                    else drawPath(Path().apply {
                        moveTo(x,y-radius)
                        lineTo(x+radius*.3f,y-radius*.3f);lineTo(x+radius,y)
                        lineTo(x+radius*.3f,y+radius*.3f);lineTo(x,y+radius)
                        lineTo(x-radius*.3f,y+radius*.3f);lineTo(x-radius,y)
                        lineTo(x-radius*.3f,y-radius*.3f);close()
                    },color)
                }
            }
        }
        Buddy(Modifier.width(178.dp).clickable(
            interactionSource=remember {MutableInteractionSource()}, indication=null,
            enabled = arrived && !waving, role = Role.Button,
            onClickLabel = "Sapa maskot Saku", onClick = { greet() })
            .graphicsLayer {
                val intro=((clock.value-100f)/445f).coerceIn(0f,1f)
                val p=wave.value
                val sway=sin(p*PI).toFloat()
                val bounce=sin(p*PI*4).toFloat()*sway
                translationY=(1-intro)*(1-intro)*(1-intro)*115.dp.toPx()
                transformOrigin=TransformOrigin(.5f,1f)
                scaleX=1f+.06f*bounce
                scaleY=1f-.065f*bounce
                rotationZ=7f*bounce
            },wave)
    }
}
