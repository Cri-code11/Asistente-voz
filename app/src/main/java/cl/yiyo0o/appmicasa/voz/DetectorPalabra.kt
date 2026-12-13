package cl.yiyo0o.appmicasa.voz

import android.util.Log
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
    private val alDetectar: () -> Unit,
) {
    private var servicio: SpeechService? = null
    private var reconocedor: Recognizer? = null

    val escuchando: Boolean get() = servicio != null

    private val oyente = object : RecognitionListener {
        override fun onPartialResult(hypothesis: String?) = revisar(hypothesis)
        override fun onResult(hypothesis: String?) = revisar(hypothesis)
        override fun onFinalResult(hypothesis: String?) = revisar(hypothesis)
        override fun onError(exception: Exception?) {
            Log.e(TAG, "Error en Vosk", exception)
        }
        override fun onTimeout() = Unit
    }

    private fun revisar(json: String?) {
        if (servicio != null && PalabraActivacion.detectada(json)) {
            Log.d(TAG, "Palabra de activación detectada")
            detener()
            alDetectar()
        }
    }

    fun iniciar() {
        if (servicio != null) return
        val nuevoReconocedor = Recognizer(modelo, FRECUENCIA, PalabraActivacion.GRAMATICA)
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
