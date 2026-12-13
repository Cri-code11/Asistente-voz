package cl.yiyo0o.appmicasa.voz

import android.util.Log
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService

/**
 * Escucha una orden completa con Vosk, sin internet ni el reconocedor de Google.
 * Se usa cuando el teléfono está bloqueado, porque ahí Android puede no dejar
 * que el reconocedor de Google use el micrófono.
 */
class ReconocedorVosk(private val modelo: Model) {

    private var servicio: SpeechService? = null
    private var reconocedor: Recognizer? = null

    fun escuchar(oyente: ReconocedorVoz.Oyente) {
        detener()
        val nuevoReconocedor = Recognizer(modelo, FRECUENCIA)
        val nuevoServicio = SpeechService(nuevoReconocedor, FRECUENCIA)
        reconocedor = nuevoReconocedor
        servicio = nuevoServicio
        var terminado = false

        fun terminar(texto: String?) {
            if (terminado) return
            terminado = true
            detener()
            if (texto.isNullOrBlank()) {
                oyente.alError("No escuché nada. Intenta de nuevo.")
            } else {
                oyente.alResultado(texto)
            }
            oyente.alTerminar()
        }

        oyente.alEmpezar()
        nuevoServicio.startListening(object : RecognitionListener {
            override fun onPartialResult(hypothesis: String?) {
                TextoVosk.extraer(hypothesis)?.takeIf { it.isNotBlank() }?.let(oyente::alResultadoParcial)
            }

            // Vosk entrega un resultado cuando detecta una pausa al final de la frase.
            override fun onResult(hypothesis: String?) {
                val texto = TextoVosk.extraer(hypothesis)
                if (!texto.isNullOrBlank()) terminar(texto)
            }

            override fun onFinalResult(hypothesis: String?) = terminar(TextoVosk.extraer(hypothesis))

            override fun onError(exception: Exception?) {
                Log.e(TAG, "Error en Vosk", exception)
                terminar(null)
            }

            override fun onTimeout() = terminar(null)
        }, TIEMPO_MAXIMO_MS)
    }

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
        const val TAG = "ReconocedorVosk"
        const val FRECUENCIA = 16000f
        const val TIEMPO_MAXIMO_MS = 8_000
    }
}
