package com.raceengineer.mobile.voice

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.raceengineer.mobile.engineer.EngineerEvent
import com.raceengineer.mobile.engineer.EngineerEventCategory
import com.raceengineer.mobile.engineer.EngineerEventPriority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class VoiceEngineStatus(
    val ready: Boolean = false,
    val speaking: Boolean = false,
    val muted: Boolean = false,
    val ptBrAvailable: Boolean = false,
    val offlineVoiceVerified: Boolean = false,
    val activeVoiceName: String? = null,
    val currentMessage: String? = null,
    val queueSize: Int = 0,
    val speechRate: Float = 1.0f,
    val speechVolume: Float = 0.85f,
    val error: String? = null
)

/**
 * VoiceResponseManager — Native offline Android TextToSpeech (pt-BR).
 * Verifies offline voice availability, manages strict bounded priority queue (max 3),
 * TTL expiration, deduplication, CRITICAL interruption, and immediate Push-to-Talk responses.
 */
class AndroidVoiceEngineer(context: Context) : TextToSpeech.OnInitListener {

    private data class QueuedItem(
        val event: EngineerEvent,
        val expiresAtMs: Long
    )

    private val tts = TextToSpeech(context.applicationContext, this)
    private val queue = ArrayDeque<QueuedItem>()
    private var currentSpeaking: EngineerEvent? = null
    private var speechRate = 1.0f
    private var speechPitch = 0.95f
    private var speechVolume = 0.85f

    private val _status = MutableStateFlow(VoiceEngineStatus())
    val status: StateFlow<VoiceEngineStatus> = _status.asStateFlow()

