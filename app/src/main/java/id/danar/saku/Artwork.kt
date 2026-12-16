package id.danar.saku

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

val chocolate=Color(0xff43252e)
val acid=Color(0xffc5f22d)
val lilac=Color(0xffd4b5ea)
val orange=Color(0xffff8b20)
val forest=Color(0xff00634f)
val cream=Color(0xffeee9df)

@Composable fun Buddy(modifier:Modifier=Modifier,wave:Animatable<Float,AnimationVector1D>?=null) {
    val loop=rememberInfiniteTransition(label="Saku")
    val breath by loop.animateFloat(0f,1f,infiniteRepeatable(tween(1300,easing=FastOutSlowInEasing),RepeatMode.Reverse),label="Napas")
    val blink by loop.animateFloat(1f,1f,infiniteRepeatable(keyframes {
        durationMillis=4100
        1f at 0; 1f at 2470; .07f at 2550; 1f at 2650; 1f at 4100
    }),label="Kedip")
    Canvas(modifier.aspectRatio(180f/115f)) {
        val s=size.width/180f
        scale(s,s,Offset.Zero) {
            translate(0f,5f*breath) {
                val gold=Brush.radialGradient(listOf(Color(0xffffc66e),Color(0xffff9122),Color(0xffff7100),Color(0xffdb4701)),Offset(70f,39f),105f)
                drawOval(gold,Offset(23f,4f),Size(134f,158f))
                drawOval(Brush.radialGradient(listOf(Color.White.copy(.25f),Color.Transparent),Offset(64f,30f),32f),Offset(32f,0f),Size(64f,65f))
                for(side in listOf(-1f,1f)) {
                    val phase=wave?.value?:0f
                    val lift=if(side>0) kotlin.math.sin(phase*Math.PI).toFloat() else 0f
                    val swing=kotlin.math.sin(phase*6*Math.PI).toFloat()*lift
                    val hand=Offset(90f+side*67f+lift*7f+swing*4f,86f+breath*4f-lift*39f)
                    rotate(-side*32f+lift*52f+swing*29f,hand) {
                        drawOval(Brush.radialGradient(listOf(Color(0xffffb447),Color(0xffff7b05),Color(0xffdc4b00)),hand-Offset(3f,6f),25f),hand-Offset(13f,19f),Size(26f,38f))
                    }
                    val eye=Offset(90f+side*29f,57f+breath*2f)
                    drawCircle(Brush.radialGradient(listOf(Color(0x80fd5117),Color.Transparent),eye+Offset(side*12f,16f),14f),14f,eye+Offset(side*12f,16f))
                    scale(1f,blink,eye) {
                        drawOval(Brush.radialGradient(listOf(Color(0xff643826),Color(0xff170f11),Color(0xff321c15)),eye-Offset(4f,5f),17f),eye-Offset(11.6f,12.4f),Size(23.2f,24.8f))
                        drawCircle(Color.White,3.8f,eye-Offset(4f,5f))
                        drawCircle(Color.White.copy(.45f),1.5f,eye+Offset(5f,4f))
                    }
                }
                drawArc(Color(0xff6a260c),12f,156f,false,Offset(74f,60f),Size(32f,21f),style=Stroke(3.4f,cap=StrokeCap.Round))
            }
        }
    }
}

private val shapes=mapOf(
    "home" to "M2 11L12 2L22 11V22H15V15H9V22H2Z",
    "stats" to "M2 3H7V20H2ZM10 8H15V20H10ZM18 12H23V20H18ZM1 21H24V23H1Z",
    "profile" to "M12 2A6 6 0 1 1 12 14A6 6 0 1 1 12 2M2 22Q3 14 12 14Q21 14 22 22Z",
    "Makanan" to "M3 2H5V8H7V2H9V8H11V2H13V9Q13 12 9.5 13V22H6.5V13Q3 12 3 9ZM16 14V9Q16 3 21 2V22H18V14Z",
    "Transportasi" to "M2 11L5 4H19L22 11V21H18V18H6V21H2ZM5 11H19L17 6H7ZM4 13V16H7V13ZM17 13V16H20V13Z",
    "Belanja" to "M3 7H21L23 22H1ZM6 7Q6 1 12 1Q18 1 18 7H15Q15 4 12 4Q9 4 9 7Z",
    "Kesehatan" to "M8 2H16V8H22V16H16V22H8V16H2V8H8Z",
    "Hiburan" to "M5 2L22 12L5 22Z",
    "coin" to "M12 1A11 11 0 1 1 12 23A11 11 0 1 1 12 1M12 5L7 12L12 19L17 12Z",
    "flame" to "M13 1Q14 8 18 9L19 6Q26 20 12 23Q-2 20 6 8L8 12Q12 9 13 1Z",
    "other" to "M12 1L15 9L23 12L15 15L12 23L9 15L1 12L9 9Z"
)
@Composable fun Glyph(name:String,tint:Color,modifier:Modifier=Modifier.size(23.dp)) {
    val path=remember(name) { PathParser().parsePathString(shapes[name]?:shapes.getValue("other")).toPath().apply { fillType=PathFillType.EvenOdd } }
    Canvas(modifier) { scale(size.width/24f,size.height/24f,Offset.Zero) { drawPath(path,tint) } }
}
