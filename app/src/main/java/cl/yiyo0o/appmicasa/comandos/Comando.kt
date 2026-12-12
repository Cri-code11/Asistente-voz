package cl.yiyo0o.appmicasa.comandos

import cl.yiyo0o.appmicasa.dispositivos.ModoAire

/** Una acción concreta que el usuario pidió con la voz. */
sealed interface Comando {
    data class EncenderAire(val encender: Boolean) : Comando
    data class TemperaturaExacta(val grados: Int) : Comando
    /** Cambio relativo: +1 para "sube", -2 para "baja dos grados". */
    data class TemperaturaRelativa(val delta: Int) : Comando
    data class CambiarModo(val modo: ModoAire) : Comando

    /**
     * Encender o apagar luces. [piezas] vacío con [todas] en false significa
     * que el usuario no dijo cuál.
     */
    data class EncenderLuces(
        val encender: Boolean,
        val piezas: List<String>,
        val todas: Boolean,
    ) : Comando

    data class BrilloLuces(
        val brillo: Int,
        val piezas: List<String>,
        val todas: Boolean,
    ) : Comando
}
