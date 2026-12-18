package com.mgta.bobotalk.presentation

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.mgta.bobotalk.domain.model.CharacterState
import com.mgta.bobotalk.domain.model.TalkMode
import com.mgta.bobotalk.domain.model.VoicePresets
import com.mgta.bobotalk.presentation.components.BoboCharacter
import kotlin.math.sin

@Composable
fun HomeScreen(
    state: HomeUiState,
    viewModel: HomeViewModel,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    var showPermissionDialog by remember { mutableStateOf(false) }
    var showTextInput by remember { mutableStateOf(false) }
    var textInput by remember { mutableStateOf("") }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.onMicrophoneTap()
        }
    }

    fun microphoneTap() {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted || state.isBusy) {
            viewModel.onMicrophoneTap()
        } else {
            showPermissionDialog = true
        }
    }

    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            title = { Text("Microphone permission") },
            text = {
                Text(
                    "BOBO needs your microphone so you can talk and BOBO can repeat " +
                        "your voice or chat with you. Recording only starts when you " +
                        "tap the microphone, and recordings stay in the app's private " +
                        "storage. Speech recognition may use your device's recognition " +
                        "service, which can involve a remote service."
                )
            },
            confirmButton = {
                Button(onClick = {
                    showPermissionDialog = false
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }) { Text("Allow microphone") }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDialog = false }) { Text("Not now") }
            }
        )
    }

    val dark = state.settings.darkMode || isSystemInDarkTheme()
    val background = Brush.verticalGradient(
        if (dark) {
            listOf(Color(0xFF0E211A), Color(0xFF17352A), Color(0xFF1E4636))
        } else {
            listOf(Color(0xFFEAFBF3), Color(0xFFCFF7DF), Color(0xFFFFF1DE))
        }
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
    ) {
        if (state.settings.backgroundAnimation) {
            BackgroundParticles()
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ---------- Top bar ----------
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        "🍃",
                        fontSize = 24.sp,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        "Bo Bo Talk",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        if (state.mode == TalkMode.AI && !state.aiIsRemote) {
                            "BOBO • local demo brain"
                        } else {
                            "BOBO • Talking Pet"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(
                    onClick = {
                        viewModel.updateSettings { it.copy(soundOn = !it.soundOn) }
                    },
                    modifier = Modifier.semantics {
                        contentDescription = if (state.settings.soundOn) {
                            "Turn sound effects off"
                        } else {
                            "Turn sound effects on"
                        }
                    }
                ) {
                    Text(if (state.settings.soundOn) "🔊" else "🔇", fontSize = 22.sp)
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.semantics { contentDescription = "Open settings" }
                ) {
                    Text("⚙️", fontSize = 22.sp)
                }
            }

            Spacer(Modifier.height(8.dp))

            // ---------- Mode chips ----------
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TalkMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.mode == mode,
                        onClick = { viewModel.setMode(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // ---------- Speech bubble ----------
            AnimatedVisibility(
                visible = state.boboText.isNotBlank() || state.userText.isNotBlank(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        if (state.userText.isNotBlank()) {
                            Text(
                                "You: ${state.userText}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(2.dp))
                        }
                        Text(
                            "BOBO: ${state.boboText}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // ---------- Character (55-65% of the screen) ----------
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                BoboCharacter(
                    state = state.characterState,
                    mouthOpen = state.mouthOpen,
                    animationIntensity = state.settings.animationIntensity,
                    interactionsOn = state.settings.interactionsOn,
                    onTapZone = viewModel::onTapZone,
                    onLongPress = viewModel::onLongPress,
                    onSwipe = viewModel::onSwipe,
                    modifier = Modifier
                        .fillMaxHeight(state.settings.characterSize.coerceIn(0.7f, 1.15f))
                        .fillMaxWidth(0.92f)
                )
                if (state.isRecording || state.isListening) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFFE5484D),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 6.dp)
                    ) {
                        Text(
                            if (state.isRecording) "● Recording" else "● Listening",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // ---------- Waveform ----------
            if (state.isRecording || state.waveform.isNotEmpty()) {
                Waveform(levels = state.waveform)
                Spacer(Modifier.height(4.dp))
            }

            Text(
                state.statusText,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.fillMaxWidth()
            )

            // ---------- Error banner ----------
            state.errorMessage?.let { error ->
                Spacer(Modifier.height(6.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = viewModel::dismissError) { Text("OK") }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // ---------- Voice pitch ----------
            if (state.mode == TalkMode.MIMIC) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoicePresets.ALL.forEach { preset ->
                        AssistChip(
                            onClick = {
                                viewModel.updateSettings {
                                    it.copy(pitch = preset.pitch, playbackSpeed = preset.speed)
                                }
                            },
                            label = { Text("${preset.name} ${preset.pitch}x") }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Pitch", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = state.settings.pitch,
                        onValueChange = { value ->
                            viewModel.updateSettings { it.copy(pitch = value) }
                        },
                        valueRange = 0.5f..2.0f,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { contentDescription = "Voice pitch slider" }
                    )
                    Text(
                        "${"%.1f".format(state.settings.pitch)}x",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            // ---------- Text input ----------
            AnimatedVisibility(visible = showTextInput || state.mode != TalkMode.MIMIC) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        placeholder = {
                            Text(
                                if (state.mode == TalkMode.AI) {
                                    "Type a message to BOBO..."
                                } else {
                                    "Type something for BOBO to say..."
                                }
                            )
                        },
                        singleLine = false,
                        maxLines = 3,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            submitText(state.mode, textInput, viewModel)
                            textInput = ""
                        }),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            submitText(state.mode, textInput, viewModel)
                            textInput = ""
                        },
                        enabled = textInput.isNotBlank() && !state.isBusy,
                        modifier = Modifier.semantics { contentDescription = "Send text" }
                    ) {
                        Text("Send")
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // ---------- Bottom controls ----------
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ControlButton(
                    icon = "↻",
                    label = "Replay",
                    enabled = state.hasRecording && !state.isBusy,
                    onClick = viewModel::replay
                )
                ControlButton(
                    icon = "⌨️",
                    label = "Text",
                    enabled = true,
                    onClick = { showTextInput = !showTextInput }
                )
                // Big microphone button
                Surface(
                    shape = CircleShape,
                    color = if (state.isRecording || state.isListening) {
                        Color(0xFFE5484D)
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    shadowElevation = 8.dp,
                    onClick = { microphoneTap() },
                    modifier = Modifier
                        .size(78.dp)
                        .semantics {
                            contentDescription = when {
                                state.isRecording -> "Stop recording"
                                state.isListening -> "Stop listening"
                                else -> "Start talking"
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            when {
                                state.isRecording || state.isListening -> "⏹"
                                state.characterState == CharacterState.THINKING -> "💭"
                                else -> "🎙️"
                            },
                            fontSize = 34.sp
                        )
                    }
                }
                ControlButton(
                    icon = "⏹",
                    label = "Stop",
                    enabled = state.isBusy,
                    onClick = viewModel::stopAll
                )
                ControlButton(
                    icon = "✨",
                    label = "AI Talk",
                    enabled = true,
                    onClick = {
                        viewModel.setMode(TalkMode.AI)
                        microphoneTap()
                    }
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

private fun submitText(mode: TalkMode, text: String, viewModel: HomeViewModel) {
    if (text.isBlank()) return
    if (mode == TalkMode.AI) viewModel.sendChat(text) else viewModel.speakText(text)
}

@Composable
private fun ControlButton(
    icon: String,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            modifier = Modifier
                .size(54.dp)
                .semantics { contentDescription = label }
        ) {
            Text(icon, fontSize = 20.sp)
        }
        Text(label, style = MaterialTheme.typography.bodyMedium, fontSize = 12.sp)
    }
}

@Composable
private fun Waveform(levels: List<Float>) {
    val bars = (List(48 - levels.size) { 0.04f } + levels).takeLast(48)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        bars.forEach { level ->
            val heightFraction = (0.12f + level.coerceIn(0f, 1f) * 0.88f)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(heightFraction)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun BackgroundParticles() {
    val transition = rememberInfiniteTransition(label = "particles")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particlePhase"
    )
    Canvas(Modifier.fillMaxSize()) {
        val seeds = listOf(
            0.12f to 0.16f, 0.84f to 0.12f, 0.22f to 0.72f, 0.9f to 0.66f,
            0.06f to 0.44f, 0.94f to 0.38f, 0.36f to 0.08f, 0.66f to 0.88f,
            0.14f to 0.9f, 0.78f to 0.3f
        )
        seeds.forEachIndexed { index, (xFraction, yFraction) ->
            val drift = sin(phase + index * 1.3f) * 14f
            drawCircle(
                color = Color(0xFF7FE3B1).copy(alpha = 0.35f),
                radius = 5f + (index % 3) * 3f,
                center = Offset(size.width * xFraction, size.height * yFraction + drift)
            )
            drawCircle(
                color = Color(0xFFFF8A3D).copy(alpha = 0.25f),
                radius = 3.5f,
                center = Offset(
                    size.width * xFraction + 18f,
                    size.height * yFraction - drift
                )
            )
        }
    }
}
