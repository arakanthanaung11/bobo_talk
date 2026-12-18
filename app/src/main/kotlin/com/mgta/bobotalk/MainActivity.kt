package com.mgta.bobotalk

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mgta.bobotalk.presentation.HomeScreen
import com.mgta.bobotalk.presentation.HomeViewModel
import com.mgta.bobotalk.presentation.SettingsScreen
import com.mgta.bobotalk.ui.theme.BoBoTalkTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BoBoTalkApp()
        }
    }
}

@Composable
fun BoBoTalkApp(viewModel: HomeViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    var showSettings by remember { mutableStateOf(false) }

    BoBoTalkTheme(darkTheme = state.settings.darkMode) {
        Surface(modifier = Modifier.fillMaxSize()) {
            if (showSettings) {
                BackHandler { showSettings = false }
                SettingsScreen(
                    state = state,
                    viewModel = viewModel,
                    onBack = { showSettings = false }
                )
            } else {
                HomeScreen(
                    state = state,
                    viewModel = viewModel,
                    onOpenSettings = { showSettings = true }
                )
            }
        }
    }
}
