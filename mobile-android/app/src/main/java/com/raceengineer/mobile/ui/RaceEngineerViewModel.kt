package com.raceengineer.mobile.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.raceengineer.mobile.data.local.AppDatabase
import com.raceengineer.mobile.engineer.*
import com.raceengineer.mobile.session.SessionManager
import com.raceengineer.mobile.setup.*
import com.raceengineer.mobile.strategy.RaceStrategyAnalysis
import com.raceengineer.mobile.strategy.RaceStrategyEngine
import com.raceengineer.mobile.telemetry.*
import com.raceengineer.mobile.voice.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class RaceEngineerUiState(
    val phoneWifiIp: String = "Detectando...",
    val udpPort: Int = 20777,
    val foregroundServiceEnabled: Boolean = false,
    val diagnostics: ConnectionDiagnostics = ConnectionDiagnostics(),
    val telemetry: VehicleTelemetryState = VehicleTelemetryState(),
    val strategy: RaceStrategyAnalysis? = null,
    val ruleConfig: EngineerRuleConfig = EngineerRuleConfig(),
    val voiceStatus: VoiceEngineStatus = VoiceEngineStatus(),
    val speechState: SpeechRecognizerUiState = SpeechRecognizerUiState(),
    val lastCommandResult: CommandInterpretationResult? = null,
    val radioHistory: List<EngineerEvent> = emptyList(),
    // Setup Engineer state
    val selectedTrackIdOverride: Int? = null,
    val selectedSessionKind: SetupSessionKind = SetupSessionKind.RACE,
    val selectedWeatherKind: SetupWeatherKind = SetupWeatherKind.DRY,
    val selectedInputDevice: InputDeviceType = InputDeviceType.CONTROLLER,
    val selectedDrivingPref: DrivingPreference = DrivingPreference.STABLE,
    val availableSetupTracks: List<Pair<Int, String>> = emptyList(),
    val recommendedSetup: SetupRecommendation? = null,
    val receiverError: String? = null
) {
    val gameConnected: Boolean get() = diagnostics.gameConnected
    val receiverListening: Boolean get() = diagnostics.socketListening
}

class RaceEngineerViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val sessionManager = SessionManager(db, viewModelScope)
    private val connectionMonitor = ConnectionMonitor()
    private val dispatcher = TelemetryPacketDispatcher(connectionMonitor)
    private val telemetryRepo = TelemetryStateRepository()
    private val ruleEngine = EngineerRuleEngine()
    private val strategyEngine = RaceStrategyEngine()
    private val commandInterpreter = VoiceCommandInterpreter(strategyEngine)
    private val voiceEngineer = AndroidVoiceEngineer(application)
    private val setupDb = SetupDatabase.loadFromAssets(application)
    private val setupEngine = SetupRecommendationEngine(setupDb)

    private val speechRecognizer = OfflineSpeechRecognizer(
        context = application,
        scope = viewModelScope,
        onFinalTranscript = { text -> handleVoiceCommand(text) }
    )

    private val _uiState = MutableStateFlow(
        RaceEngineerUiState(
            phoneWifiIp = UdpTelemetryReceiver.detectLocalWifiIpv4(),
            availableSetupTracks = setupDb.getAvailableTracks()
        )
    )
    val uiState: StateFlow<RaceEngineerUiState> = _uiState.asStateFlow()

    @Volatile private var lastUiPublishMs = 0L

    private val receiver = UdpTelemetryReceiver(application) { data, length, senderIp ->
        processIncomingPacket(data, length, senderIp)
    }

    init {
        viewModelScope.launch {
            voiceEngineer.status.collect { st ->
                _uiState.value = _uiState.value.copy(voiceStatus = st)
            }
        }
        viewModelScope.launch {
            speechRecognizer.uiState.collect { st ->
                _uiState.value = _uiState.value.copy(speechState = st)
            }
        }

        speechRecognizer.initializeModel()
        refreshSetupRecommendation()
        startReceiver(20777)

        // 1 Hz connection timeout & strategy refresh monitor
        viewModelScope.launch {
            var wasConnected = false
            while (isActive) {
                delay(1000)
                val (justDisconnected, diag) = connectionMonitor.tickOneSecond(wasConnected)
                if (justDisconnected) {
                    voiceEngineer.cancelAll()
                    val disconnectEvent = EngineerEvent(
                        id = "conn-lost-${System.currentTimeMillis()}",
                        eventKey = "connection.lost",
                        category = EngineerEventCategory.SESSION,
                        priority = EngineerEventPriority.HIGH,
                        message = "Conexão com o Xbox perdida. Aguardando retorno da telemetria.",
                        timestampEpochMs = System.currentTimeMillis(),
                        cooldownSeconds = 15,
                        triggerCondition = "Timeout UDP (3s sem pacotes)"
                    )
                    voiceEngineer.enqueue(disconnectEvent)
                    appendRadioEvent(disconnectEvent)
                }
                wasConnected = diag.gameConnected
                publishUiSnapshot(diag)
            }
        }
    }

    fun startReceiver(port: Int = _uiState.value.udpPort) {
        try {
            receiver.start(viewModelScope, port)
            connectionMonitor.onSocketStateChanged(true)
            _uiState.value = _uiState.value.copy(
                udpPort = port,
                diagnostics = connectionMonitor.snapshot(),
                receiverError = null,
                phoneWifiIp = UdpTelemetryReceiver.detectLocalWifiIpv4()
            )
        } catch (e: Exception) {
            connectionMonitor.onSocketStateChanged(false)
            _uiState.value = _uiState.value.copy(
                diagnostics = connectionMonitor.snapshot(),
                receiverError = "Erro ao abrir porta UDP $port: ${e.message}"
            )
        }
    }

    fun stopReceiver() {
        receiver.stop()
        connectionMonitor.onSocketStateChanged(false)
        voiceEngineer.cancelAll()
        if (_uiState.value.foregroundServiceEnabled) {
            TelemetryForegroundService.stop(getApplication())
            _uiState.value = _uiState.value.copy(foregroundServiceEnabled = false)
        }
        _uiState.value = _uiState.value.copy(diagnostics = connectionMonitor.snapshot())
    }

    fun toggleForegroundService(enable: Boolean) {
        if (enable) {
            TelemetryForegroundService.start(getApplication(), _uiState.value.udpPort)
        } else {
            TelemetryForegroundService.stop(getApplication())
        }
        _uiState.value = _uiState.value.copy(foregroundServiceEnabled = enable)
    }

    fun refreshLocalIp() {
        _uiState.value = _uiState.value.copy(phoneWifiIp = UdpTelemetryReceiver.detectLocalWifiIpv4())
    }

    fun toggleMute() {
        voiceEngineer.setMuted(!_uiState.value.voiceStatus.muted)
    }

    fun updateVoiceAudio(rate: Float, volume: Float) {
        voiceEngineer.updateAudioParams(rate = rate, volume = volume)
    }

    fun testRadioVoice() {
        voiceEngineer.speakTestRadio()
    }

    fun toggleSpeechEnabled(enabled: Boolean) {
        speechRecognizer.setEnabled(enabled)
    }

    fun startPushToTalk(): Boolean = speechRecognizer.startListening()

    fun stopPushToTalk() = speechRecognizer.stopListening()

    fun reloadVoskModel() = speechRecognizer.initializeModel()

    /**
     * Executes a spoken or quick-tap command deterministically against real VehicleTelemetryState.
     */
    fun handleVoiceCommand(transcript: String) {
        val result = commandInterpreter.interpretAndAnswer(
            transcript = transcript,
            state = telemetryRepo.state.value,
            gameConnected = connectionMonitor.snapshot().gameConnected,
            config = _uiState.value.ruleConfig
        )
        _uiState.value = _uiState.value.copy(lastCommandResult = result)
        voiceEngineer.speakCommandResponse(result.spokenResponse)

        val logEvent = EngineerEvent(
            id = "cmd-${System.currentTimeMillis()}",
            eventKey = "voice.cmd.${result.intent.name.lowercase()}",
            category = EngineerEventCategory.SESSION,
            priority = EngineerEventPriority.HIGH,
            message = result.spokenResponse,
            timestampEpochMs = System.currentTimeMillis(),
            cooldownSeconds = 0,
            triggerCondition = "Comando: \"${result.rawTranscript}\" (${result.intent.labelPt})"
        )
        appendRadioEvent(logEvent)
    }

    fun updateVoiceProfile(profile: EngineerCommunicationProfile) {
        val next = _uiState.value.ruleConfig.copy(profile = profile)
        _uiState.value = _uiState.value.copy(ruleConfig = next)
        if (profile == EngineerCommunicationProfile.SILENT) {
            voiceEngineer.cancelAll()
        }
    }

    fun updateSetupFilters(
        trackIdOverride: Int? = _uiState.value.selectedTrackIdOverride,
        sessionKind: SetupSessionKind = _uiState.value.selectedSessionKind,
        weatherKind: SetupWeatherKind = _uiState.value.selectedWeatherKind,
        inputDevice: InputDeviceType = _uiState.value.selectedInputDevice,
        drivingPref: DrivingPreference = _uiState.value.selectedDrivingPref
    ) {
        _uiState.value = _uiState.value.copy(
            selectedTrackIdOverride = trackIdOverride,
            selectedSessionKind = sessionKind,
            selectedWeatherKind = weatherKind,
            selectedInputDevice = inputDevice,
            selectedDrivingPref = drivingPref
        )
        refreshSetupRecommendation()
    }

    private fun refreshSetupRecommendation() {
        val st = _uiState.value
        val detectedSession = telemetryRepo.state.value.session
        val trackId = st.selectedTrackIdOverride ?: detectedSession?.trackId
        val teamName = telemetryRepo.state.value.participant?.teamName
        val sessionKind = if (detectedSession != null && st.selectedTrackIdOverride == null) {
            if (detectedSession.isTimeTrialSession) SetupSessionKind.TIME_TRIAL else SetupSessionKind.RACE
        } else st.selectedSessionKind
        val weatherKind = if (detectedSession != null && st.selectedTrackIdOverride == null) {
            if (detectedSession.isWetCondition) SetupWeatherKind.WET else SetupWeatherKind.DRY
        } else st.selectedWeatherKind

        val rec = setupEngine.recommend(
            trackId = trackId,
            teamName = teamName,
            sessionKind = sessionKind,
            weatherKind = weatherKind,
            inputDevice = st.selectedInputDevice,
            drivingPreference = st.selectedDrivingPref
        )
        _uiState.value = _uiState.value.copy(recommendedSetup = rec)
    }

    fun clearRadioHistory() {
        _uiState.value = _uiState.value.copy(radioHistory = emptyList())
        sessionManager.clearRadioMessages()
    }

    fun resetStats() {
        connectionMonitor.reset()
        telemetryRepo.resetForNewSession(null)
        ruleEngine.reset()
        voiceEngineer.cancelAll()
        publishUiSnapshot(connectionMonitor.snapshot())
    }

    private fun processIncomingPacket(data: ByteArray, length: Int, senderIp: String) {
        val decoded = dispatcher.dispatch(data, length, senderIp) ?: return
        val sessionChanged = telemetryRepo.apply(decoded)
        val currentState = telemetryRepo.state.value
        val config = _uiState.value.ruleConfig
        val emitted = mutableListOf<EngineerEvent>()

        if (sessionChanged) {
            emitted += ruleEngine.evaluateSessionChange(currentState.sessionUid, config)
            sessionManager.syncSessionIfNeeded(currentState, force = true)
            refreshSetupRecommendation()
        }

        when (decoded) {
            is DecodedPacket.Session -> {
                emitted += ruleEngine.evaluateSessionData(decoded.data, config)
                sessionManager.syncSessionIfNeeded(currentState)
                refreshSetupRecommendation()
            }
            is DecodedPacket.CarTelemetry -> emitted += ruleEngine.evaluateCarTelemetry(decoded.data, config)
            is DecodedPacket.LapData -> emitted += ruleEngine.evaluateLapData(decoded.data, config)
            is DecodedPacket.CarDamage -> emitted += ruleEngine.evaluateCarDamage(decoded.data, config)
            is DecodedPacket.Event -> emitted += ruleEngine.evaluateEventPacket(decoded.data, config)
            else -> {}
        }

        if (emitted.isNotEmpty()) {
            for (ev in emitted) {
                voiceEngineer.enqueue(ev)
                appendRadioEvent(ev)
            }
        }

        val now = System.currentTimeMillis()
        if (now - lastUiPublishMs >= 50L) { // 20Hz UI refresh
            lastUiPublishMs = now
            publishUiSnapshot(connectionMonitor.snapshot())
        }
    }

    private fun appendRadioEvent(event: EngineerEvent) {
        sessionManager.persistRadioEvent(event)
        val updated = (listOf(event) + _uiState.value.radioHistory).take(150)
        _uiState.value = _uiState.value.copy(radioHistory = updated)
    }

    private fun publishUiSnapshot(diag: ConnectionDiagnostics) {
        val telState = telemetryRepo.state.value
        val strat = strategyEngine.analyze(telState)
        _uiState.value = _uiState.value.copy(
            diagnostics = diag,
            telemetry = telState,
            strategy = strat
        )
    }

    override fun onCleared() {
        super.onCleared()
        receiver.stop()
        speechRecognizer.shutdown()
        voiceEngineer.shutdown()
    }
}

fun formatLapTimeMs(ms: Long?): String {
    if (ms == null || ms <= 0L) return "--:--.---"
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    val millis = ms % 1000
    return "%d:%02d.%03d".format(min, sec, millis)
}

fun formatDeltaMs(deltaMs: Int?): String {
    if (deltaMs == null) return "---"
    val sign = if (deltaMs > 0) "+" else if (deltaMs < 0) "-" else ""
    val sec = kotlin.math.abs(deltaMs) / 1000.0
    return "$sign%.3fs".format(sec)
}

fun formatGear(gear: Int?): String = when (gear) {
    null -> "-"
    -1 -> "R"
    0 -> "N"
    else -> gear.toString()
}
