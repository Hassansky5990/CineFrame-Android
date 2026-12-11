package com.cineframe.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cineframe.app.ui.theme.*

/** Two offset corners of a projection gate. The opening stays transparent over artwork. */
@Composable
fun FrameMark(modifier: Modifier = Modifier, color: Color = Iris) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawRect(color, Offset(0f, h * .14f), Size(w * .7f, h * .16f))
        drawRect(color, Offset(0f, h * .28f), Size(w * .14f, h * .36f))
        drawRect(color, Offset(w * .3f, h * .70f), Size(w * .7f, h * .16f))
        drawRect(color, Offset(w * .86f, h * .36f), Size(w * .14f, h * .36f))
    }
}

@Composable
fun ProgramHeader(title: String, caption: String? = null, onBack: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().background(Plate).padding(start = if (onBack == null) 20.dp else 4.dp, end = 12.dp, top = 14.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = PlateInk) }
        Column(Modifier.weight(1f)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.displayMedium, color = PlateInk)
            caption?.let { Text(it, color = PlateCaption, style = MaterialTheme.typography.bodyMedium) }
        }
        trailing?.invoke()
    }
}

@Composable
fun ChoiceTab(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(8.dp)).selectable(selected = selected, role = Role.Tab, onClick = onClick)
        .heightIn(min = 48.dp).padding(horizontal = 2.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
        Text(label, Modifier.background(if (selected) Iris else SurfaceHigh, RoundedCornerShape(7.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp), color = if (selected) PlateInk else TextMuted,
            style = MaterialTheme.typography.labelLarge)
    }
}
