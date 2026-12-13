package cl.yiyo0o.appmicasa.comandos

import cl.yiyo0o.appmicasa.dispositivos.ControlCasa
import cl.yiyo0o.appmicasa.dispositivos.ErrorEquipo
import cl.yiyo0o.appmicasa.dispositivos.EstadoAire

/** Aplica comandos a la casa y arma la respuesta que se dice en voz alta. */
class Ejecutor(private val casa: ControlCasa) {

    suspend fun ejecutar(comandos: List<Comando>): String {
        val respuestas = mutableListOf<String>()
        for (comando in comandos) {
            respuestas += try {
                ejecutar(comando)
            } catch (e: ErrorEquipo) {
                e.mensaje
            }
        }
        return respuestas.joinToString(" ")
    }

    private suspend fun ejecutar(comando: Comando): String = when (comando) {
        is Comando.EncenderAire -> {
            casa.encenderAire(comando.encender)
            if (comando.encender) "Listo, prendí el aire." else "Listo, apagué el aire."
        }

        is Comando.TemperaturaExacta -> fijarTemperatura(comando.grados)

        is Comando.TemperaturaRelativa ->
            fijarTemperatura(casa.estado.value.aire.temperatura + comando.delta)

        is Comando.CambiarModo -> {
            casa.fijarModo(comando.modo)
            "Aire en modo ${comando.modo.nombre}."
        }

        is Comando.EncenderLuces -> {
            val ids = idsDeLuces(comando.piezas, comando.todas)
            if (ids == null) {
                preguntaCualLuz()
            } else {
                casa.encenderLuces(ids, comando.encender)
                val verbo = if (comando.encender) "Prendí" else "Apagué"
                "$verbo ${describirLuces(comando.piezas, ids)}."
            }
        }

        is Comando.BrilloLuces -> {
            val ids = idsDeLuces(comando.piezas, comando.todas)
            if (ids == null) {
                preguntaCualLuz()
            } else {
                casa.fijarBrillo(ids, comando.brillo)
                "Dejé ${describirLuces(comando.piezas, ids)} al ${comando.brillo} por ciento."
            }
        }
    }

    private suspend fun fijarTemperatura(pedida: Int): String {
        val grados = pedida.coerceIn(EstadoAire.TEMP_MIN, EstadoAire.TEMP_MAX)
        casa.fijarTemperatura(grados)
        val limite = when {
            pedida < EstadoAire.TEMP_MIN -> " Es el mínimo."
            pedida > EstadoAire.TEMP_MAX -> " Es el máximo."
            else -> ""
        }
        val apagado = if (!casa.estado.value.aire.encendido) " Ojo, el aire está apagado." else ""
        return "Aire en $grados grados.$limite$apagado"
    }

    /**
     * Devuelve los ids de las luces a cambiar: lista vacía = todas,
     * null = no se sabe cuál (hay varias y el usuario no dijo).
     */
    private fun idsDeLuces(piezas: List<String>, todas: Boolean): List<String>? {
        val luces = casa.estado.value.luces
        return when {
            piezas.isNotEmpty() -> luces.filter { it.pieza in piezas }.map { it.id }
            todas -> emptyList()
            luces.size == 1 -> listOf(luces.first().id)
            else -> null
        }
    }

    private fun describirLuces(piezas: List<String>, ids: List<String>): String {
        val total = casa.estado.value.luces.size
        return when {
            ids.isEmpty() || (ids.size == total && total > 1 && piezas.isEmpty()) -> "todas las luces"
            piezas.size == 1 -> "la luz ${dePieza(piezas.first())}"
            piezas.size > 1 -> "las luces ${unir(piezas.map(::dePieza))}"
            else -> "la luz"
        }
    }

    private fun preguntaCualLuz(): String {
        val piezas = casa.estado.value.luces.map { it.pieza }
        return "¿Cuál luz? ${unir(piezas.map { "la ${dePieza(it)}" }, "o").replaceFirstChar { it.uppercase() }}."
    }

    private fun dePieza(pieza: String) =
        if (pieza == "living" || pieza == "comedor" || pieza == "baño") "del $pieza" else "de la $pieza"

    private fun unir(partes: List<String>, conector: String = "y"): String = when (partes.size) {
        0 -> ""
        1 -> partes.first()
        else -> partes.dropLast(1).joinToString(", ") + " $conector " + partes.last()
    }
}
