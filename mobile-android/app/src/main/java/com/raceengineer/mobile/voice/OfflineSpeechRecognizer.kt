package com.raceengineer.mobile.voice

import android.content.Context
import com.google.gson.JsonParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService
import java.io.File

enum class SpeechRecognitionState {
    UNINITIALIZED,
    LOADING_MODEL,
    READY,
    LISTENING,
    MODEL_MISSING,
    ERROR
}

data class SpeechRecognizerUiState(
    val state: SpeechRecognitionState = SpeechRecognitionState.UNINITIALIZED,
    val enabled: Boolean = true,
    val partialText: String = "",
    val lastRecognizedText: String = "",
    val statusDetail: String = "Inicializando reconhecedor offline Vosk (pt-BR)...",
    val modelPathHint: String = "vosk-model-small-pt-0.3"
)

/**
 * 100% Offline Brazilian Portuguese speech recognizer powered by Vosk Android (Apache 2.0).
 * Push-to-Talk only (never keeps microphone permanently active).
 */
class OfflineSpeechRecognizer(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onFinalTranscript: (String) -> Unit
) : RecognitionListener {

    companion object {
        const val MODEL_DIR_NAME = "vosk-model-small-pt-0.3"
        private const val SAMPLE_RATE = 16000.0f
    }

    private var model: Model? = null
    private var speechService: SpeechService? = null

    private val _uiState = MutableStateFlow(SpeechRecognizerUiState())
    val uiState: StateFlow<SpeechRecognizerUiState> = _uiState.asStateFlow()

    fun initializeModel() {
        if (model != null) {
            _uiState.value = _uiState.value.copy(
                state = SpeechRecognitionState.READY,
                statusDetail = "Modelo offline Vosk pt-BR pronto."
            )
            return
        }

        _uiState.value = _uiState.value.copy(
            state = SpeechRecognitionState.LOADING_MODEL,
            statusDetail = "Carregando modelo offline $MODEL_DIR_NAME..."
        )

        scope.launch(Dispatchers.IO) {
            try {
                // 1. Check external app files dir first (allows sideloading model without bloating APK)
                val externalModelDir = File(context.getExternalFilesDir(null), MODEL_DIR_NAME)
                if (externalModelDir.exists() && externalModelDir.isDirectory && externalModelDir.list()?.isNotEmpty() == true) {
                    model = Model(externalModelDir.absolutePath)
                    _uiState.value = _uiState.value.copy(
                        state = SpeechRecognitionState.READY,
                        statusDetail = "Vosk offline pronto (${externalModelDir.name})."
                    )
                    return@launch
                }

                // 2. Check bundled APK assets (assets/vosk-model-small-pt-0.3)
                val assetEntries = try {
                    context.assets.list(MODEL_DIR_NAME)
                } catch (_: Exception) {
                    null
                }
                if (assetEntries != null && assetEntries.isNotEmpty()) {
                    StorageService.unpack(
                        context,
                        MODEL_DIR_NAME,
                        "vosk_model_pt",
                        { loadedModel ->
                            model = loadedModel
                            _uiState.value = _uiState.value.copy(
                                state = SpeechRecognitionState.READY,
                                statusDetail = "Vosk offline pt-BR pronto (embutido no app)."
                            )
                        },
                        { ex ->
                            _uiState.value = _uiState.value.copy(
                                state = SpeechRecognitionState.ERROR,
                                statusDetail = "Erro ao descompactar modelo Vosk: ${ex.message}"
                            )
                        }
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        state = SpeechRecognitionState.MODEL_MISSING,
                        statusDetail = "Modelo offline '$MODEL_DIR_NAME' não instalado. Baixe gratuitamente em alphacephei.com/vosk/models e copie para ${externalModelDir.absolutePath}. Comandos rápidos por toque continuam disponíveis."
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    state = SpeechRecognitionState.ERROR,
                    statusDetail = "Falha ao carregar Vosk: ${e.message}"
                )
            }
        }
    }

    fun setEnabled(enabled: Boolean) {
        if (!enabled) stopListening()
        _uiState.value = _uiState.value.copy(enabled = enabled)
    }

    fun startListening(): Boolean {
        val currentModel = model ?: return false
        if (!_uiState.value.enabled) return false

        stopListening()
        return try {
            val recognizer = Recognizer(currentModel, SAMPLE_RATE)
            val service = SpeechService(recognizer, SAMPLE_RATE)
            speechService = service
            service.startListening(this, 8_000) // Auto-timeout after 8s so mic never stays open forever
            _uiState.value = _uiState.value.copy(
                state = SpeechRecognitionState.LISTENING,
                partialText = "",
                statusDetail = "Ouvindo comando de voz (pt-BR offline)..."
            )
            true
        } catch (e: Exception) {
            _uiState.value = _uiState.value.copy(
                state = SpeechRecognitionState.ERROR,
                statusDetail = "Erro ao abrir microfone: ${e.message}"
            )
            false
        }
    }

    fun stopListening() {
        try {
            speechService?.stop()
            speechService?.shutdown()
        } catch (_: Exception) {}
        speechService = null
        if (model != null && _uiState.value.state == SpeechRecognitionState.LISTENING) {
            _uiState.value = _uiState.value.copy(
                state = SpeechRecognitionState.READY,
                statusDetail = "Vosk offline pronto."
            )
        }
    }

    override fun onPartialResult(hypothesis: String?) {
        val partial = extractJsonField(hypothesis, "partial")
        if (partial.isNotBlank()) {
            _uiState.value = _uiState.value.copy(partialText = partial)
        }
    }

    override fun onResult(hypothesis: String?) {
        val text = extractJsonField(hypothesis, "text")
        if (text.isNotBlank()) {
            _uiState.value = _uiState.value.copy(
                lastRecognizedText = text,
                partialText = ""
            )
            stopListening()
            onFinalTranscript(text)
        }
    }

    override fun onFinalResult(hypothesis: String?) {
        val text = extractJsonField(hypothesis, "text")
        if (text.isNotBlank()) {
            _uiState.value = _uiState.value.copy(
                lastRecognizedText = text,
                partialText = ""
            )
            onFinalTranscript(text)
        }
        stopListening()
    }

    override fun onError(exception: Exception?) {
        stopListening()
        _uiState.value = _uiState.value.copy(
            state = SpeechRecognitionState.ERROR,
            statusDetail = "Erro no reconhecimento de voz: ${exception?.message ?: "desconhecido"}"
        )
    }

    override fun onTimeout() {
        stopListening()
        _uiState.value = _uiState.value.copy(
            state = if (model != null) SpeechRecognitionState.READY else SpeechRecognitionState.MODEL_MISSING,
            statusDetail = "Tempo de escuta encerrado."
        )
    }

    fun shutdown() {
        stopListening()
        try {
            model?.close()
        } catch (_: Exception) {}
        model = null
    }

    private fun extractJsonField(raw: String?, field: String): String {
        if (raw.isNullOrBlank()) return ""
        return try {
            val obj = JsonParser.parseString(raw).asJsonObject
            obj.get(field)?.asString?.trim().orEmpty()
        } catch (_: Exception) {
            ""
        }
    }
}
