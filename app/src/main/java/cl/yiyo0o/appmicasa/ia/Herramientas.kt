package cl.yiyo0o.appmicasa.ia

import cl.yiyo0o.appmicasa.comandos.Comando
import cl.yiyo0o.appmicasa.comandos.Ejecutor
import cl.yiyo0o.appmicasa.consultas.Consulta
import cl.yiyo0o.appmicasa.dispositivos.ControlCasa
import cl.yiyo0o.appmicasa.dispositivos.EstadoAire
import cl.yiyo0o.appmicasa.dispositivos.ModoAire
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lo que la IA puede hacer en la casa. Cada herramienta se describe para Gemini
 * (nombre, qué hace y sus parámetros) y se ejecuta con el mismo código que usa
 * el intérprete por reglas, así el aire y la luz se manejan igual que antes.
 */
class Herramientas(
    private val casa: ControlCasa,
    private val memoria: Memoria,
    private val consultar: suspend (Consulta) -> String,
) {
    private val ejecutor = Ejecutor(casa)

    /** Descripciones para el campo functionDeclarations de Gemini. */
    fun declaraciones(): JSONArray = JSONArray()
        .put(
            funcion(
                "controlar_aire",
                "Prende o apaga el aire acondicionado, cambia su temperatura o su modo. " +
                    "Manda solo lo que hay que cambiar.",
                propiedades = JSONObject()
                    .put("encendido", tipo("boolean", "true para prender, false para apagar"))
                    .put(
                        "temperatura",
                        tipo("integer", "Grados entre ${EstadoAire.TEMP_MIN} y ${EstadoAire.TEMP_MAX}"),
                    )
                    .put(
                        "modo",
                        tipo("string", "Modo del aire").put("enum", JSONArray(ModoAire.entries.map { it.name.lowercase() })),
                    ),
            ),
        )
        .put(
            funcion(
                "controlar_luz",
                "Prende o apaga la luz, o cambia su brillo. Manda solo lo que hay que cambiar.",
                propiedades = JSONObject()
                    .put("encendida", tipo("boolean", "true para prender, false para apagar"))
                    .put("brillo", tipo("integer", "Brillo de 1 a 100"))
                    .put("pieza", tipo("string", "Pieza de la luz, si hay más de una")),
            ),
        )
        .put(
            funcion(
                "consultar_dato",
                "Trae un dato real: hora, fecha, clima de Santiago ahora o mañana, valor del dólar o de la UF en pesos chilenos.",
                propiedades = JSONObject().put(
                    "dato",
                    tipo("string", "Qué dato").put("enum", JSONArray(Consulta.entries.map { it.name.lowercase() })),
                ),
                requeridos = listOf("dato"),
            ),
        )
        .put(funcion("estado_casa", "Dice cómo están ahora el aire y la luz."))
        .put(
            funcion(
                "recordar",
                "Guarda para siempre un gusto, costumbre o dato que el usuario cuenta o pide recordar.",
                propiedades = JSONObject()
                    .put("dato", tipo("string", "El dato en una frase corta, en tercera persona. Ej: Le gusta el aire a 23 grados.")),
                requeridos = listOf("dato"),
            ),
        )
        .put(
            funcion(
                "olvidar",
                "Borra de la memoria los datos que contengan un texto.",
                propiedades = JSONObject().put("texto", tipo("string", "Palabra o frase que aparece en el dato a borrar")),
                requeridos = listOf("texto"),
            ),
        )

    /** Ejecuta una herramienta pedida por la IA y devuelve el resultado en palabras. */
    suspend fun ejecutar(nombre: String, args: JSONObject): String = when (nombre) {
        "controlar_aire" -> controlarAire(args)
        "controlar_luz" -> controlarLuz(args)
        "consultar_dato" -> {
            val consulta = Consulta.entries.firstOrNull { it.name.equals(args.optString("dato"), ignoreCase = true) }
            if (consulta == null) "No conozco ese dato." else consultar(consulta)
        }
        "estado_casa" -> describirCasa()
        "recordar" ->
            if (memoria.recordar(args.optString("dato"))) "Guardado." else "No había nada que guardar."
        "olvidar" -> "Borré ${memoria.olvidar(args.optString("texto"))} dato(s)."
        else -> "No existe la herramienta $nombre."
    }

    private suspend fun controlarAire(args: JSONObject): String {
        val comandos = buildList {
            if (args.has("encendido")) add(Comando.EncenderAire(args.optBoolean("encendido")))
            if (args.has("modo")) {
                val modo = ModoAire.entries.firstOrNull { it.name.equals(args.optString("modo"), ignoreCase = true) }
                if (modo != null) add(Comando.CambiarModo(modo))
            }
            if (args.has("temperatura")) add(Comando.TemperaturaExacta(args.optInt("temperatura")))
        }
        return if (comandos.isEmpty()) "No se indicó qué cambiar." else ejecutor.ejecutar(comandos)
    }

    private suspend fun controlarLuz(args: JSONObject): String {
        val pieza = args.optString("pieza").trim().lowercase()
        // Solo se usa la pieza si existe: una pieza desconocida no debe tocar todas las luces.
        val piezas = casa.estado.value.luces.map { it.pieza }.filter { it == pieza }
        val comandos = buildList {
            if (args.has("encendida")) add(Comando.EncenderLuces(args.optBoolean("encendida"), piezas, todas = false))
            if (args.has("brillo")) {
                add(Comando.BrilloLuces(args.optInt("brillo").coerceIn(1, 100), piezas, todas = false))
            }
        }
        return if (comandos.isEmpty()) "No se indicó qué cambiar." else ejecutor.ejecutar(comandos)
    }

    fun describirCasa(): String {
        val estado = casa.estado.value
        val aire = estado.aire
        val textoAire = if (aire.encendido) {
            "Aire prendido en ${aire.modo.nombre} a ${aire.temperatura} grados."
        } else {
            "Aire apagado (quedó en ${aire.modo.nombre} a ${aire.temperatura} grados)."
        }
        val textoLuces = estado.luces.joinToString(" ") {
            if (it.encendida) "Luz de ${it.pieza} prendida al ${it.brillo}%." else "Luz de ${it.pieza} apagada."
        }
        return "$textoAire $textoLuces".trim()
    }

    private fun funcion(
        nombre: String,
        descripcion: String,
        propiedades: JSONObject? = null,
        requeridos: List<String> = emptyList(),
    ): JSONObject {
        val f = JSONObject().put("name", nombre).put("description", descripcion)
        if (propiedades != null) {
            val parametros = JSONObject().put("type", "object").put("properties", propiedades)
            if (requeridos.isNotEmpty()) parametros.put("required", JSONArray(requeridos))
            f.put("parameters", parametros)
        }
        return f
    }

    private fun tipo(tipo: String, descripcion: String) =
        JSONObject().put("type", tipo).put("description", descripcion)
}
