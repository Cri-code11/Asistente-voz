package cl.yiyo0o.appmicasa.voz

/** Funciones puras para reconocer la palabra de activación en lo que entrega Vosk. */
object PalabraActivacion {

    /** Frase que despierta al asistente. */
    const val FRASE = "oye casa"

    /** Gramática para Vosk: solo la frase o "desconocido", así casi no hay falsas alarmas. */
    val GRAMATICA: String = "[\"$FRASE\", \"[unk]\"]"

    private val CAMPO = Regex("\"(?:text|partial)\"\\s*:\\s*\"([^\"]*)\"")

    /** true si el JSON de Vosk ({"text": "..."} o {"partial": "..."}) contiene la frase. */
    fun detectada(jsonVosk: String?, frase: String = FRASE): Boolean {
        if (jsonVosk.isNullOrBlank()) return false
        val texto = CAMPO.find(jsonVosk)?.groupValues?.get(1) ?: return false
        return texto.contains(frase)
    }
}
