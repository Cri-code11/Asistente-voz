package cl.yiyo0o.appmicasa.dispositivos.connectlife

import cl.yiyo0o.appmicasa.dispositivos.ErrorEquipo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.SecureRandom

/** Un equipo de la cuenta ConnectLife. */
data class EquipoConnectLife(
    val puid: String,
    val nombre: String,
    val tipo: String,
    val enLinea: Boolean,
    val estados: Map<String, String>,
)

/**
 * Cliente de la nube ConnectLife (no oficial). Inicia sesión con correo y contraseña:
 * Gigya -> JWT -> código OAuth -> token, y luego habla con el gateway hijuconn.
 * Basado en github.com/oyvindwe/connectlife.
 */
class ClienteConnectLife(
    private val correo: String,
    private val clave: String,
) {
    private val candado = Mutex()
    private var token: String? = null
    private var venceMs = 0L
    private var tokenRenovar: String? = null
    private val azar = SecureRandom()

    suspend fun equipos(): List<EquipoConnectLife> {
        val respuesta = gateway(URL_EQUIPOS, emptyMap(), get = true)
        val lista = respuesta.optJSONArray("deviceList")
            ?: throw ErrorEquipo("ConnectLife no devolvió la lista de equipos.")
        return (0 until lista.length()).map { i ->
            val equipo = lista.getJSONObject(i)
            val estados = equipo.optJSONObject("statusList")
            EquipoConnectLife(
                puid = equipo.getString("puid"),
                nombre = equipo.optString("deviceNickName"),
                tipo = equipo.optString("deviceTypeCode"),
                enLinea = equipo.optInt("offlineState", 1) == 1,
                estados = estados?.keys()?.asSequence()?.associateWith { estados.optString(it) } ?: emptyMap(),
            )
        }
    }

    suspend fun cambiar(puid: String, propiedades: Map<String, String>) {
        gateway(URL_CAMBIAR, linkedMapOf("puid" to puid, "properties" to LinkedHashMap(propiedades)), get = false)
    }

    // ---------- Gateway ----------

    private suspend fun gateway(
        url: String,
        datos: Map<String, Any>,
        get: Boolean,
        reintentar: Boolean = true,
    ): JSONObject {
        val campos = FirmaConnectLife.camposBase(tokenValido(), System.currentTimeMillis(), nonce())
        campos.putAll(datos)
        campos["sign"] = FirmaConnectLife.firmar(campos)

        val cuerpo = if (get) {
            pedir(url + "?" + formulario(campos.mapValues { it.value.toString() }), "GET")
        } else {
            pedir(url, "POST", Json.escribir(campos), "application/json")
        }
        val respuesta = cuerpo.optJSONObject("response")
            ?: throw ErrorEquipo("ConnectLife respondió algo que no entendí.")
        val resultado = respuesta.opt("resultCode")
        if (resultado == null || resultado.toString() == "0") return respuesta

        val codigo = respuesta.optInt("errorCode")
        if (reintentar && (codigo == TOKEN_INVALIDO || codigo == NONCE_REPETIDO)) {
            if (codigo == TOKEN_INVALIDO) candado.withLock { token = null; tokenRenovar = null }
            return gateway(url, datos, get, reintentar = false)
        }
        throw ErrorEquipo("ConnectLife rechazó la orden (código $codigo).")
    }

    // ---------- Sesión ----------

    private suspend fun tokenValido(): String = candado.withLock {
        val actual = token
        if (actual != null && System.currentTimeMillis() < venceMs) return@withLock actual
        val renovar = tokenRenovar
        if (renovar != null) {
            try {
                return@withLock guardarToken(
                    pedirFormulario(
                        URL_TOKEN,
                        mapOf(
                            "client_id" to CLIENTE_ID,
                            "client_secret" to CLIENTE_SECRETO,
                            "redirect_uri" to REDIRECCION,
                            "grant_type" to "refresh_token",
                            "refresh_token" to renovar,
                        ),
                    )
                )
            } catch (_: IOException) {
                // Si falla la renovación, se inicia sesión de nuevo.
            }
        }
        iniciarSesion()
    }

    private suspend fun iniciarSesion(): String {
        val sesion = pedirFormulario(
            URL_GIGYA_LOGIN,
            mapOf("loginID" to correo, "password" to clave, "APIKey" to GIGYA_API_KEY),
        )
        val errorGigya = sesion.optInt("errorCode", 0)
        if (errorGigya != 0) {
            throw ErrorEquipo(
                when (errorGigya) {
                    CUENTA_PENDIENTE -> "ConnectLife pide aceptar términos nuevos. Abre la app ConnectLife y acéptalos."
                    CLAVE_INCORRECTA -> "ConnectLife no aceptó el correo o la contraseña."
                    else -> "No pude iniciar sesión en ConnectLife (código $errorGigya)."
                }
            )
        }
        val uid = sesion.getString("UID")
        val cookie = sesion.getJSONObject("sessionInfo").getString("cookieValue")

        val jwt = pedirFormulario(URL_GIGYA_JWT, mapOf("APIKey" to GIGYA_API_KEY, "login_token" to cookie))
            .getString("id_token")

        val autorizacion = pedir(
            URL_AUTORIZAR, "POST",
            Json.escribir(
                linkedMapOf(
                    "client_id" to CLIENTE_ID,
                    "redirect_uri" to REDIRECCION,
                    "idToken" to jwt,
                    "response_type" to "code",
                    "thirdType" to "CDC",
                    "thirdClientId" to uid,
                )
            ),
            "application/json",
        )
        val codigo = autorizacion.optString("code").ifEmpty {
            throw ErrorEquipo("ConnectLife no autorizó la sesión.")
        }
        return guardarToken(
            pedirFormulario(
                URL_TOKEN,
                mapOf(
                    "client_id" to CLIENTE_ID,
                    "client_secret" to CLIENTE_SECRETO,
                    "redirect_uri" to REDIRECCION,
                    "grant_type" to "authorization_code",
                    "code" to codigo,
                ),
            )
        )
    }

    private fun guardarToken(json: JSONObject): String {
        val nuevo = json.getString("access_token")
        token = nuevo
        // Se renueva 90 segundos antes de que venza.
        venceMs = System.currentTimeMillis() + (json.getLong("expires_in") - 90) * 1000
        tokenRenovar = json.optString("refresh_token").ifEmpty { tokenRenovar }
        return nuevo
    }

    // ---------- HTTP ----------

    private suspend fun pedirFormulario(url: String, campos: Map<String, String>): JSONObject =
        pedir(url, "POST", formulario(campos), "application/x-www-form-urlencoded")

    private suspend fun pedir(
        url: String,
        metodo: String,
        cuerpo: String? = null,
        tipo: String? = null,
    ): JSONObject = withContext(Dispatchers.IO) {
        try {
            val conexion = URL(url).openConnection() as HttpURLConnection
            try {
                conexion.requestMethod = metodo
                conexion.connectTimeout = 10_000
                conexion.readTimeout = 15_000
                conexion.setRequestProperty("Accept", "application/json")
                conexion.setRequestProperty("User-Agent", "AppMiCasa")
                if (cuerpo != null) {
                    conexion.doOutput = true
                    conexion.setRequestProperty("Content-Type", "$tipo; charset=utf-8")
                    conexion.outputStream.use { it.write(cuerpo.toByteArray()) }
                }
                val estado = conexion.responseCode
                val texto = (if (estado in 200..299) conexion.inputStream else conexion.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (estado !in 200..299) throw ErrorEquipo("ConnectLife respondió con error $estado.")
                JSONObject(texto)
            } finally {
                conexion.disconnect()
            }
        } catch (e: ErrorEquipo) {
            throw e
        } catch (e: JSONException) {
            throw ErrorEquipo("ConnectLife respondió algo que no entendí.", e)
        } catch (e: IOException) {
            throw ErrorEquipo("No pude conectarme con ConnectLife.", e)
        }
    }

    private fun formulario(campos: Map<String, String>): String =
        campos.entries.joinToString("&") { (k, v) ->
            URLEncoder.encode(k, "UTF-8") + "=" + URLEncoder.encode(v, "UTF-8")
        }

    private fun nonce(): String = ByteArray(16).also(azar::nextBytes).joinToString("") { "%02x".format(it) }

    private companion object {
        const val GIGYA_API_KEY = "4_yhTWQmHFpZkQZDSV1uV-_A"
        const val URL_GIGYA_LOGIN = "https://accounts.eu1.gigya.com/accounts.login"
        const val URL_GIGYA_JWT = "https://accounts.eu1.gigya.com/accounts.getJWT"
        const val URL_AUTORIZAR = "https://oauth.hijuconn.com/oauth/authorize"
        const val URL_TOKEN = "https://oauth.hijuconn.com/oauth/token"
        const val CLIENTE_ID = "5065059336212"
        const val CLIENTE_SECRETO = "07swfKgvJhC3ydOUS9YV_SwVz0i4LKqlOLGNUukYHVMsJRF1b-iWeUGcNlXyYCeK"
        const val REDIRECCION = "https://api.connectlife.io/swagger/oauth2-redirect.html"

        const val GATEWAY = "https://clife-eu-gateway.hijuconn.com"
        const val URL_EQUIPOS = "$GATEWAY/clife-svc/pu/get_device_status_list"
        const val URL_CAMBIAR = "$GATEWAY/device/pu/property/set"

        const val TOKEN_INVALIDO = 100026
        const val NONCE_REPETIDO = 101005
        const val CUENTA_PENDIENTE = 206001
        const val CLAVE_INCORRECTA = 403042
    }
}
