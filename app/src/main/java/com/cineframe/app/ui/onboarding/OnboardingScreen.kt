package com.cineframe.app.ui.onboarding

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.cineframe.app.ui.components.FrameMark
import com.cineframe.app.ui.theme.Black
import com.cineframe.app.ui.theme.CardShape
import com.cineframe.app.ui.theme.Hairline
import com.cineframe.app.ui.theme.PillShape
import com.cineframe.app.ui.theme.PlateInk
import com.cineframe.app.ui.theme.TextMuted
import com.cineframe.app.ui.theme.TextPrimary
import com.cineframe.app.ui.theme.Ticket

@Composable
fun OnboardingScreen(onStart: (apiKey: String, baseUrl: String) -> Unit) {
    val context = LocalContext.current
    var apiKey by rememberSaveable { mutableStateOf("") }
    var baseUrl by rememberSaveable { mutableStateOf("") }
    var advanced by remember { mutableStateOf(false) }
    val canStart = apiKey.isNotBlank() || baseUrl.isNotBlank()

    Column(
        Modifier
            .fillMaxSize()
            .background(Black)
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        Spacer(Modifier.height(28.dp))
        FrameMark(Modifier.size(56.dp), Ticket)
        Spacer(Modifier.height(14.dp))
        Text(
            "CineFrame",
            color = TextPrimary,
            style = MaterialTheme.typography.displayLarge,
        )
        Text(
            "Find a film, save it for later or pick up a series where you left off.",
            color = TextMuted,
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(28.dp))
        Text("Connect your catalog", color = TextPrimary, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(
            "Enter a TMDB API key to load titles, artwork and episodes. Your watchlist stays on this device.",
            color = TextMuted,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("TMDB API key") },
            singleLine = true,
            shape = CardShape,
            visualTransformation = PasswordVisualTransformation(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                focusedBorderColor = Color.White.copy(alpha = 0.5f),
                unfocusedBorderColor = Hairline,
                cursorColor = Color.White,
                focusedLabelColor = TextMuted,
                unfocusedLabelColor = TextMuted,
            ),
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.themoviedb.org/settings/api")))
            }) {
                Text("Get a free key from TMDB", color = TextPrimary)
                Spacer(Modifier.size(4.dp))
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(15.dp))
            }
        }

        TextButton(onClick = { advanced = !advanced }) {
            Text(if (advanced) "Hide advanced" else "Advanced: use a self-hosted proxy", color = TextMuted)
        }
        if (advanced) {
            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("API base URL") },
                placeholder = { Text("https://api.themoviedb.org/3", color = TextMuted.copy(alpha = 0.5f)) },
                singleLine = true,
                shape = CardShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedBorderColor = Color.White.copy(alpha = 0.5f),
                    unfocusedBorderColor = Hairline,
                    cursorColor = Color.White,
                    focusedLabelColor = TextMuted,
                    unfocusedLabelColor = TextMuted,
                ),
            )
        }

        Spacer(Modifier.height(24.dp))
        Button(
            onClick = { onStart(apiKey, baseUrl) },
            enabled = canStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = PillShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = Ticket,
                contentColor = PlateInk,
                disabledContainerColor = Color.White.copy(alpha = 0.14f),
                disabledContentColor = TextMuted,
            ),
        ) {
            Text("Open CineFrame", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = { onStart("", "") }, modifier = Modifier.fillMaxWidth()) {
            Text("Skip for now", color = TextMuted)
        }
        Spacer(Modifier.height(30.dp))
    }
}
