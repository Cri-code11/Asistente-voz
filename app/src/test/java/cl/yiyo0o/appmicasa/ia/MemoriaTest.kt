package cl.yiyo0o.appmicasa.ia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

class MemoriaTest {

    private val archivo = File.createTempFile("memoria", ".txt").apply { delete(); deleteOnExit() }
    private val memoria = Memoria(archivo)

    @Test
    fun guardaSinRepetirYSobreviveAlReiniciar() {
        memoria.recordar("Le gusta el aire a 23 grados.")
        memoria.recordar("le gusta el aire a 23 grados.")
        memoria.recordar("Su perro se llama Toby.")
        assertEquals(
            listOf("le gusta el aire a 23 grados.", "Su perro se llama Toby."),
            Memoria(archivo).datos(),
        )
    }

    @Test
    fun olvidaPorTexto() {
        memoria.recordar("Le gusta el aire a 23 grados.")
        memoria.recordar("Su perro se llama Toby.")
        assertEquals(1, memoria.olvidar("perro"))
        assertEquals(listOf("Le gusta el aire a 23 grados."), memoria.datos())
    }

    @Test
    fun ignoraVaciosYRespetaElMaximo() {
        assertFalse(memoria.recordar("   "))
        repeat(Memoria.MAXIMO + 5) { memoria.recordar("dato $it") }
        val datos = memoria.datos()
        assertEquals(Memoria.MAXIMO, datos.size)
        assertEquals("dato 5", datos.first())
    }
}
