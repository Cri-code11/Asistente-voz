package cl.yiyo0o.appmicasa.dispositivos.xiaomi

import cl.yiyo0o.appmicasa.dispositivos.ErrorEquipo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

/** Estado leído de la ampolleta. */
data class EstadoLuzXiaomi(val encendida: Boolean, val brillo: Int?)

/**
 * Ampolleta Xiaomi (Mi Smart LED Bulb Essential) por la red local con miIO.
 *
 * Primero prueba los comandos clásicos de Yeelight (set_power, set_bright);
 * si la ampolleta no los conoce, usa MIoT (servicio 2: propiedad 1 = encendida,
 * propiedad 2 = brillo).
 */
class LuzXiaomi(private val ip: String, token: String) {
    private val miio = Miio(token)
    private val candado = Mutex()
    private var siguienteId = 1
    private var usarMiot: Boolean? = null

    suspend fun encender(encender: Boolean) {
        ordenar(
            clasico = "set_power" to JSONArray().put(if (encender) "on" else "off").put("smooth").put(500),
            miot = listOf(propiedad(1, encender)),
        )
    }

    suspend fun brillo(brillo: Int) {
        val valor = brillo.coerceIn(1, 100)
        ordenar(
            clasico = "set_bright" to JSONArray().put(valor).put("smooth").put(500),
            miot = listOf(propiedad(1, true), propiedad(2, valor)),
        )
        if (usarMiot == false) encender(true)
    }

    suspend fun leer(): EstadoLuzXiaomi {
        if (usarMiot != true) {
            val r = enviar("get_prop", JSONArray().put("power").put("bright"))
            val resultado = r.optJSONArray("result")
            if (resultado != null && !r.has("error")) {
                usarMiot = false
                return EstadoLuzXiaomi(resultado.optString(0) == "on", resultado.optString(1).toIntOrNull())
            }
        }
        val pedir = JSONArray()
            .put(JSONObject().put("did", "luz").put("siid", 2).put("piid", 1))
            .put(JSONObject().put("did", "luz").put("siid", 2).put("piid", 2))
        val r = enviar("get_properties", pedir)
        val lista = r.optJSONArray("result") ?: throw ErrorEquipo("La ampolleta no respondió su estado.")
        usarMiot = true
        return EstadoLuzXiaomi(
            encendida = lista.optJSONObject(0)?.optBoolean("value") ?: false,
            brillo = lista.optJSONObject(1)?.optInt("value"),
        )
    }

    private suspend fun ordenar(clasico: Pair<String, JSONArray>, miot: List<JSONObject>) {
        if (usarMiot != true) {
            val r = enviar(clasico.first, clasico.second)
            if (!r.has("error")) {
                usarMiot = false
                return
            }
        }
        val r = enviar("set_properties", JSONArray(miot))
        if (r.has("error")) throw ErrorEquipo("La ampolleta no aceptó la orden.")
        usarMiot = true
    }

    private fun propiedad(piid: Int, valor: Any) =
        JSONObject().put("did", "luz").put("siid", 2).put("piid", piid).put("value", valor)

    /** Envía un comando y devuelve la respuesta JSON. Reintenta una vez. */
    private suspend fun enviar(metodo: String, params: JSONArray): JSONObject = candado.withLock {
        withContext(Dispatchers.IO) {
            var ultimo: IOException? = null
            repeat(2) {
                try {
                    return@withContext intercambio(metodo, params)
                } catch (e: ErrorEquipo) {
                    throw e
                } catch (e: IOException) {
                    ultimo = e
                }
            }
            throw ErrorEquipo("No pude comunicarme con la ampolleta. ¿Está enchufada y en el Wi-Fi?", ultimo)
        }
    }

    private fun intercambio(metodo: String, params: JSONArray): JSONObject {
        DatagramSocket().use { socket ->
            socket.soTimeout = 2_000
            val destino = InetAddress.getByName(ip)
            val buffer = ByteArray(4096)

            // 1. "Hola" para conocer el id y el sello de tiempo de la ampolleta.
            socket.send(DatagramPacket(Miio.HOLA, Miio.HOLA.size, destino, Miio.PUERTO))
            val hola = DatagramPacket(buffer, buffer.size)
            socket.receive(hola)
            val cabecera = Miio.Cabecera.de(buffer.copyOf(hola.length))
                ?: throw IOException("Respuesta inválida de la ampolleta")

            // 2. El comando.
            val id = siguienteId++
            val json = JSONObject().put("id", id).put("method", metodo).put("params", params).toString()
            val paquete = miio.paquete(json, cabecera.idEquipo, cabecera.sello + 1)
            socket.send(DatagramPacket(paquete, paquete.size, destino, Miio.PUERTO))

            while (true) {
                val respuesta = DatagramPacket(buffer, buffer.size)
                try {
                    socket.receive(respuesta)
                } catch (e: SocketTimeoutException) {
                    throw IOException("La ampolleta no respondió", e)
                }
                val texto = try {
                    miio.leer(buffer.copyOf(respuesta.length))
                } catch (e: java.security.GeneralSecurityException) {
                    throw ErrorEquipo("El token de la ampolleta no es correcto.", e)
                } ?: continue
                val json = JSONObject(texto)
                if (json.optInt("id") == id) return json
            }
        }
    }
}
