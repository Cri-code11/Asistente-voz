package cl.yiyo0o.appmicasa.dispositivos

import cl.yiyo0o.appmicasa.dispositivos.connectlife.AireHisense
import cl.yiyo0o.appmicasa.dispositivos.connectlife.ClienteConnectLife
import cl.yiyo0o.appmicasa.dispositivos.xiaomi.LuzXiaomi
import kotlinx.coroutines.flow.StateFlow

/**
 * La casa de verdad: el aire Hisense por ConnectLife y la ampolleta de la pieza
 * por la red local. Si falta la configuración de un equipo, ese equipo sigue
 * simulado para que la app funcione igual.
 */
class CasaReal(credenciales: Credenciales) : ControlCasa {

    private val simulada = CasaSimulada()
    override val estado: StateFlow<EstadoCasa> = simulada.estado

    private val connectLife = if (credenciales.tieneAire) {
        ClienteConnectLife(credenciales.correoConnectLife, credenciales.claveConnectLife)
    } else null

    private val luz = if (credenciales.tieneLuz) {
        LuzXiaomi(credenciales.ipLuz.trim(), credenciales.tokenLuz.trim())
    } else null

    private var puidAire: String? = null

    val aireReal get() = connectLife != null
    val luzReal get() = luz != null

    /** Lee el estado actual de los equipos. Lanza [ErrorEquipo] si alguno falla. */
    suspend fun sincronizar() {
        var error: ErrorEquipo? = null
        if (connectLife != null) {
            try {
                leerAire()
            } catch (e: ErrorEquipo) {
                error = e
            }
        }
        if (luz != null) {
            try {
                val leido = luz.leer()
                simulada.encenderLuces(emptyList(), leido.encendida)
                leido.brillo?.let { brillo ->
                    if (leido.encendida) simulada.fijarBrillo(emptyList(), brillo)
                }
            } catch (e: ErrorEquipo) {
                error = error ?: e
            }
        }
        error?.let { throw it }
    }

    override suspend fun encenderAire(encender: Boolean) {
        cambiarAire(AireHisense.ENCENDIDO to if (encender) "1" else "0")
        simulada.encenderAire(encender)
    }

    override suspend fun fijarTemperatura(grados: Int) {
        val limitada = grados.coerceIn(EstadoAire.TEMP_MIN, EstadoAire.TEMP_MAX)
        cambiarAire(AireHisense.TEMPERATURA to limitada.toString())
        simulada.fijarTemperatura(limitada)
    }

    override suspend fun fijarModo(modo: ModoAire) {
        cambiarAire(AireHisense.MODO to AireHisense.codigoModo(modo))
        simulada.fijarModo(modo)
    }

    override suspend fun encenderLuces(ids: List<String>, encender: Boolean) {
        luz?.encender(encender)
        simulada.encenderLuces(ids, encender)
    }

    override suspend fun fijarBrillo(ids: List<String>, brillo: Int) {
        luz?.brillo(brillo)
        simulada.fijarBrillo(ids, brillo)
    }

    private suspend fun cambiarAire(propiedad: Pair<String, String>) {
        val cliente = connectLife ?: return
        val puid = puidAire ?: leerAire()
        cliente.cambiar(puid, mapOf(propiedad))
    }

    /** Busca el aire en la cuenta, copia su estado y devuelve su puid. */
    private suspend fun leerAire(): String {
        val cliente = connectLife ?: throw ErrorEquipo("El aire no está configurado.")
        val aire = cliente.equipos().firstOrNull { it.tipo == AireHisense.TIPO_AIRE }
            ?: throw ErrorEquipo("No encontré el aire en tu cuenta de ConnectLife.")
        if (!aire.enLinea) throw ErrorEquipo("El aire aparece desconectado del Wi-Fi.")
        puidAire = aire.puid
        val nuevo = AireHisense.estadoDesde(aire.estados, simulada.estado.value.aire)
        simulada.encenderAire(nuevo.encendido)
        simulada.fijarTemperatura(nuevo.temperatura)
        simulada.fijarModo(nuevo.modo)
        return aire.puid
    }
}
