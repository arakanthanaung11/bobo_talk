package com.mgta.bobotalk.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mgta.bobotalk.domain.model.LanguageOption

@Composable
fun SettingsScreen(
    state: HomeUiState,
    viewModel: HomeViewModel,
    onBack: () -> Unit
) {
    val settings = state.settings
    var backendUrl by remember(settings.aiBackendUrl) { mutableStateOf(settings.aiBackendUrl) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← Back") }
            Text("Settings", style = MaterialTheme.typography.headlineMedium)
        }

        SettingsSection("Character") {
            SliderRow(
                label = "Character size",
                value = settings.characterSize,
                valueRange = 0.7f..1.15f,
                display = "${(settings.characterSize * 100).toInt()}%"
            ) { viewModel.updateSettings { s -> s.copy(characterSize = it) } }
            SliderRow(
                label = "Animation intensity",
                value = settings.animationIntensity,
                valueRange = 0f..1.5f,
                display = "${(settings.animationIntensity * 100).toInt()}%"
            ) { viewModel.updateSettings { s -> s.copy(animationIntensity = it) } }
            SwitchRow("Background animation", settings.backgroundAnimation) {
                viewModel.updateSettings { s -> s.copy(backgroundAnimation = it) }
            }
            SwitchRow("Touch interactions", settings.interactionsOn) {
                viewModel.updateSettings { s -> s.copy(interactionsOn = it) }
            }
            SwitchRow("Dark mode", settings.darkMode) {
                viewModel.updateSettings { s -> s.copy(darkMode = it) }
            }
            Text(
                "Character: BOBO (only character in this version).",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        SettingsSection("Voice") {
            SliderRow(
                label = "Voice pitch",
                value = settings.pitch,
                valueRange = 0.5f..2.0f,
                display = "${"%.1f".format(settings.pitch)}x"
            ) { viewModel.updateSettings { s -> s.copy(pitch = it) } }
            SliderRow(
                label = "Playback speed",
                value = settings.playbackSpeed,
                valueRange = 0.5f..1.8f,
                display = "${"%.1f".format(settings.playbackSpeed)}x"
            ) { viewModel.updateSettings { s -> s.copy(playbackSpeed = it) } }
            SliderRow(
                label = "Speech rate (text-to-speech)",
                value = settings.speechRate,
                valueRange = 0.5f..1.8f,
                display = "${"%.1f".format(settings.speechRate)}x"
            ) { viewModel.updateSettings { s -> s.copy(speechRate = it) } }
            SliderRow(
                label = "Volume",
                value = settings.volume,
                valueRange = 0f..1f,
                display = "${(settings.volume * 100).toInt()}%"
            ) { viewModel.updateSettings { s -> s.copy(volume = it) } }
            SwitchRow("Sound effects", settings.soundOn) {
                viewModel.updateSettings { s -> s.copy(soundOn = it) }
            }
            SwitchRow("Vibration", settings.vibrationOn) {
                viewModel.updateSettings { s -> s.copy(vibrationOn = it) }
            }
        }

        SettingsSection("Language") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LanguageOption.entries.forEach { language ->
                    FilterChip(
                        selected = settings.language == language,
                        onClick = {
                            viewModel.updateSettings { s -> s.copy(language = language) }
                        },
                        label = { Text(language.label) }
                    )
                }
            }
            Text(
                if (state.burmeseTtsAvailable) {
                    "Burmese text-to-speech voice detected on this device. ✅"
                } else {
                    "Burmese text-to-speech was not detected on this device. " +
                        "BOBO will show Burmese text without voice until a Burmese " +
                        "voice is installed in Android Settings > Text-to-speech. " +
                        "Burmese speech recognition also depends on your device's " +
                        "recognition service."
                },
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                if (state.onDeviceRecognition) {
                    "On-device speech recognition is available and preferred. ✅"
                } else if (state.recognitionAvailable) {
                    "Speech recognition is available. It may use a remote " +
                        "recognition service depending on your device."
                } else {
                    "Speech recognition is not available on this device. " +
                        "You can still type messages."
                },
                style = MaterialTheme.typography.bodyMedium
            )
        }

        SettingsSection("AI conversation") {
            Text(
                if (state.aiIsRemote) {
                    "Connected to your AI backend."
                } else {
                    "Local demo brain is active — no real AI service is connected. " +
                        "It works offline and needs no API key."
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            SwitchRow("Use my AI backend", settings.useRemoteAi) {
                viewModel.updateSettings { s -> s.copy(useRemoteAi = it) }
            }
            OutlinedTextField(
                value = backendUrl,
                onValueChange = { backendUrl = it },
                label = { Text("Backend URL (https://...)") },
                placeholder = { Text("https://your-server.example.com/chat") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    viewModel.updateSettings { s -> s.copy(aiBackendUrl = backendUrl.trim()) }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save backend URL")
            }
            Text(
                "Security: never put an AI API key in this app. Your backend " +
                    "holds the key and should accept POST " +
                    "{\"messages\":[{\"role\":\"user\",\"content\":\"...\"}]} " +
                    "and return {\"reply\":\"...\"}.",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        SettingsSection("Privacy & storage") {
            Text(
                "• Microphone recording only starts when you tap the microphone.\n" +
                    "• Recordings are stored in this app's private storage " +
                    "(${viewModel.recordingCount()} saved) and are not uploaded.\n" +
                    "• Speech recognition may send audio to your device's " +
                    "recognition service; on-device recognition is preferred " +
                    "when available.\n" +
                    "• AI chat only leaves the device if you enable your own " +
                    "backend above.",
                style = MaterialTheme.typography.bodyMedium
            )
            OutlinedButton(
                onClick = viewModel::deleteRecordings,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Delete all recordings")
            }
            OutlinedButton(
                onClick = viewModel::clearConversation,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Clear conversation history")
            }
            OutlinedButton(
                onClick = viewModel::resetSettings,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Reset settings")
            }
        }

        SettingsSection("About") {
            Text(
                "Bo Bo Talk — BOBO is an original mint-green talking pet with " +
                    "leaf ears and an orange scarf, drawn entirely with Android " +
                    "graphics. No copyrighted characters, artwork or sounds are used.",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    display: String,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(display, style = MaterialTheme.typography.labelLarge)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.semantics { contentDescription = label }
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.semantics { contentDescription = label }
        )
    }
}
