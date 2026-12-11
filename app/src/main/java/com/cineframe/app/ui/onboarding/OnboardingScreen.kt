package com.cineframe.app.ui.onboarding

import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.cineframe.app.ui.components.FrameMark
import com.cineframe.app.ui.theme.*

@Composable
fun OnboardingScreen(onStart: (String, String) -> Unit) {
    val context = LocalContext.current
    var apiKey by rememberSaveable { mutableStateOf("") }
    var baseUrl by rememberSaveable { mutableStateOf("") }
    var advanced by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Paper).statusBarsPadding().imePadding().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
            Column(Modifier.fillMaxWidth().background(Petal, CardShape).padding(24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FrameMark(Modifier.size(50.dp), Plum)
                Text("CineFrame", color = Velvet, style = MaterialTheme.typography.headlineLarge)
                Text("Find a film or series and keep a list for later.", color = Velvet, style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(Modifier.height(24.dp))
            Text("Connect your catalog", color = Ink, style = MaterialTheme.typography.titleLarge)
            Text("A TMDB API key loads titles, artwork and episodes. Your watchlist stays on this device.",
                Modifier.padding(top = 6.dp, bottom = 14.dp), color = MutedInk, style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(apiKey, { apiKey = it }, Modifier.fillMaxWidth(), label = { Text("TMDB API key") },
                shape = SoftShape, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.themoviedb.org/settings/api"))) }) {
                Text("Get a key from TMDB"); Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.padding(start = 6.dp).size(16.dp))
            }
            HorizontalDivider(color = Hairline)
            TextButton(onClick = { advanced = !advanced }) { Text(if (advanced) "Hide custom server" else "Use a custom catalog server") }
            if (advanced) OutlinedTextField(baseUrl, { baseUrl = it }, Modifier.fillMaxWidth(), label = { Text("API base URL") },
                shape = SoftShape, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
            Spacer(Modifier.height(16.dp))
            Button(onClick = { onStart(apiKey, baseUrl) }, enabled = apiKey.isNotBlank() || baseUrl.isNotBlank(),
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp), shape = PillShape) { Text("Open CineFrame") }
            TextButton(onClick = { onStart("", "") }, modifier = Modifier.fillMaxWidth()) { Text("Skip for now") }
        }
    }
}
