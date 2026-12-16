package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AssistantStatus
import com.example.ui.components.ChatLog
import com.example.ui.components.MicButtonDock
import com.example.ui.components.NotesDrawer
import com.example.ui.components.Orb
import com.example.ui.components.SettingsPanel
import com.example.ui.theme.JarvisBorderCyan
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisCyanSoft
import com.example.ui.theme.JarvisDeepBlue
import com.example.ui.theme.JarvisDeepSpace
import com.example.ui.theme.JarvisMidnight
import com.example.ui.theme.JarvisSurface
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary
import com.example.ui.theme.JarvisWarningAmber
import com.example.ui.theme.PardhanJarvisTheme
import com.example.viewmodel.JarvisUiEvent
import com.example.viewmodel.JarvisViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PardhanJarvisTheme {
                PardhanJarvisApp()
            }
        }
    }
}

@Composable
fun PardhanJarvisApp(viewModel: JarvisViewModel = viewModel()) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val status by viewModel.assistantStatus.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()

    val hasMicPermission = {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.onPermissionGrantedForMic(startWakeOrListen = true)
        } else {
            viewModel.onMicPermissionDenied()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        // Even if denied, in-app alert & speech still work cleanly
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                JarvisUiEvent.RequestNotificationPermission -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                is JarvisUiEvent.OpenUrl -> {
                    viewModel.openExternalUrl(event.url)
                }
            }
        }
    }

    // Resume Wake Word listening automatically on startup if already enabled and permitted
    LaunchedEffect(uiState.wakeWordEnabled, uiState.apiKey) {
        if (uiState.wakeWordEnabled && uiState.apiKey.isNotBlank()) {
            if (hasMicPermission()) {
                viewModel.onPermissionGrantedForMic(startWakeOrListen = true)
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        JarvisDeepSpace,
                        JarvisMidnight,
                        JarvisDeepSpace,
                    ),
                ),
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .windowInsetsPadding(WindowInsets.statusBars)
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header
            JarvisHeader(
                notesCount = uiState.notes.size,
                hasMessages = uiState.messages.isNotEmpty(),
                onOpenNotes = { viewModel.openNotesDrawer() },
                onClearChat = { viewModel.clearChat() },
                onOpenSettings = { viewModel.openSettings() },
            )

            // Wake word toggle bar
            WakeWordBar(
                enabled = uiState.wakeWordEnabled,
                onToggle = { enabled ->
                    if (enabled && !hasMicPermission()) {
                        viewModel.setWakeWordEnabled(true, hasMicPermission = false)
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else {
                        viewModel.setWakeWordEnabled(enabled, hasMicPermission = hasMicPermission())
                    }
                },
            )

            // Missing API Key warning banner
            AnimatedVisibility(visible = uiState.apiKey.isBlank()) {
                Surface(
                    color = JarvisWarningAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, JarvisWarningAmber.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clickable { viewModel.openSettings() }
                        .testTag("api_key_missing_banner"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = JarvisWarningAmber,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.api_key_missing_banner),
                            style = MaterialTheme.typography.bodyMedium,
                            color = JarvisTextPrimary,
                        )
                    }
                }
            }

            // Central Animated Orb + Status Text + Active Timer
            Orb(
                status = status,
                partialTranscript = partialTranscript,
                activeTimer = uiState.activeTimer,
                onCancelTimer = { viewModel.cancelTimer() },
            )

            // Conversation Log
            ChatLog(
                messages = uiState.messages,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )

            // Bottom Mic + Text Fallback + Stop Speaking Dock
            MicButtonDock(
                inputText = uiState.inputText,
                onInputTextChange = { viewModel.updateInputText(it) },
                onSendText = { viewModel.sendTypedInput() },
                isListening = status == AssistantStatus.LISTENING,
                isSpeaking = status == AssistantStatus.SPEAKING,
                isApiKeyPresent = uiState.apiKey.isNotBlank(),
                onMicClick = {
                    if (hasMicPermission()) {
                        viewModel.toggleListening()
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                onStopSpeaking = { viewModel.stopSpeaking() },
            )
        }
    }

    if (uiState.showSettings) {
        SettingsPanel(
            currentApiKey = uiState.apiKey,
            onSaveApiKey = { viewModel.saveApiKey(it) },
            onClearApiKey = { viewModel.clearApiKey() },
            onDismiss = { viewModel.closeSettings() },
        )
    }

    if (uiState.showNotesDrawer) {
        NotesDrawer(
            notes = uiState.notes,
            onDeleteNote = { viewModel.deleteNote(it) },
            onClearAllNotes = { viewModel.clearAllNotes() },
            onDismiss = { viewModel.closeNotesDrawer() },
        )
    }
}

@Composable
private fun JarvisHeader(
    notesCount: Int,
    hasMessages: Boolean,
    onOpenNotes: () -> Unit,
    onClearChat: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.header_title),
                style = MaterialTheme.typography.titleLarge,
                color = JarvisCyan,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("header_title"),
            )
            Text(
                text = "AI VOICE SYSTEM",
                style = MaterialTheme.typography.labelSmall,
                color = JarvisTextSecondary,
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onOpenNotes,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("notes_button"),
            ) {
                BadgedBox(
                    badge = {
                        if (notesCount > 0) {
                            Badge(
                                containerColor = JarvisCyan,
                                contentColor = JarvisDeepSpace,
                            ) {
                                Text(notesCount.toString())
                            }
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.StickyNote2,
                        contentDescription = stringResource(R.string.cd_notes),
                        tint = JarvisCyanSoft,
                    )
                }
            }

            IconButton(
                onClick = onClearChat,
                enabled = hasMessages,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("clear_chat_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteSweep,
                    contentDescription = stringResource(R.string.cd_clear_chat),
                    tint = if (hasMessages) JarvisTextPrimary else JarvisTextSecondary.copy(alpha = 0.4f),
                )
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("settings_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                    tint = JarvisCyan,
                )
            }
        }
    }
}

@Composable
private fun WakeWordBar(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Surface(
        color = JarvisSurface.copy(alpha = 0.72f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) JarvisCyan.copy(alpha = 0.75f) else JarvisBorderCyan.copy(alpha = 0.55f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Hearing,
                    contentDescription = null,
                    tint = if (enabled) JarvisCyan else JarvisTextSecondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.wake_word_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (enabled) JarvisCyanSoft else JarvisTextSecondary,
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = JarvisDeepSpace,
                    checkedTrackColor = JarvisCyan,
                    uncheckedThumbColor = JarvisTextSecondary,
                    uncheckedTrackColor = JarvisDeepBlue.copy(alpha = 0.5f),
                ),
                modifier = Modifier.testTag("wake_word_switch"),
            )
        }
    }
}
