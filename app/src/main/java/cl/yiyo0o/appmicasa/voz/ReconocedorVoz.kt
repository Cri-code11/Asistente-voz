package cl.yiyo0o.appmicasa.voz

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Envuelve el SpeechRecognizer de Android para escuchar una sola frase en español de Chile.
 *
 * Debe crearse y usarse desde el hilo principal.
 */
class ReconocedorVoz(
    context: Context,
    private val idioma: String = "es-CL",
) {
    interface Oyente {
        fun alEmpezar()
        fun alResultadoParcial(texto: String)
        fun alResultado(texto: String)
        fun alError(mensaje: String)
        fun alTerminar()
    }

    private val appContext = context.applicationContext
    private var reconocedor: SpeechRecognizer? = null

    val disponible: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(appContext)

    fun escuchar(oyente: Oyente) {
        detener()
        val nuevo = SpeechRecognizer.createSpeechRecognizer(appContext)
        nuevo.setRecognitionListener(Adaptador(oyente))
        reconocedor = nuevo

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, idioma)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, idioma)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        nuevo.startListening(intent)
    }

    fun detener() {
        reconocedor?.run {
            cancel()
            destroy()
        }
        reconocedor = null
    }

    private inner class Adaptador(private val oyente: Oyente) : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = oyente.alEmpezar()
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit

        override fun onPartialResults(partialResults: Bundle?) {
            primerTexto(partialResults)?.let(oyente::alResultadoParcial)
        }

        override fun onResults(results: Bundle?) {
            val texto = primerTexto(results)
            if (texto.isNullOrBlank()) {
                oyente.alError("No entendí nada. Intenta de nuevo.")
            } else {
                oyente.alResultado(texto)
            }
            oyente.alTerminar()
            detener()
        }

        override fun onError(error: Int) {
            oyente.alError(mensajeDeError(error))
            oyente.alTerminar()
            detener()
        }
    }

    private fun primerTexto(bundle: Bundle?): String? =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()

    private fun mensajeDeError(codigo: Int): String = when (codigo) {
        SpeechRecognizer.ERROR_NO_MATCH,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No escuché nada. Intenta de nuevo."
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Sin conexión para reconocer la voz."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Falta el permiso de micrófono."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "El reconocedor está ocupado."
        SpeechRecognizer.ERROR_AUDIO -> "Error con el micrófono."
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "El español no está disponible en el reconocedor."
        else -> "Error de reconocimiento ($codigo)."
    }
}
