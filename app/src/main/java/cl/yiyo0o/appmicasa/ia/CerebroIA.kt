package cl.yiyo0o.appmicasa.ia

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * La IA que maneja el asistente: recibe lo que dijo el usuario, decide qué
 * herramientas usar (aire, luz, datos, memoria) y arma la respuesta hablada.
 *
 * Recuerda la conversación reciente unos minutos, para entender cosas como
 * "súbele un poco más", y lo aprendido para siempre a través de [Memoria].
 */
class CerebroIA(
    private val gemini: ClienteGemini,
    private val herramientas: Herramientas,
    private val memoria: Memoria,
    private val ahora: () -> LocalDateTime = LocalDateTime::now,
) {
    /** Turnos recientes (solo texto) para dar contexto. */
    private val historial = ArrayDeque<JSONObject>()
    private var ultimoUso: LocalDateTime? = null

    /** Responde una frase del usuario. Lanza [ErrorIA] si la IA no está disponible. */
    suspend fun responder(textoUsuario: String): String {
        val momento = ahora()
        if (ultimoUso?.plusMinutes(MINUTOS_CONTEXTO)?.isBefore(momento) == true) historial.clear()
        ultimoUso = momento

        val turnoUsuario = texto("user", textoUsuario)
        val contenidos = JSONArray()
        historial.forEach { contenidos.put(it) }
        contenidos.put(turnoUsuario)

        val declaraciones = herramientas.declaraciones()
        repeat(MAX_RONDAS) {
            val respuesta = gemini.generar(instrucciones(momento), contenidos, declaraciones)
            val partes = respuesta.optJSONArray("parts") ?: JSONArray()
            val llamadas = (0 until partes.length())
                .mapNotNull { partes.optJSONObject(it)?.optJSONObject("functionCall") }
            if (llamadas.isEmpty()) {
                val final = limpiar(
                    (0 until partes.length())
                        .mapNotNull { partes.optJSONObject(it) }
                        .filterNot { it.optBoolean("thought") }
                        .joinToString(" ") { it.optString("text") },
                )
                val dicho = final.ifBlank { "Listo." }
                guardarTurno(turnoUsuario, texto("model", dicho))
                return dicho
            }
            // Se devuelve el contenido del modelo tal cual (incluye las firmas de pensamiento).
            contenidos.put(respuesta.put("role", "model"))
            val resultados = JSONArray()
            for (llamada in llamadas) {
                val nombre = llamada.optString("name")
                val resultado = herramientas.ejecutar(nombre, llamada.optJSONObject("args") ?: JSONObject())
                val funcion = JSONObject()
                    .put("name", nombre)
                    .put("response", JSONObject().put("resultado", resultado))
                if (llamada.has("id")) funcion.put("id", llamada.get("id"))
                resultados.put(JSONObject().put("functionResponse", funcion))
            }
            contenidos.put(JSONObject().put("role", "user").put("parts", resultados))
        }
        throw ErrorIA("La IA se enredó con la orden.")
    }

    private fun guardarTurno(usuario: JSONObject, modelo: JSONObject) {
        historial.addLast(usuario)
        historial.addLast(modelo)
        while (historial.size > MAX_TURNOS_HISTORIAL * 2) historial.removeFirst()
    }

    fun instrucciones(momento: LocalDateTime): String {
        val datos = memoria.datos()
        val recuerdos = if (datos.isEmpty()) "Todavía no sabes nada del usuario." else datos.joinToString("\n") { "- $it" }
        return """
            Eres "Casa", el asistente de voz de una casa en Santiago de Chile. Hablas español de Chile, cercano y breve.
            Tus respuestas se leen en voz alta: usa una a tres frases, sin listas, sin emojis, sin asteriscos ni formato.
            Para prender, apagar o cambiar el aire o la luz usa siempre las herramientas; nunca digas que hiciste algo sin usarlas.
            Para hora, fecha, clima de Santiago, dólar y UF usa consultar_dato. Para otras preguntas responde con lo que sabes y,
            si no estás seguro o es algo de actualidad que no puedes saber, dilo.
            Cuando el usuario cuente un gusto, una costumbre o un dato personal, o pida que recuerdes algo, guárdalo con recordar.
            Usa lo que recuerdas para hacer las cosas como le gustan (por ejemplo, la temperatura preferida).
            Si te piden olvidar algo, usa olvidar.
            Ahora es ${FORMATO.format(momento)}.
            Estado actual: ${herramientas.describirCasa()}
            Lo que recuerdas del usuario:
            $recuerdos
        """.trimIndent()
    }

    private fun texto(rol: String, texto: String) = JSONObject()
        .put("role", rol)
        .put("parts", JSONArray().put(JSONObject().put("text", texto)))

    companion object {
        const val MAX_RONDAS = 5
        const val MAX_TURNOS_HISTORIAL = 6
        const val MINUTOS_CONTEXTO = 5L

        private val FORMATO = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy, HH:mm", Locale.forLanguageTag("es-CL"))

        /** Quita marcas de formato que el lector de voz diría en voz alta. */
        fun limpiar(texto: String): String = texto
            .replace(Regex("[*_#`]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