    override fun onInit(statusCode: Int) {
        if (statusCode != TextToSpeech.SUCCESS) {
            _status.value = _status.value.copy(
                ready = false,
                error = "Motor Text-to-Speech indisponível neste dispositivo."
            )
            return
        }

        val ptBr = Locale("pt", "BR")
        val langResult = tts.setLanguage(ptBr)
        val ptBrOk = langResult != TextToSpeech.LANG_MISSING_DATA &&
            langResult != TextToSpeech.LANG_NOT_SUPPORTED

        // Explicitly prefer an offline pt-BR voice (!isNetworkConnectionRequired)
        val installedVoices = try { tts.voices } catch (_: Exception) { emptySet() } ?: emptySet()
        val offlinePtBr = installedVoices.firstOrNull { v ->
            v.locale.language.equals("pt", ignoreCase = true) &&
                v.locale.country.equals("BR", ignoreCase = true) &&
                !v.isNetworkConnectionRequired
        }
        val anyPtBr = offlinePtBr ?: installedVoices.firstOrNull { v ->
            v.locale.language.equals("pt", ignoreCase = true)
        }

        if (anyPtBr != null) {
            try { tts.voice = anyPtBr } catch (_: Exception) {}
        }

        tts.setSpeechRate(speechRate)
        tts.setPitch(speechPitch)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) = onSpeechFinished()
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = onSpeechFinished()
        })

        val offlineVerified = offlinePtBr != null
        val warningMsg = when {
            !ptBrOk -> "Voz pt-BR não instalada. Instale em Configurações do Android → Acessibilidade → Conversão de texto em voz → Instalar dados de voz (Português Brasil)."
            !offlineVerified -> "Voz pt-BR detectada, mas pode exigir internet. Baixe os dados offline em Configurações do Android → Conversão de texto em voz."
            else -> null
        }

        _status.value = _status.value.copy(
            ready = true,
            ptBrAvailable = ptBrOk,
            offlineVoiceVerified = offlineVerified,
            activeVoiceName = anyPtBr?.name ?: "Padrão Android (pt-BR)",
            error = warningMsg
        )
    }

    @Synchronized
    fun setMuted(muted: Boolean) {
        _status.value = _status.value.copy(muted = muted)
        if (muted) cancelAll()
    }

    @Synchronized
    fun updateAudioParams(rate: Float, pitch: Float = speechPitch, volume: Float = speechVolume) {
        speechRate = rate.coerceIn(0.7f, 1.5f)
        speechPitch = pitch.coerceIn(0.7f, 1.3f)
        speechVolume = volume.coerceIn(0.0f, 1.0f)
        if (_status.value.ready) {
            tts.setSpeechRate(speechRate)
            tts.setPitch(speechPitch)
        }
        _status.value = _status.value.copy(
            speechRate = speechRate,
            speechVolume = speechVolume
        )
    }

    /**
     * Speaks an immediate answer to an explicit pilot voice command (Push-to-Talk).
     */
    @Synchronized
    fun speakCommandResponse(message: String) {
        val st = _status.value
        if (!st.ready || st.muted) return
        // Cancel stale low/medium chatter so pilot gets immediate answer
        queue.removeAll { it.event.priority.weight < EngineerEventPriority.CRITICAL.weight }
        if (currentSpeaking != null && currentSpeaking!!.priority != EngineerEventPriority.CRITICAL) {
            currentSpeaking = null
            tts.stop()
        }
        val responseEvent = EngineerEvent(
            id = "cmd-${System.currentTimeMillis()}",
            eventKey = "voice.command_response",
            category = EngineerEventCategory.SESSION,
            priority = EngineerEventPriority.HIGH,
            message = message,
            timestampEpochMs = System.currentTimeMillis(),
            cooldownSeconds = 0,
            triggerCondition = "Resposta ao comando do piloto"
        )
        if (currentSpeaking == null) {
            speakNow(responseEvent)
        } else {
            queue.addFirst(QueuedItem(responseEvent, System.currentTimeMillis() + 12_000L))
            updateStatusSnapshot()
        }
    }

    @Synchronized
    fun enqueue(event: EngineerEvent): Boolean {
        val st = _status.value
        if (!st.ready || st.muted) return false

        val now = System.currentTimeMillis()
        pruneExpired(now)

        if (event.priority == EngineerEventPriority.LOW && (currentSpeaking != null || queue.isNotEmpty())) {
            return false
        }

        if (currentSpeaking?.eventKey == event.eventKey ||
            queue.any { it.event.eventKey == event.eventKey || it.event.message == event.message }
        ) {
            return false
        }

        if (event.eventKey == "session.ended") {
            queue.clear()
        }

        if (event.priority == EngineerEventPriority.CRITICAL &&
            currentSpeaking != null &&
            currentSpeaking!!.priority.weight < EngineerEventPriority.CRITICAL.weight
        ) {
            queue.removeAll { it.event.priority.weight < EngineerEventPriority.CRITICAL.weight }
            currentSpeaking = null
            tts.stop()
        }

        val ttlMs = when (event.priority) {
            EngineerEventPriority.CRITICAL -> 18_000L
            EngineerEventPriority.HIGH -> 12_000L
            EngineerEventPriority.MEDIUM -> 8_000L
            EngineerEventPriority.LOW -> 5_000L
        }

        val item = QueuedItem(event, now + ttlMs)
        val insertIdx = queue.indexOfFirst { event.priority.weight > it.event.priority.weight }
        if (insertIdx == -1) queue.addLast(item) else queue.add(insertIdx, item)

        while (queue.size > 3) {
            queue.removeLast()
        }

        updateStatusSnapshot()
        if (currentSpeaking == null) {
            speakNext()
        }
        return true
    }

    @Synchronized
    fun speakTestRadio() {
        if (!_status.value.ready) return
        cancelAll()
        val testEvent = EngineerEvent(
            id = "radio-check-${System.currentTimeMillis()}",
            eventKey = "system.radio_check",
            category = EngineerEventCategory.SESSION,
            priority = EngineerEventPriority.HIGH,
            message = "Teste de rádio confirmado. Engenheiro de pista conectado diretamente no celular.",
            timestampEpochMs = System.currentTimeMillis(),
            cooldownSeconds = 0,
            triggerCondition = "Teste manual"
        )
        speakNow(testEvent)
    }

    @Synchronized
    fun cancelAll() {
        queue.clear()
        currentSpeaking = null
        if (_status.value.ready) {
            tts.stop()
        }
        updateStatusSnapshot()
    }

    fun shutdown() {
        cancelAll()
        tts.shutdown()
    }

    @Synchronized
    private fun onSpeechFinished() {
        currentSpeaking = null
        speakNext()
    }

    @Synchronized
    private fun speakNext() {
        pruneExpired(System.currentTimeMillis())
        val next = queue.removeFirstOrNull()
        if (next == null) {
            updateStatusSnapshot()
            return
        }
        speakNow(next.event)
    }

    private fun speakNow(event: EngineerEvent) {
        currentSpeaking = event
        updateStatusSnapshot()
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, speechVolume)
        }
        tts.speak(event.message, TextToSpeech.QUEUE_FLUSH, params, event.id)
    }

    private fun pruneExpired(now: Long) {
        queue.removeAll { it.expiresAtMs <= now }
    }

    private fun updateStatusSnapshot() {
        _status.value = _status.value.copy(
            speaking = currentSpeaking != null,
            currentMessage = currentSpeaking?.message,
            queueSize = queue.size
        )
    }
}
