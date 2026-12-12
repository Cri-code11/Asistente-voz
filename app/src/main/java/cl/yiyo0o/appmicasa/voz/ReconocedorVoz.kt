package cl.yiyo0o.appmicasa.voz

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log

/**
 * Envuelve el SpeechRecognizer de Android para escuchar una sola frase en español.
 *
 * Prueba primero español de Chile y, si el reconocedor del equipo no lo tiene,
 * pasa a otras variantes de español y al final al idioma del sistema.
 * Si la app de Google está instalada, usa su reconocedor, que soporta más idiomas
 * que el reconocedor integrado de algunos equipos.
 *
 * Debe crearse y usarse desde el hilo principal.
 */
class ReconocedorVoz(context: Context) {

    interface Oyente {
        fun alEmpezar()
        fun alResultadoParcial(texto: String)
        fun alResultado(texto: String)
        fun alError(mensaje: String)
        fun alTerminar()
    }

    private val appContext = context.applicationContext
    private val hiloPrincipal = Handler(Looper.getMainLooper())
    private var reconocedor: SpeechRecognizer? = null

    /** Índice del idioma que funcionó la última vez, para no repetir los que fallan. */
    private var indiceIdioma = 0

    val disponible: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(appContext)

    fun escuchar(oyente: Oyente) {
        detener()
        val nuevo = crearReconocedor()
        nuevo.setRecognitionListener(Adaptador(oyente))
        reconocedor = nuevo

        val idioma = IDIOMAS.getOrNull(indiceIdioma)
        Log.d(TAG, "Escuchando con idioma ${idioma ?: "del sistema"}")
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            if (idioma != null) {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, idioma)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, idioma)
            }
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

    private fun crearReconocedor(): SpeechRecognizer {
        val google = servicioDeGoogle()
        return if (google != null) {
            SpeechRecognizer.createSpeechRecognizer(appContext, google)
        } else {
            SpeechRecognizer.createSpeechRecognizer(appContext)
        }
    }

    /** Busca el servicio de reconocimiento de la app de Google, si está instalada. */
    private fun servicioDeGoogle(): ComponentName? {
        val servicios = appContext.packageManager.queryIntentServices(
            Intent(RecognitionService.SERVICE_INTERFACE), 0
        )
        return servicios
            .map { it.serviceInfo }
            .firstOrNull { it.packageName == PAQUETE_GOOGLE }
            ?.let { ComponentName(it.packageName, it.name) }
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
            hiloPrincipal.post { detener() }
        }

        override fun onError(error: Int) {
            val esDeIdioma = error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
            if (esDeIdioma && indiceIdioma < IDIOMAS.size) {
                // Probar la siguiente variante de español sin molestar al usuario.
                Log.w(TAG, "Idioma ${IDIOMAS.getOrNull(indiceIdioma)} no disponible (error $error)")
                indiceIdioma++
                hiloPrincipal.post { escuchar(oyente) }
                return
            }
            oyente.alError(mensajeDeError(error))
            oyente.alTerminar()
            hiloPrincipal.post { detener() }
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
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
            "El reconocedor de voz no tiene español. Instala o actualiza la app de Google."
        else -> "Error de reconocimiento ($codigo)."
    }

    private companion object {
        const val TAG = "ReconocedorVoz"
        const val PAQUETE_GOOGLE = "com.google.android.googlequicksearchbox"

        /** Variantes de español en orden de preferencia; al final se usa el idioma del sistema. */
        val IDIOMAS = listOf("es-CL", "es-US", "es-419", "es-ES")
    }
}
