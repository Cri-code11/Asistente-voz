package cl.yiyo0o.appmicasa.voz

/**
 * Qué tan seguro tiene que estar Vosk antes de despertar al asistente.
 * Más exigente = menos activaciones falsas, pero hay que decir "oye casa" más claro.
 */
enum class Exigencia(
    val etiqueta: String,
    /** Confianza mínima (0 a 1) que Vosk debe dar a cada palabra de la frase. */
    val confianzaMinima: Double,
    /** Cuántos otros sonidos o palabras pueden venir junto a la frase en la misma pausa. */
    val maximoPalabrasExtra: Int,
) {
    NORMAL("Normal", 0.80, 3),
    ALTA("Alta", 0.90, 2),
    MAXIMA("Máxima", 0.97, 1);

    companion object {
        val PREDETERMINADA = ALTA

        fun desdeNombre(nombre: String?): Exigencia =
            entries.firstOrNull { it.name == nombre } ?: PREDETERMINADA
    }
}

/** Funciones puras para reconocer la palabra de activación en lo que entrega Vosk. */
object PalabraActivacion {

    /** Frase que despierta al asistente. */
    const val FRASE = "oye casa"

    /**
     * Palabras "señuelo": si la gramática solo tuviera "oye casa", Vosk tendería a
     * convertir cualquier voz de fondo en "oye casa". Con estas alternativas, las
     * conversaciones de alrededor se reconocen como otras palabras y no despiertan al asistente.
     */
    private val SENUELOS = listOf(
        "oye", "casa", "oiga", "oigan", "hoy", "ya", "yo", "y", "o", "a", "e",
        "que", "qué", "la", "el", "de", "en", "es", "no", "sí", "se", "me", "mi",
        "eso", "esa", "ese", "hola", "bueno", "pues", "nada", "cosa", "caso", "pasa",
        "taza", "masa", "baja", "llega", "deja", "oro", "hoja", "olla",
        "la casa", "mi casa", "en casa", "tu casa", "qué pasa", "o sea",
    )

    /** Gramática para Vosk: la frase, los señuelos y "desconocido". */
    val GRAMATICA: String = (listOf(FRASE) + SENUELOS + "[unk]")
        .joinToString(prefix = "[", postfix = "]", separator = ", ") { "\"$it\"" }

    /**
     * true si el resultado final de Vosk (con palabras y confianza, setWords(true))
     * trae la frase completa, con buena confianza y sin mucha otra conversación alrededor.
     * Los resultados parciales ({"partial": ...}) no se aceptan: son los que más se equivocan.
     */
    fun detectada(
        jsonVosk: String?,
        exigencia: Exigencia = Exigencia.PREDETERMINADA,
        frase: String = FRASE,
    ): Boolean {
        if (jsonVosk.isNullOrBlank()) return false
        val objetivo = frase.split(" ").filter { it.isNotBlank() }
        val palabras = PalabrasVosk.extraer(jsonVosk)
        if (palabras.isEmpty()) {
            // Sin detalle por palabra: solo vale si dijo exactamente la frase.
            return TextoVosk.extraerResultado(jsonVosk) == frase
        }
        val encontrada = (0..palabras.size - objetivo.size).any { i ->
            objetivo.indices.all { j ->
                val p = palabras[i + j]
                p.palabra == objetivo[j] && p.confianza >= exigencia.confianzaMinima
            }
        }
        if (!encontrada) return false
        val extras = palabras.size - objetivo.size
        return extras <= exigencia.maximoPalabrasExtra
    }
}

/** Una palabra reconocida por Vosk con su confianza (0 a 1). */
data class PalabraVosk(val palabra: String, val confianza: Double)

/** Lee la lista "result" del JSON de Vosk, sin depender de org.json. */
object PalabrasVosk {
    private val OBJETO = Regex("\\{[^{}]*\\}")
    private val PALABRA = Regex("\"word\"\\s*:\\s*\"([^\"]*)\"")
    private val CONFIANZA = Regex("\"conf\"\\s*:\\s*([0-9.eE+-]+)")

    fun extraer(jsonVosk: String): List<PalabraVosk> = OBJETO.findAll(jsonVosk).mapNotNull { m ->
        val palabra = PALABRA.find(m.value)?.groupValues?.get(1) ?: return@mapNotNull null
        val confianza = CONFIANZA.find(m.value)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
        PalabraVosk(palabra, confianza)
    }.toList()
}

/** Saca el texto del JSON que entrega Vosk, sin depender de org.json. */
object TextoVosk {
    private val CAMPO = Regex("\"(?:text|partial)\"\\s*:\\s*\"([^\"]*)\"")
    private val SOLO_TEXTO = Regex("\"text\"\\s*:\\s*\"([^\"]*)\"")

    fun extraer(jsonVosk: String?): String? {
        if (jsonVosk.isNullOrBlank()) return null
        return CAMPO.find(jsonVosk)?.groupValues?.get(1)?.trim()
    }

    /** Solo el texto de un resultado final, nunca de un parcial. */
    fun extraerResultado(jsonVosk: String?): String? {
        if (jsonVosk.isNullOrBlank()) return null
        return SOLO_TEXTO.find(jsonVosk)?.groupValues?.get(1)?.trim()
    }
}
