package cl.yiyo0o.appmicasa.comandos

import cl.yiyo0o.appmicasa.dispositivos.CasaSimulada
import cl.yiyo0o.appmicasa.dispositivos.EstadoAire
import cl.yiyo0o.appmicasa.dispositivos.EstadoCasa
import cl.yiyo0o.appmicasa.dispositivos.Luz
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EjecutorTest {

    private val casa = CasaSimulada(
        EstadoCasa(
            aire = EstadoAire(encendido = true, temperatura = 24),
            luces = listOf(Luz("living", "living"), Luz("pieza", "pieza")),
        )
    )
    private val ejecutor = Ejecutor(casa)

    @Test
    fun bajaDosGradosDesde24() = runBlocking {
        val r = ejecutor.ejecutar(listOf(Comando.TemperaturaRelativa(-2)))
        assertEquals(22, casa.estado.value.aire.temperatura)
        assertEquals("Aire en 22 grados.", r)
    }

    @Test
    fun respetaElMinimo() = runBlocking {
        val r = ejecutor.ejecutar(listOf(Comando.TemperaturaExacta(10)))
        assertEquals(EstadoAire.TEMP_MIN, casa.estado.value.aire.temperatura)
        assertTrue(r.contains("mínimo"))
    }

    @Test
    fun prendeLuzDelLiving() = runBlocking {
        val r = ejecutor.ejecutar(listOf(Comando.EncenderLuces(true, listOf("living"), false)))
        assertTrue(casa.estado.value.luces.first { it.id == "living" }.encendida)
        assertFalse(casa.estado.value.luces.first { it.id == "pieza" }.encendida)
        assertEquals("Prendí la luz del living.", r)
    }

    @Test
    fun preguntaCualLuzSiHayVarias() = runBlocking {
        val r = ejecutor.ejecutar(listOf(Comando.EncenderLuces(true, emptyList(), false)))
        assertEquals("¿Cuál luz? La del living o la de la pieza.", r)
        assertTrue(casa.estado.value.luces.none { it.encendida })
    }

    @Test
    fun unaSolaLuzNoPreguntaCual() = runBlocking {
        val casaUnaLuz = CasaSimulada()
        val r = Ejecutor(casaUnaLuz).ejecutar(listOf(Comando.EncenderLuces(true, emptyList(), false)))
        assertTrue(casaUnaLuz.estado.value.luces.single().encendida)
        assertEquals("Prendí la luz.", r)
    }

    @Test
    fun apagaTodas() = runBlocking {
        ejecutor.ejecutar(listOf(Comando.EncenderLuces(true, emptyList(), true)))
        val r = ejecutor.ejecutar(listOf(Comando.EncenderLuces(false, emptyList(), true)))
        assertTrue(casa.estado.value.luces.none { it.encendida })
        assertEquals("Apagué todas las luces.", r)
    }
}
