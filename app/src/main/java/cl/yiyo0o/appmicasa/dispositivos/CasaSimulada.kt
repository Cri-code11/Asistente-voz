package cl.yiyo0o.appmicasa.dispositivos

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Casa de prueba: los cambios solo se ven en pantalla. */
class CasaSimulada(
    inicial: EstadoCasa = EstadoCasa(
        luces = listOf(
            Luz(id = "living", pieza = "living"),
            Luz(id = "pieza", pieza = "pieza"),
            Luz(id = "cocina", pieza = "cocina"),
        ),
    ),
) : ControlCasa {

    private val _estado = MutableStateFlow(inicial)
    override val estado: StateFlow<EstadoCasa> = _estado.asStateFlow()

    override suspend fun encenderAire(encender: Boolean) {
        _estado.update { it.copy(aire = it.aire.copy(encendido = encender)) }
    }

    override suspend fun fijarTemperatura(grados: Int) {
        val limitada = grados.coerceIn(EstadoAire.TEMP_MIN, EstadoAire.TEMP_MAX)
        _estado.update { it.copy(aire = it.aire.copy(temperatura = limitada)) }
    }

    override suspend fun fijarModo(modo: ModoAire) {
        _estado.update { it.copy(aire = it.aire.copy(modo = modo)) }
    }

    override suspend fun encenderLuces(ids: List<String>, encender: Boolean) {
        _estado.update { casa ->
            casa.copy(luces = casa.luces.map { luz ->
                if (ids.isEmpty() || luz.id in ids) luz.copy(encendida = encender) else luz
            })
        }
    }

    override suspend fun fijarBrillo(ids: List<String>, brillo: Int) {
        val limitado = brillo.coerceIn(1, 100)
        _estado.update { casa ->
            casa.copy(luces = casa.luces.map { luz ->
                if (ids.isEmpty() || luz.id in ids) luz.copy(brillo = limitado, encendida = true) else luz
            })
        }
    }
}
