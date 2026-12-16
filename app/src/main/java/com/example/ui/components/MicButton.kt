package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.JarvisAlertRed
import com.example.ui.theme.JarvisBorderCyan
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisDeepBlue
import com.example.ui.theme.JarvisDeepSpace
import com.example.ui.theme.JarvisElectricBlue
import com.example.ui.theme.JarvisSurface
import com.example.ui.theme.JarvisTextPrimary
import com.example.ui.theme.JarvisTextSecondary

// Bottom dock with text input fallback, large glowing mic button, and stop-speaking control
@Composable
fun MicButtonDock(
    inputText: String,
    onInputTextChange: (String) -> Unit,
    onSendText: () -> Unit,
    isListening: Boolean,
    isSpeaking: Boolean,
    isApiKeyPresent: Boolean,
    onMicClick: () -> Unit,
    onStopSpeaking: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pulseTransition = rememberInfiniteTransition(label = "mic_pulse")
    val micScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening) 1.09f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(700),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mic_scale",
    )

    Surface(
        color = JarvisSurface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, JarvisBorderCyan.copy(alpha = 0.6f)),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Fallback text input row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputTextChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.type_hint),
                            color = JarvisTextSecondary,
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = JarvisCyan,
                        unfocusedBorderColor = JarvisBorderCyan,
                        focusedTextColor = JarvisTextPrimary,
                        unfocusedTextColor = JarvisTextPrimary,
                        cursorColor = JarvisCyan,
                        focusedContainerColor = JarvisDeepSpace.copy(alpha = 0.7f),
                        unfocusedContainerColor = JarvisDeepSpace.copy(alpha = 0.5f),
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSendText() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("text_fallback_input"),
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = onSendText,
                    enabled = inputText.isNotBlank(),
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = JarvisElectricBlue,
                        contentColor = JarvisTextPrimary,
                        disabledContainerColor = JarvisDeepBlue.copy(alpha = 0.4f),
                        disabledContentColor = JarvisTextSecondary.copy(alpha = 0.5f),
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("send_text_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.cd_send_message),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Mic and Stop Speaking row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Big Mic button
                Surface(
                    onClick = onMicClick,
                    enabled = isApiKeyPresent,
                    shape = CircleShape,
                    color = when {
                        !isApiKeyPresent -> JarvisDeepBlue.copy(alpha = 0.35f)
                        isListening -> JarvisAlertRed.copy(alpha = 0.9f)
                        else -> JarvisCyan
                    },
                    border = BorderStroke(
                        width = 2.dp,
                        color = when {
                            !isApiKeyPresent -> JarvisBorderCyan.copy(alpha = 0.4f)
                            isListening -> JarvisAlertRed
                            else -> JarvisTextPrimary.copy(alpha = 0.5f)
                        },
                    ),
                    shadowElevation = if (isApiKeyPresent) 10.dp else 0.dp,
                    modifier = Modifier
                        .size(70.dp)
                        .scale(if (isListening) micScale else 1f)
                        .testTag("mic_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isApiKeyPresent) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                            contentDescription = if (isListening) {
                                stringResource(R.string.cd_mic_stop)
                            } else {
                                stringResource(R.string.cd_mic_start)
                            },
                            tint = when {
                                !isApiKeyPresent -> JarvisTextSecondary.copy(alpha = 0.55f)
                                isListening -> JarvisTextPrimary
                                else -> JarvisDeepSpace
                            },
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }

                // Stop speaking button (shown prominently when speaking, or always accessible)
                AnimatedVisibility(visible = isSpeaking) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(modifier = Modifier.width(18.dp))
                        Surface(
                            onClick = onStopSpeaking,
                            shape = RoundedCornerShape(50),
                            color = JarvisAlertRed.copy(alpha = 0.18f),
                            border = BorderStroke(1.5.dp, JarvisAlertRed.copy(alpha = 0.85f)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("stop_speaking_button"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = stringResource(R.string.cd_stop_speaking),
                                    tint = JarvisAlertRed,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Chup karo",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = JarvisAlertRed,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
