package cl.yiyo0o.appmicasa.consultas

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Consulta datos públicos sin clave:
 * - Clima: Open-Meteo (https://open-meteo.com), uso no comercial.
 * - Dólar y UF: mindicador.cl.
 */
class DatosInternet(private val ubicacion: Ubicacion = Ubicacion.SANTIAGO) {

    suspend fun climaAhora(): String {
        val json = pedir(
            "https://api.open-meteo.com/v1/forecast?latitude=${ubicacion.latitud}" +
                "&longitude=${ubicacion.longitud}&current=temperature_2m,weather_code&timezone=auto"
        )
        val actual = json.getJSONObject("current")
        return Respuestas.climaAhora(
            ubicacion.nombre,
            actual.getDouble("temperature_2m"),
            actual.getInt("weather_code"),
        )
    }

    suspend fun climaManana(): String {
        val json = pedir(
            "https://api.open-meteo.com/v1/forecast?latitude=${ubicacion.latitud}" +
                "&longitude=${ubicacion.longitud}" +
                "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code" +
                "&forecast_days=2&timezone=auto"
        )
        val diario = json.getJSONObject("daily")
        val lluvia = diario.optJSONArray("precipitation_probability_max")
        return Respuestas.climaManana(
            ubicacion.nombre,
            diario.getJSONArray("temperature_2m_min").getDouble(1),
            diario.getJSONArray("temperature_2m_max").getDouble(1),
            lluvia?.takeUnless { it.isNull(1) }?.getInt(1),
            diario.getJSONArray("weather_code").getInt(1),
        )
    }

    suspend fun dolar(): String =
        Respuestas.dolar(pedir(MINDICADOR).getJSONObject("dolar").getDouble("valor"))

    suspend fun uf(): String =
        Respuestas.uf(pedir(MINDICADOR).getJSONObject("uf").getDouble("valor"))

    private suspend fun pedir(url: String): JSONObject = withContext(Dispatchers.IO) {
        val conexion = URL(url).openConnection() as HttpURLConnection
        try {
            conexion.connectTimeout = 8_000
            conexion.readTimeout = 8_000
            conexion.setRequestProperty("Accept", "application/json")
            if (conexion.responseCode !in 200..299) {
                throw IOException("HTTP ${conexion.responseCode} en $url")
            }
            JSONObject(conexion.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conexion.disconnect()
        }
    }

    private companion object {
        const val MINDICADOR = "https://mindicador.cl/api"
    }
}
