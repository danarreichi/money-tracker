package id.danar.saku

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

@Composable
internal fun PageHeader(
    title: String,
    onBack: () -> Unit,
    backEnabled: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
        val interaction = if (backEnabled) Modifier.homePress(onBack).clip(CircleShape).touchRipple(onCard = true)
            else Modifier.semantics { role = Role.Button; disabled() }
        Box(
            Modifier.size(48.dp).semantics { contentDescription = "Kembali" }
                .then(interaction).background(MaterialTheme.colorScheme.surface, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            val tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (backEnabled) 1f else 0.38f)
            Canvas(Modifier.size(24.dp)) {
                val unit = size.minDimension / 24f
                val chevron = Path().apply {
                    moveTo(15f * unit, 6f * unit)
                    lineTo(9f * unit, 12f * unit)
                    lineTo(15f * unit, 18f * unit)
                }
                drawPath(chevron, tint, style = Stroke(
                    width = 2.5f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round
                ))
            }
        }
        Text(title, Modifier.weight(1f).padding(start = 11.dp),
            fontSize = 19.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
        actions()
    }
}
