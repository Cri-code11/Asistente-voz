package cl.yiyo0o.appmicasa.consultas

import cl.yiyo0o.appmicasa.comandos.Interprete

/**
 * Reconoce preguntas de datos: hora, fecha, clima, dólar y UF.
 * Se usa después del intérprete de comandos, así "apaga el clima" sigue siendo una orden para el aire.
 */
object InterpreteConsultas {

    fun interpretar(frase: String): Consulta? {
        val p = Interprete.normalizar(frase).split(" ").filter { it.isNotBlank() }.toSet()
        if (p.isEmpty()) return null

        // "mañana" como día, no "en la mañana".
        val manana = "manana" in p && "en la manana" !in Interprete.normalizar(frase)
        return when {
            "dolar" in p || "dolares" in p -> Consulta.DOLAR
            "uf" in p || ("unidad" in p && "fomento" in p) -> Consulta.UF
            esClima(p) -> if (manana) Consulta.CLIMA_MANANA else Consulta.CLIMA_AHORA
            "hora" in p || "horas" in p -> Consulta.HORA
            "fecha" in p || ("dia" in p && ("hoy" in p || "que" in p || "es" in p)) -> Consulta.FECHA
            else -> null
        }
    }

    private fun esClima(p: Set<String>): Boolean =
        p.any { it in PALABRAS_CLIMA } ||
            ("temperatura" in p && p.any { it in AFUERA }) ||
            ("hace" in p && ("calor" in p || "frio" in p))

    private val PALABRAS_CLIMA = setOf(
        "clima", "tiempo", "pronostico", "llover", "llueve", "lluvia", "lloviendo",
        "nublado", "soleado", "sol",
    )
    private val AFUERA = setOf("afuera", "fuera", "exterior", "hace", "hara", "calle")
}
