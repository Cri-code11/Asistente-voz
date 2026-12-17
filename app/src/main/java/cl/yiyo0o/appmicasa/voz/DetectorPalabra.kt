package cl.yiyo0o.appmicasa.voz

import android.util.Log
import cl.yiyo0o.appmicasa.BuildConfig
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService

/**
 * Escucha el micrófono todo el tiempo con Vosk, sin internet, y avisa cuando oye
 * la palabra de activación. Se detiene mientras el asistente escucha la orden o habla,
 * para dejar libre el micrófono.
 */
class DetectorPalabra(
    private val modelo: Model,
    private val exigencia: () -> Exigencia,
    private val alDetectar: () -> Unit,
) {
    private var servicio: SpeechService? = null
    private var reconocedor: Recognizer? = null

    val escuchando: Boolean get() = servicio != null

    private val oyente = object : RecognitionListener {
        // Los parciales se ignoran: cambian mientras la persona habla y son los que
        // más activaciones falsas daban. Solo se revisa cuando Vosk cierra la frase.
        override fun onPartialResult(hypothesis: String?) = Unit
        override fun onResult(hypothesis: String?) = revisar(hypothesis)
        override fun onFinalResult(hypothesis: String?) = revisar(hypothesis)
        override fun onError(exception: Exception?) {
            Log.e(TAG, "Error en Vosk", exception)
        }
        override fun onTimeout() = Unit
    }

    private fun revisar(json: String?) {
        if (servicio == null || json.isNullOrBlank()) return
        val nivel = exigencia()
        if (BuildConfig.DEBUG) Log.d(TAG, "Vosk oyó ($nivel): $json")
        if (PalabraActivacion.detectada(json, nivel)) {
            Log.d(TAG, "Palabra de activación detectada")
            detener()
            alDetectar()
        }
    }

    fun iniciar() {
        if (servicio != null) return
        val nuevoReconocedor = Recognizer(modelo, FRECUENCIA, PalabraActivacion.GRAMATICA)
        // Pide la confianza de cada palabra, para descartar las dudosas.
        nuevoReconocedor.setWords(true)
        val nuevoServicio = SpeechService(nuevoReconocedor, FRECUENCIA)
        reconocedor = nuevoReconocedor
        servicio = nuevoServicio
        nuevoServicio.startListening(oyente)
    }

    /** Libera el micrófono. */
    fun detener() {
        servicio?.run {
            stop()
            shutdown()
        }
        servicio = null
        reconocedor?.close()
        reconocedor = null
    }

    private companion object {
        const val TAG = "DetectorPalabra"
        const val FRECUENCIA = 16000f
    }
}
