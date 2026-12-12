package cl.yiyo0o.appmicasa.voz

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * Lee respuestas en voz alta. Prueba español de Chile y cae a otras variantes de español.
 */
class Hablante(context: Context) : TextToSpeech.OnInitListener {

    private val tts = TextToSpeech(context.applicationContext, this)
    private var listo = false
    private var pendiente: String? = null
    private var contador = 0

    /** Se llama cuando termina de hablar (desde un hilo del motor de voz). */
    var alTerminarDeHablar: (() -> Unit)? = null

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        val candidatos = listOf(
            Locale.forLanguageTag("es-CL"),
            Locale.forLanguageTag("es-US"),
            Locale.forLanguageTag("es-419"),
            Locale.forLanguageTag("es"),
        )
        listo = candidatos.any { idioma ->
            tts.setLanguage(idioma) >= TextToSpeech.LANG_AVAILABLE
        }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) {
                alTerminarDeHablar?.invoke()
            }
            @Deprecated("Requerido por la API")
            override fun onError(utteranceId: String?) {
                alTerminarDeHablar?.invoke()
            }
        })
        pendiente?.let { decir(it) }
        pendiente = null
    }

    fun decir(texto: String) {
        if (!listo) {
            pendiente = texto
            return
        }
        tts.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "frase-${contador++}")
    }

    fun callar() {
        tts.stop()
    }

    fun liberar() {
        tts.stop()
        tts.shutdown()
    }
}
