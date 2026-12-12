package cl.yiyo0o.appmicasa.comandos

import cl.yiyo0o.appmicasa.dispositivos.ModoAire
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InterpreteTest {

    private val interprete = Interprete { listOf("living", "pieza", "cocina") }

    private fun cmd(frase: String) = interprete.interpretar(frase)

    @Test
    fun normalizaTildesYNumeros() {
        assertEquals("pon el aire en 22 grados", Interprete.normalizar("¡Pon el aire en veintidós grados!"))
    }

    @Test
    fun prendeYApagaElAire() {
        assertEquals(listOf(Comando.EncenderAire(true)), cmd("prende el aire"))
        assertEquals(listOf(Comando.EncenderAire(false)), cmd("Apaga el clima"))
    }

    @Test
    fun temperaturaExacta() {
        assertTrue(Comando.TemperaturaExacta(22) in cmd("pon el aire en 22"))
        assertEquals(listOf(Comando.TemperaturaExacta(20)), cmd("temperatura a veinte grados"))
        assertEquals(listOf(Comando.TemperaturaExacta(19)), cmd("baja la temperatura a 19"))
    }

    @Test
    fun temperaturaRelativa() {
        assertEquals(listOf(Comando.TemperaturaRelativa(-2)), cmd("baja dos grados"))
        assertEquals(listOf(Comando.TemperaturaRelativa(1)), cmd("sube la temperatura"))
        assertEquals(listOf(Comando.TemperaturaRelativa(1)), cmd("súbele un grado al aire"))
    }

    @Test
    fun modo() {
        assertEquals(listOf(Comando.CambiarModo(ModoAire.FRIO)), cmd("modo frío"))
        assertTrue(Comando.CambiarModo(ModoAire.CALOR) in cmd("pon el aire en calor"))
    }

    @Test
    fun ordenCompuesta() {
        val r = cmd("prende el aire en frío a 23 grados")
        assertEquals(
            listOf(
                Comando.EncenderAire(true),
                Comando.CambiarModo(ModoAire.FRIO),
                Comando.TemperaturaExacta(23),
            ),
            r,
        )
    }

    @Test
    fun lucesPorPieza() {
        assertEquals(
            listOf(Comando.EncenderLuces(true, listOf("living"), false)),
            cmd("prende la luz del living"),
        )
        assertEquals(
            listOf(Comando.EncenderLuces(false, listOf("pieza", "cocina"), false)),
            cmd("apaga la luz de la pieza y la cocina"),
        )
    }

    @Test
    fun todasLasLuces() {
        assertEquals(listOf(Comando.EncenderLuces(false, emptyList(), true)), cmd("apaga todas las luces"))
        assertEquals(listOf(Comando.EncenderLuces(true, emptyList(), true)), cmd("prende las luces"))
    }

    @Test
    fun luzSinPiezaQuedaSinDefinir() {
        assertEquals(listOf(Comando.EncenderLuces(true, emptyList(), false)), cmd("prende la luz"))
    }

    @Test
    fun brillo() {
        assertEquals(
            listOf(Comando.BrilloLuces(50, listOf("living"), false)),
            cmd("pon la luz del living al 50 por ciento"),
        )
    }

    @Test
    fun fraseDesconocida() {
        assertTrue(cmd("qué hora es").isEmpty())
        assertTrue(cmd("hace mucho calor").isEmpty())
        assertTrue(cmd("").isEmpty())
    }
}
