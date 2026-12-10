package com.raceengineer.mobile

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.raceengineer.mobile.ui.RaceEngineerViewModel
import com.raceengineer.mobile.ui.screens.*
import com.raceengineer.mobile.ui.theme.F1Colors
import com.raceengineer.mobile.ui.theme.RaceEngineerTheme
import com.raceengineer.mobile.voice.SpeechRecognitionState

private enum class MobileTab(val label: String) {
    DASHBOARD("Dash"),
    TELEMETRY("Telem."),
    RADIO("Rádio"),
    SETUP("Setup"),
    SETTINGS("Config")
}

class MainActivity : ComponentActivity() {

    private val viewModel: RaceEngineerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            RaceEngineerTheme {
                val context = LocalContext.current
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                var activeTab by remember { mutableStateOf(MobileTab.DASHBOARD) }
                var hudOpen by remember { mutableStateOf(false) }

                val micPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        viewModel.startPushToTalk()
                    }
                }

                val handlePushToTalk: () -> Unit = {
                    if (state.speechState.state == SpeechRecognitionState.LISTENING) {
                        viewModel.stopPushToTalk()
                    } else {
                        val hasMic = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasMic) {
                            viewModel.startPushToTalk()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                }

                if (hudOpen) {
                    RaceModeScreen(
                        state = state,
                        onToggleMute = viewModel::toggleMute,
                        onPushToTalkClick = handlePushToTalk,
                        onExitHud = { hudOpen = false }
                    )
                } else {
                    Scaffold(
                        containerColor = F1Colors.Bg,
                        bottomBar = {
                            NavigationBar(
                                containerColor = F1Colors.Panel,
                                contentColor = Color.White
                            ) {
                                val navColors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = F1Colors.Red,
                                    selectedTextColor = Color.White,
                                    unselectedIconColor = F1Colors.Muted,
                                    unselectedTextColor = F1Colors.Muted,
                                    indicatorColor = F1Colors.PanelAlt
                                )
                                NavigationBarItem(
                                    selected = activeTab == MobileTab.DASHBOARD,
                                    onClick = { activeTab = MobileTab.DASHBOARD },
                                    icon = { Icon(Icons.Default.Speed, contentDescription = null) },
                                    label = { Text("Dash", fontFamily = FontFamily.Monospace, fontSize = 9.sp) },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = activeTab == MobileTab.TELEMETRY,
                                    onClick = { activeTab = MobileTab.TELEMETRY },
                                    icon = { Icon(Icons.Default.ShowChart, contentDescription = null) },
                                    label = { Text("Telem.", fontFamily = FontFamily.Monospace, fontSize = 9.sp) },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = activeTab == MobileTab.RADIO,
                                    onClick = { activeTab = MobileTab.RADIO },
                                    icon = { Icon(Icons.Default.Headphones, contentDescription = null) },
                                    label = { Text("Rádio", fontFamily = FontFamily.Monospace, fontSize = 9.sp) },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = activeTab == MobileTab.SETUP,
                                    onClick = { activeTab = MobileTab.SETUP },
                                    icon = { Icon(Icons.Default.Build, contentDescription = null) },
                                    label = { Text("Setup", fontFamily = FontFamily.Monospace, fontSize = 9.sp) },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = activeTab == MobileTab.SETTINGS,
                                    onClick = { activeTab = MobileTab.SETTINGS },
                                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                    label = { Text("Config", fontFamily = FontFamily.Monospace, fontSize = 9.sp) },
                                    colors = navColors
                                )
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .padding(innerPadding)
                                .background(F1Colors.Bg)
                        ) {
                            when (activeTab) {
                                MobileTab.DASHBOARD -> DashboardScreen(
                                    state = state,
                                    onToggleMute = viewModel::toggleMute,
                                    onTestRadio = viewModel::testRadioVoice,
                                    onPushToTalkClick = handlePushToTalk,
                                    onOpenRaceMode = { hudOpen = true }
                                )
                                MobileTab.TELEMETRY -> TelemetryDetailScreen(state = state)
                                MobileTab.RADIO -> RadioHistoryScreen(
                                    state = state,
                                    onPushToTalkClick = handlePushToTalk,
                                    onQuickCommand = viewModel::handleVoiceCommand,
                                    onTestRadio = viewModel::testRadioVoice,
                                    onClearHistory = viewModel::clearRadioHistory
                                )
                                MobileTab.SETUP -> SetupScreen(
                                    state = state,
                                    onUpdateFilters = viewModel::updateSetupFilters
                                )
                                MobileTab.SETTINGS -> SettingsScreen(
                                    state = state,
                                    onStartReceiver = viewModel::startReceiver,
                                    onStopReceiver = viewModel::stopReceiver,
                                    onToggleForeground = viewModel::toggleForegroundService,
                                    onRefreshIp = viewModel::refreshLocalIp,
                                    onSelectProfile = viewModel::updateVoiceProfile,
                                    onUpdateVoiceAudio = viewModel::updateVoiceAudio,
                                    onReloadVosk = viewModel::reloadVoskModel,
                                    onResetStats = viewModel::resetStats
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
