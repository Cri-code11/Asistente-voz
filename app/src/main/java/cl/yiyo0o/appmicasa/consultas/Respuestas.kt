package cl.yiyo0o.appmicasa.consultas

import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/** Arma las frases habladas de las consultas. Funciones puras, fáciles de probar. */
object Respuestas {

    private val ES_CL: Locale = Locale.forLanguageTag("es-CL")

    fun hora(t: LocalTime): String {
        val h12 = if (t.hour % 12 == 0) 12 else t.hour % 12
        val inicio = if (h12 == 1) "Es la 1" else "Son las $h12"
        val minutos = when (t.minute) {
            0 -> " en punto"
            15 -> " y cuarto"
            30 -> " y media"
            else -> " y ${t.minute}"
        }
        val parte = when (t.hour) {
            in 0..5 -> "de la madrugada"
            in 6..11 -> "de la mañana"
            in 12..19 -> "de la tarde"
            else -> "de la noche"
        }
        return "$inicio$minutos $parte."
    }

    fun fecha(d: LocalDate): String {
        val dia = d.dayOfWeek.getDisplayName(TextStyle.FULL, ES_CL)
        val mes = d.month.getDisplayName(TextStyle.FULL, ES_CL)
        return "Hoy es $dia ${d.dayOfMonth} de $mes de ${d.year}."
    }

    fun climaAhora(lugar: String, temperatura: Double, codigo: Int): String =
        "En $lugar hay ${temperatura.roundToInt()} grados y ${Wmo.describir(codigo)}."

    fun climaManana(lugar: String, minima: Double, maxima: Double, probLluvia: Int?, codigo: Int): String {
        val lluvia = when {
            probLluvia == null -> ""
            probLluvia < 10 -> ", sin lluvia"
            else -> ", con $probLluvia por ciento de probabilidad de lluvia"
        }
        return "Mañana en $lugar: entre ${minima.roundToInt()} y ${maxima.roundToInt()} grados, " +
            "${Wmo.describir(codigo)}$lluvia."
    }

    fun dolar(valor: Double): String = "El dólar está a ${pesos(valor)} pesos."

    fun uf(valor: Double): String = "La UF está a ${pesos(valor)} pesos."

    private fun pesos(valor: Double): String =
        NumberFormat.getIntegerInstance(ES_CL).format(valor.roundToInt())
}

/** Códigos de tiempo WMO que entrega Open-Meteo, en palabras. */
object Wmo {
    fun describir(codigo: Int): String = when (codigo) {
        0 -> "despejado"
        1 -> "mayormente despejado"
        2 -> "parcialmente nublado"
        3 -> "nublado"
        45, 48 -> "con neblina"
        51, 53, 55, 56, 57 -> "con llovizna"
        61, 63, 66, 80, 81 -> "con lluvia"
        65, 67, 82 -> "con lluvia fuerte"
        71, 73, 75, 77, 85, 86 -> "con nieve"
        95 -> "con tormenta"
        96, 99 -> "con tormenta y granizo"
        else -> "con tiempo variable"
    }
}
