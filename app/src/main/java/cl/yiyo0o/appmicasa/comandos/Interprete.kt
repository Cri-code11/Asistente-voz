package cl.yiyo0o.appmicasa.comandos

import cl.yiyo0o.appmicasa.dispositivos.ModoAire
import java.text.Normalizer

/**
 * Convierte una frase en español en comandos para la casa, usando reglas.
 *
 * Funciona sin internet y nunca inventa una acción: si la frase no calza con
 * ninguna regla devuelve una lista vacía, y en la etapa 3 esa frase irá a la IA.
 */
class Interprete(
    /** Nombres de las piezas que tienen luz, por ejemplo "living", "pieza", "cocina". */
    private val piezasConocidas: () -> List<String>,
) {

    fun interpretar(frase: String): List<Comando> {
        val texto = normalizar(frase)
        val palabras = texto.split(" ").filter { it.isNotBlank() }
        if (palabras.isEmpty()) return emptyList()

        val hablaDeLuz = palabras.any { it in PALABRAS_LUZ }
        val hablaDeAire = palabras.any { it in PALABRAS_AIRE } ||
            palabras.any { it in PALABRAS_TEMPERATURA } ||
            ("modo" in palabras && modoEn(palabras) != null)

        return when {
            hablaDeLuz && !hablaDeAire -> comandosDeLuz(palabras)
            hablaDeAire && !hablaDeLuz -> comandosDeAire(palabras)
            hablaDeAire && hablaDeLuz -> comandosDeAire(palabras) + comandosDeLuz(palabras)
            else -> emptyList()
        }
    }

    // ---------- Aire ----------

    private fun comandosDeAire(p: List<String>): List<Comando> {
        val comandos = mutableListOf<Comando>()
        val sube = p.any { it in VERBOS_SUBIR }
        val baja = p.any { it in VERBOS_BAJAR }

        when {
            p.any { it in VERBOS_APAGAR } -> comandos += Comando.EncenderAire(false)
            p.any { it in VERBOS_ENCENDER } -> comandos += Comando.EncenderAire(true)
        }

        modoEn(p)?.let { modo ->
            // "sube el calor" no es un cambio de modo.
            if (!sube && !baja || "modo" in p) comandos += Comando.CambiarModo(modo)
        }

        val exacta = temperaturaExacta(p)
        when {
            exacta != null -> comandos += Comando.TemperaturaExacta(exacta)
            sube || baja -> {
                val cuanto = gradosRelativos(p) ?: 1
                comandos += Comando.TemperaturaRelativa(if (sube) cuanto else -cuanto)
            }
        }
        return comandos
    }

    private fun modoEn(p: List<String>): ModoAire? = when {
        p.any { it == "frio" || it == "enfriar" || it == "enfria" } -> ModoAire.FRIO
        p.any { it == "calor" || it == "calefaccion" || it == "calentar" || it == "calienta" } -> ModoAire.CALOR
        p.any { it == "seco" || it == "deshumidificar" } -> ModoAire.SECO
        p.any { it == "ventilador" || it == "ventilar" } -> ModoAire.VENTILADOR
        p.any { it == "automatico" || it == "auto" } -> ModoAire.AUTOMATICO
        else -> null
    }

    /** "a 22", "en 22", "pon 22 grados" (sin subir ni bajar). */
    private fun temperaturaExacta(p: List<String>): Int? {
        for (i in p.indices) {
            val n = p[i].toIntOrNull() ?: continue
            if (n !in 10..35) continue
            val anterior = p.getOrNull(i - 1)
            if (anterior == "a" || anterior == "en" || anterior == "los") return n
            val siguiente = p.getOrNull(i + 1)
            val subeOBaja = p.any { it in VERBOS_SUBIR || it in VERBOS_BAJAR }
            if (!subeOBaja && (siguiente == "grados" || siguiente == "grado")) return n
        }
        return null
    }

    /** "baja dos grados" -> 2. */
    private fun gradosRelativos(p: List<String>): Int? {
        for (i in p.indices) {
            val n = p[i].toIntOrNull() ?: continue
            val siguiente = p.getOrNull(i + 1)
            if ((siguiente == "grados" || siguiente == "grado") && n in 1..10) return n
        }
        return null
    }

    // ---------- Luces ----------

    private fun comandosDeLuz(p: List<String>): List<Comando> {
        val piezas = piezasConocidas().filter { pieza ->
            val partes = normalizar(pieza).split(" ")
            partes.all { it in p }
        }
        val todas = "todas" in p || "todo" in p || "toda" in p ||
            (piezas.isEmpty() && p.any { it == "luces" || it == "ampolletas" })

        val brillo = brilloEn(p)
        if (brillo != null) return listOf(Comando.BrilloLuces(brillo, piezas, todas))

        return when {
            p.any { it in VERBOS_APAGAR } -> listOf(Comando.EncenderLuces(false, piezas, todas))
            p.any { it in VERBOS_ENCENDER } -> listOf(Comando.EncenderLuces(true, piezas, todas))
            p.any { it in VERBOS_SUBIR } -> listOf(Comando.BrilloLuces(100, piezas, todas))
            p.any { it in VERBOS_BAJAR } -> listOf(Comando.BrilloLuces(30, piezas, todas))
            else -> emptyList()
        }
    }

    /** "al 50", "50 por ciento", "50 %". */
    private fun brilloEn(p: List<String>): Int? {
        for (i in p.indices) {
            val n = p[i].toIntOrNull() ?: continue
            if (n !in 1..100) continue
            val anterior = p.getOrNull(i - 1)
            val siguiente = p.getOrNull(i + 1)
            if (anterior == "al" || siguiente == "por" || siguiente == "porciento" || siguiente == "%") {
                return n
            }
        }
        return null
    }

    companion object {
        private val PALABRAS_AIRE = setOf("aire", "clima", "climatizador", "split", "acondicionado")
        private val PALABRAS_TEMPERATURA = setOf("temperatura", "grados", "grado")
        private val PALABRAS_LUZ = setOf("luz", "luces", "ampolleta", "ampolletas", "lampara", "lamparas")

        private val VERBOS_ENCENDER = setOf(
            "prende", "prender", "prendeme", "prendelo", "prendela", "prendelas",
            "enciende", "encender", "enciendeme", "enciendelo", "enciendela", "enciendelas",
            "activa", "activar", "conecta", "pon", "ponme", "ponlo", "ponla",
        )
        private val VERBOS_APAGAR = setOf(
            "apaga", "apagar", "apagame", "apagalo", "apagala", "apagalas",
            "desactiva", "desactivar", "desconecta", "corta",
        )
        private val VERBOS_SUBIR = setOf("sube", "subir", "subele", "subelo", "aumenta", "aumentar", "mas")
        private val VERBOS_BAJAR = setOf("baja", "bajar", "bajale", "bajalo", "disminuye", "disminuir", "menos")

        private val NUMEROS = mapOf(
            "un" to 1, "uno" to 1, "una" to 1, "dos" to 2, "tres" to 3, "cuatro" to 4,
            "cinco" to 5, "seis" to 6, "siete" to 7, "ocho" to 8, "nueve" to 9, "diez" to 10,
            "once" to 11, "doce" to 12, "trece" to 13, "catorce" to 14, "quince" to 15,
            "dieciseis" to 16, "diecisiete" to 17, "dieciocho" to 18, "diecinueve" to 19,
            "veinte" to 20, "veintiuno" to 21, "veintiun" to 21, "veintidos" to 22,
            "veintitres" to 23, "veinticuatro" to 24, "veinticinco" to 25, "veintiseis" to 26,
            "veintisiete" to 27, "veintiocho" to 28, "veintinueve" to 29, "treinta" to 30,
            "cincuenta" to 50, "cien" to 100,
        )

        /** Minúsculas, sin tildes ni signos, y números escritos pasados a dígitos. */
        fun normalizar(frase: String): String {
            val sinTildes = Normalizer.normalize(frase.lowercase(), Normalizer.Form.NFD)
                .replace(Regex("\\p{Mn}+"), "")
            return sinTildes
                .replace("%", " % ")
                .replace(Regex("[^a-z0-9% ]"), " ")
                .replace(Regex("(\\d+)"), " $1 ")
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .map { palabra -> NUMEROS[palabra]?.toString() ?: palabra }
                .joinToString(" ")
        }
    }
}
