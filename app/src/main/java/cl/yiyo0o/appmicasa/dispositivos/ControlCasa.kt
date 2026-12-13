package cl.yiyo0o.appmicasa.dispositivos

import kotlinx.coroutines.flow.StateFlow

/**
 * Lo que la app puede hacer con los equipos de la casa.
 *
 * [CasaReal] maneja los equipos de verdad y [CasaSimulada] sirve para pruebas.
 */
interface ControlCasa {
    val estado: StateFlow<EstadoCasa>

    suspend fun encenderAire(encender: Boolean)
    suspend fun fijarTemperatura(grados: Int)
    suspend fun fijarModo(modo: ModoAire)

    /** [ids] vacío significa todas las luces. */
    suspend fun encenderLuces(ids: List<String>, encender: Boolean)
    suspend fun fijarBrillo(ids: List<String>, brillo: Int)
}
