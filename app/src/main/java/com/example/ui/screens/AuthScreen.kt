package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.onGoogleSignInClicked
import com.example.ui.components.PersonalMark
import com.example.ui.components.WorkspaceBackdrop
import com.example.ui.theme.*

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onBackToLocal: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember(context) { CredentialManager.create(context) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    // The parent already restores a signed-in Firebase session. Open the picker only on tap.
    WorkspaceBackdrop {
        Column(
            Modifier.align(Alignment.Center).windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 460.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PersonalMark(Modifier.size(176.dp))
            Spacer(Modifier.height(28.dp))
            Text("Personal AI", style = MaterialTheme.typography.displayLarge, color = TextPrimary)
            Spacer(Modifier.height(12.dp))
            Text(
                "Ask a question, plan your day or pick up where you left off in Study.",
                style = MaterialTheme.typography.bodyLarge, color = TextSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(44.dp))
            Button(
                onClick = {
                    error = null
                    busy = true
                    onGoogleSignInClicked(
                        context = context, credentialManager = manager, scope = scope,
                        onAuthSuccess = { busy = false; onAuthSuccess() },
                        onAuthError = { busy = false; error = it },
                        onAuthCancelled = { busy = false },
                    )
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("google_sign_in_button"),
                shape = RoundedCornerShape(18.dp),
            ) {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                }
                Text(if (busy) "Signing in…" else "Sign in with Google", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                error ?: "Sync tasks, chats and study milestones across devices.",
                color = if (error == null) TextSecondary else NeonRose,
                style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
            )
            if (onBackToLocal != null) {
                Spacer(Modifier.height(20.dp))
                TextButton(onClick = onBackToLocal, enabled = !busy, modifier = Modifier.testTag("back_to_local_button")) {
                    Text("Continue without signing in", color = TextPrimary)
                }
                Text("Save on this device only", style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
        }
    }
}
