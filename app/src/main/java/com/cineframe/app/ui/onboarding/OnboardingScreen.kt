package com.cineframe.app.ui.onboarding

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.cineframe.app.data.Tastes
import com.cineframe.app.ui.components.FrameMark
import com.cineframe.app.ui.theme.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(keyReady: Boolean, onStart: (String, String, Set<String>) -> Unit) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(if (keyReady) 1 else 0) }
    var apiKey by rememberSaveable { mutableStateOf("") }
    var baseUrl by rememberSaveable { mutableStateOf("") }
    var advanced by rememberSaveable { mutableStateOf(false) }
    // Comma-joined keys are bundle-safe; a Set is not.
    var tasteKeys by rememberSaveable { mutableStateOf("") }
    val chosen = tasteKeys.split(',').filter { it.isNotBlank() }.toSet()
    Column(Modifier.fillMaxSize().background(Paper).statusBarsPadding().imePadding().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
            OnboardingTicket()
            Spacer(Modifier.height(24.dp))
            if (step == 0) {
                Text("Connect your catalog", color = Ink, style = MaterialTheme.typography.titleLarge)
                Text("A TMDB API key loads titles, artwork and episodes. Your watchlist stays on this device.",
                    Modifier.padding(top = 6.dp, bottom = 14.dp), color = MutedInk, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(apiKey, { apiKey = it }, Modifier.fillMaxWidth(), label = { Text("TMDB API key") },
                    shape = SoftShape, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                TextButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.themoviedb.org/settings/api")))
                    }
                }) {
                    Text("Get a key from TMDB"); Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.padding(start = 6.dp).size(16.dp))
                }
                HorizontalDivider(color = Hairline)
                TextButton(onClick = { advanced = !advanced }) { Text(if (advanced) "Hide custom server" else "Use a custom catalog server") }
                if (advanced) OutlinedTextField(baseUrl, { baseUrl = it }, Modifier.fillMaxWidth(), label = { Text("API base URL") },
                    shape = SoftShape, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                Spacer(Modifier.height(16.dp))
                Button(onClick = { step = 1 }, enabled = apiKey.isNotBlank() || baseUrl.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp), shape = PillShape) { Text("Continue") }
                TextButton(onClick = { onStart("", "", emptySet()) }, modifier = Modifier.fillMaxWidth()) { Text("Skip for now") }
            } else {
                Text("What do you like to watch?", color = Ink, style = MaterialTheme.typography.titleLarge)
                Text("Pick a few. Home leads with a For you shelf built from them.",
                    Modifier.padding(top = 6.dp, bottom = 14.dp), color = MutedInk, style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Tastes.options.forEach { taste ->
                        FilterChip(
                            selected = taste.key in chosen,
                            onClick = {
                                val next = if (taste.key in chosen) chosen - taste.key else chosen + taste.key
                                tasteKeys = next.joinToString(",")
                            },
                            label = { Text(taste.label) },
                            shape = PillShape,
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                Button(onClick = { onStart(apiKey, baseUrl, chosen) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp), shape = PillShape) {
                    Text(if (chosen.isEmpty()) "Start without picks" else "Start watching")
                }
                if (!keyReady) TextButton(onClick = { step = 0 }, modifier = Modifier.fillMaxWidth()) { Text("Back") }
            }
        }
    }
}

@Composable
private fun OnboardingTicket() {
    val density = LocalDensity.current
    var footer by remember { mutableIntStateOf(0) }
    val seam = if (footer > 0) footer.toFloat() else with(density) { 46.dp.toPx() }
    val shape = remember(seam) { AdmissionShape(seam) }
    Column(Modifier.fillMaxWidth().clip(shape).background(Petal)) {
        Column(
            Modifier.padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FrameMark(Modifier.size(20.dp), Plum)
                Text("A PRIVATE SCREENING ROOM", color = Plum.copy(alpha = .7f), style = MaterialTheme.typography.labelSmall)
            }
            Text("CineFrame", color = Velvet, style = MaterialTheme.typography.headlineLarge)
            Text("Find a film or series, then keep a list for later.", color = Velvet.copy(alpha = .82f),
                style = MaterialTheme.typography.bodyLarge)
        }
        Canvas(Modifier.fillMaxWidth().height(1.dp).padding(horizontal = 12.dp)) {
            drawLine(Plum.copy(alpha = .4f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2),
                strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())))
        }
        Row(
            Modifier.fillMaxWidth().onSizeChanged { footer = it.height }.padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("ADMIT ONE", color = Plum, style = MaterialTheme.typography.labelSmall)
            Text("Films · Series · Anime", color = Plum.copy(alpha = .78f), style = MaterialTheme.typography.labelMedium)
        }
    }
}
