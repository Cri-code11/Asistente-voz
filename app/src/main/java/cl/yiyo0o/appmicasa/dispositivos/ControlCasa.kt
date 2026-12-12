package cl.yiyo0o.appmicasa.dispositivos

import kotlinx.coroutines.flow.StateFlow

/**
 * Lo que la app puede hacer con los equipos de la casa.
 *
 * Hoy existe solo la versión simulada; en la etapa 5 habrá una para el aire
 * Hisense (ConnectLife) y otra para las ampolletas.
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
