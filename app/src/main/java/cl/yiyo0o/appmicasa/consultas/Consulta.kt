package cl.yiyo0o.appmicasa.consultas

/** Preguntas de datos que la app sabe responder. */
enum class Consulta { HORA, FECHA, CLIMA_AHORA, CLIMA_MANANA, DOLAR, UF }

/** Lugar para el clima. */
data class Ubicacion(val nombre: String, val latitud: Double, val longitud: Double) {
    companion object {
        val SANTIAGO = Ubicacion("Santiago", -33.45, -70.66)
    }
}
