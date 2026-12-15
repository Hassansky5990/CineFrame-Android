package com.cineframe.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.cineframe.app.R
import com.cineframe.app.ui.theme.*

@Composable
fun FrameMark(modifier: Modifier = Modifier, color: Color = Accent) {
    Icon(painterResource(R.drawable.ic_curtain), contentDescription = null, modifier = modifier, tint = color)
}

@Composable
fun FilmArt(url: String?, modifier: Modifier = Modifier) {
    Box(modifier.background(Blush), contentAlignment = Alignment.Center) {
        FrameMark(Modifier.fillMaxSize(.34f), color = Plum.copy(alpha = .56f))
        if (url != null) {
            val context = LocalContext.current
            val request = remember(url) { ImageRequest.Builder(context).data(url).crossfade(220).build() }
            AsyncImage(request, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
fun CreditPortrait(name: String, url: String?, modifier: Modifier = Modifier) {
    Box(modifier.background(Blush), contentAlignment = Alignment.Center) {
        val initials = name.split(' ').filter(String::isNotBlank).take(2).joinToString("") { it.first().uppercase() }
        Text(initials, color = Plum, style = MaterialTheme.typography.titleLarge)
        if (url != null) {
            val context = LocalContext.current
            val request = remember(url) { ImageRequest.Builder(context).data(url).crossfade(220).build() }
            AsyncImage(request, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
fun ProgramHeader(title: String, caption: String? = null, onBack: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 8.dp, bottom = 12.dp)) {
        if (onBack != null) BackLink(onBack)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                if (caption != null) Text(caption, Modifier.padding(top = 2.dp), color = TextMuted, style = MaterialTheme.typography.bodyMedium)
            }
            trailing?.invoke()
        }
    }
}

@Composable
fun BackLink(onBack: () -> Unit) {
    TextButton(onClick = onBack, contentPadding = PaddingValues(end = 10.dp), modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, Modifier.size(18.dp))
        Text("Back", Modifier.padding(start = 6.dp))
    }
}

@Composable
fun ChoiceTab(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.clip(CircleShape).selectable(selected, role = Role.Tab, onClick = onClick)
        .heightIn(min = 48.dp).padding(horizontal = 2.dp, vertical = 5.dp), contentAlignment = Alignment.Center) {
        Text(label, Modifier.background(if (selected) Accent else Color.Transparent, CircleShape)
            .padding(horizontal = 13.dp, vertical = 7.dp), color = if (selected) MaterialTheme.colorScheme.onPrimary else TextMuted,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, style = MaterialTheme.typography.labelLarge)
    }
}
