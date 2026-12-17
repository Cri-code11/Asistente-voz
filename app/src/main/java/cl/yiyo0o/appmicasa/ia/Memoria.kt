package cl.yiyo0o.appmicasa.ia

import java.io.File

/**
 * Lo que el asistente aprendió: gustos y datos que el usuario le contó
 * ("me gusta el aire a 23", "mi perro se llama Toby").
 *
 * Se guarda en un archivo de texto dentro del teléfono, un dato por línea,
 * y se le entrega a la IA en cada pregunta. No sale del teléfono salvo
 * como parte de la pregunta que se le hace a la IA.
 */
class Memoria(private val archivo: File) {

    @Synchronized
    fun datos(): List<String> =
        if (archivo.exists()) archivo.readLines(Charsets.UTF_8).map { it.trim() }.filter { it.isNotEmpty() }
        else emptyList()

    /** Guarda un dato nuevo. Si ya estaba, no lo repite. Devuelve false si venía vacío. */
    @Synchronized
    fun recordar(dato: String): Boolean {
        val limpio = dato.replace('\n', ' ').trim()
        if (limpio.isEmpty()) return false
        val actuales = datos().filterNot { it.equals(limpio, ignoreCase = true) }
        guardar((actuales + limpio).takeLast(MAXIMO))
        return true
    }

    /** Borra los datos que contengan [texto]. Devuelve cuántos borró. */
    @Synchronized
    fun olvidar(texto: String): Int {
        val buscado = texto.trim()
        if (buscado.isEmpty()) return 0
        val actuales = datos()
        val quedan = actuales.filterNot { it.contains(buscado, ignoreCase = true) }
        guardar(quedan)
        return actuales.size - quedan.size
    }

    @Synchronized
    fun olvidarTodo() = guardar(emptyList())

    private fun guardar(datos: List<String>) {
        archivo.parentFile?.mkdirs()
        archivo.writeText(datos.joinToString("\n"), Charsets.UTF_8)
    }

    companion object {
        /** Tope para que la pregunta a la IA no crezca sin fin; se olvidan los más antiguos. */
        const val MAXIMO = 60
    }
}
