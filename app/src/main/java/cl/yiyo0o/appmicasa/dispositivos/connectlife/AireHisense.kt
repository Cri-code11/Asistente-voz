package cl.yiyo0o.appmicasa.dispositivos.connectlife

import cl.yiyo0o.appmicasa.dispositivos.EstadoAire
import cl.yiyo0o.appmicasa.dispositivos.ModoAire

/**
 * Traducción entre nuestro modelo y las propiedades del aire Hisense en ConnectLife
 * (tipo de equipo "009"). Fuente: mapeos públicos de github.com/oyvindwe/connectlife-ha.
 */
object AireHisense {
    const val TIPO_AIRE = "009"

    const val ENCENDIDO = "t_power"
    const val TEMPERATURA = "t_temp"
    const val MODO = "t_work_mode"
    const val TEMP_AMBIENTE = "f_temp_in"

    fun codigoModo(modo: ModoAire): String = when (modo) {
        ModoAire.VENTILADOR -> "0"
        ModoAire.CALOR -> "1"
        ModoAire.FRIO -> "2"
        ModoAire.SECO -> "3"
        ModoAire.AUTOMATICO -> "4"
    }

    fun modoDeCodigo(codigo: String?): ModoAire? = when (codigo) {
        "0" -> ModoAire.VENTILADOR
        "1" -> ModoAire.CALOR
        "2" -> ModoAire.FRIO
        "3" -> ModoAire.SECO
        "4" -> ModoAire.AUTOMATICO
        else -> null
    }

    /** Arma el estado a partir del statusList; lo que falte se toma de [anterior]. */
    fun estadoDesde(estados: Map<String, String>, anterior: EstadoAire = EstadoAire()): EstadoAire {
        val temperatura = estados[TEMPERATURA]?.toIntOrNull()
            // En modo seco algunos equipos informan 0: se mantiene la anterior.
            ?.takeIf { it in EstadoAire.TEMP_MIN..EstadoAire.TEMP_MAX }
        return anterior.copy(
            encendido = estados[ENCENDIDO]?.let { it == "1" } ?: anterior.encendido,
            temperatura = temperatura ?: anterior.temperatura,
            modo = modoDeCodigo(estados[MODO]) ?: anterior.modo,
        )
    }
}
