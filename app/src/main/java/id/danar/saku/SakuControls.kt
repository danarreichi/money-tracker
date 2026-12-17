@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package id.danar.saku

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape

// Keep Material click handling and semantics, with one bounded ripple per control.
@Composable
private fun RippleControl(
    modifier: Modifier, shape: Shape, enabled: Boolean,
    content: @Composable (Modifier) -> Unit
) {
    CompositionLocalProvider(LocalRippleConfiguration provides null) {
        content(modifier.clip(shape).touchRipple(onCard = true, enabled = enabled))
    }
}

@Composable
internal fun SakuButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape, colors: ButtonColors = ButtonDefaults.buttonColors(),
    content: @Composable RowScope.() -> Unit
) = RippleControl(modifier, shape, enabled) {
    Button(onClick, it, enabled, shape = shape, colors = colors, content = content)
}

@Composable
internal fun SakuTextButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) = RippleControl(modifier, ButtonDefaults.textShape, enabled) {
    TextButton(onClick, it, enabled, content = content)
}

@Composable
internal fun SakuOutlinedButton(
    onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) = RippleControl(modifier, ButtonDefaults.outlinedShape, enabled) {
    OutlinedButton(onClick, it, enabled, content = content)
}

@Composable
internal fun SakuSwitch(checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean) =
    RippleControl(Modifier, CircleShape, enabled) {
        Switch(checked, onChange, modifier = it, enabled = enabled)
    }
