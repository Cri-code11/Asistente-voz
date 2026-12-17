package cl.yiyo0o.appmicasa.ia

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Falla al hablar con la IA. [mensaje] se puede mostrar en pantalla. */
class ErrorIA(val mensaje: String, causa: Throwable? = null) : Exception(mensaje, causa)

/**
 * Habla con la API de Gemini (plan gratuito de Google AI Studio) usando
 * generateContent: manda la conversación y las herramientas, y devuelve
 * el contenido que respondió el modelo (texto o pedidos de herramientas).
 */
class ClienteGemini(
    private val clave: String,
    private val modelo: String,
    private val enviar: suspend (url: String, cuerpo: String, clave: String) -> Pair<Int, String> = ::enviarHttp,
) {

    suspend fun generar(sistema: String, contenidos: JSONArray, herramientas: JSONArray): JSONObject {
        val cuerpo = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sistema))))
            .put("contents", contenidos)
            .put("tools", JSONArray().put(JSONObject().put("functionDeclarations", herramientas)))
            .put("generationConfig", JSONObject().put("maxOutputTokens", 800))
        val (codigo, respuesta) = try {
            enviar("$BASE/models/$modelo:generateContent", cuerpo.toString(), clave)
        } catch (e: IOException) {
            throw ErrorIA("No pude conectarme a la IA.", e)
        }
        when {
            codigo == 429 -> throw ErrorIA("Se acabó el cupo gratis de la IA por ahora.")
            codigo == 400 || codigo == 401 || codigo == 403 ->
                throw ErrorIA("La IA rechazó la clave o la consulta (código $codigo). Revisa gemini.clave.")
            codigo == 404 -> throw ErrorIA("El modelo \"$modelo\" no existe. Revisa gemini.modelo.")
            codigo !in 200..299 -> throw ErrorIA("La IA respondió con error $codigo.")
        }
        return try {
            val candidatos = JSONObject(respuesta).optJSONArray("candidates")
            candidatos?.optJSONObject(0)?.optJSONObject("content")
                ?: throw ErrorIA("La IA no respondió nada.")
        } catch (e: JSONException) {
            throw ErrorIA("La IA respondió algo que no entendí.", e)
        }
    }

    companion object {
        const val BASE = "https://generativelanguage.googleapis.com/v1beta"
        const val MODELO_POR_DEFECTO = "gemini-3.5-flash-lite"

        private suspend fun enviarHttp(url: String, cuerpo: String, clave: String): Pair<Int, String> =
            withContext(Dispatchers.IO) {
                val conexion = URL(url).openConnection() as HttpURLConnection
                try {
                    conexion.requestMethod = "POST"
                    conexion.connectTimeout = 10_000
                    conexion.readTimeout = 25_000
                    conexion.doOutput = true
                    conexion.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    conexion.setRequestProperty("x-goog-api-key", clave)
                    conexion.outputStream.use { it.write(cuerpo.toByteArray(Charsets.UTF_8)) }
                    val codigo = conexion.responseCode
                    val flujo = if (codigo in 200..299) conexion.inputStream else conexion.errorStream
                    codigo to (flujo?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: "")
                } finally {
                    conexion.disconnect()
                }
            }
    }
}
