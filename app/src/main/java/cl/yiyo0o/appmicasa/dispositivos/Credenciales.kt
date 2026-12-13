package cl.yiyo0o.appmicasa.dispositivos

/**
 * Datos para conectarse a los equipos reales. Vienen de local.properties
 * (que no se sube a GitHub) a través de BuildConfig.
 */
data class Credenciales(
    val correoConnectLife: String = "",
    val claveConnectLife: String = "",
    val ipLuz: String = "",
    val tokenLuz: String = "",
) {
    val tieneAire get() = correoConnectLife.isNotBlank() && claveConnectLife.isNotBlank()
    val tieneLuz get() = ipLuz.isNotBlank() && tokenLuz.trim().length == 32
}
