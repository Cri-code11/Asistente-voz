package cl.yiyo0o.appmicasa.dispositivos

/** Modos del aire acondicionado. */
enum class ModoAire(val nombre: String) {
    FRIO("frío"),
    CALOR("calor"),
    SECO("seco"),
    VENTILADOR("ventilador"),
    AUTOMATICO("automático"),
}

data class EstadoAire(
    val encendido: Boolean = false,
    val temperatura: Int = 24,
    val modo: ModoAire = ModoAire.FRIO,
) {
    companion object {
        const val TEMP_MIN = 16
        const val TEMP_MAX = 30
    }
}

data class Luz(
    val id: String,
    /** Nombre de la pieza tal como se dice: "living", "pieza", "cocina". */
    val pieza: String,
    val encendida: Boolean = false,
    /** Brillo de 1 a 100. */
    val brillo: Int = 100,
)

data class EstadoCasa(
    val aire: EstadoAire = EstadoAire(),
    val luces: List<Luz> = emptyList(),
)
