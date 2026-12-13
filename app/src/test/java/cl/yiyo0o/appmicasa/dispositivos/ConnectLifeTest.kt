package cl.yiyo0o.appmicasa.dispositivos

import cl.yiyo0o.appmicasa.dispositivos.connectlife.AireHisense
import cl.yiyo0o.appmicasa.dispositivos.connectlife.FirmaConnectLife
import cl.yiyo0o.appmicasa.dispositivos.connectlife.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class ConnectLifeTest {

    @Test
    fun textoAFirmarOrdenaLasClavesYSerializaPropiedades() {
        val campos = linkedMapOf<String, Any>(
            "puid" to "abc",
            "accessToken" to "tok",
            "properties" to linkedMapOf("t_power" to "1"),
            "sign" to "se-ignora",
        )
        assertEquals(
            "accessToken=tok&properties={\"t_power\":\"1\"}&puid=abcD9519A4B756946F081B7BB5B5E8D1197",
            FirmaConnectLife.textoAFirmar(campos),
        )
    }

    @Test
    fun firmaEsRsaDe2048Bits() {
        val campos = FirmaConnectLife.camposBase("tok", 1_700_000_000_000, "0".repeat(32))
        val firma = Base64.getDecoder().decode(FirmaConnectLife.firmar(campos))
        assertEquals(256, firma.size)
    }

    @Test
    fun jsonRespetaOrdenYEscapa() {
        assertEquals(
            """{"b":"x\"y","a":{"t":"1"},"n":5}""",
            Json.escribir(linkedMapOf("b" to "x\"y", "a" to linkedMapOf("t" to "1"), "n" to 5)),
        )
    }

    @Test
    fun estadoDelAireDesdeConnectLife() {
        val estado = AireHisense.estadoDesde(mapOf("t_power" to "1", "t_temp" to "23", "t_work_mode" to "1"))
        assertTrue(estado.encendido)
        assertEquals(23, estado.temperatura)
        assertEquals(ModoAire.CALOR, estado.modo)
    }

    @Test
    fun modoSecoConTemperaturaCeroMantieneLaAnterior() {
        val anterior = EstadoAire(encendido = true, temperatura = 21, modo = ModoAire.FRIO)
        val estado = AireHisense.estadoDesde(mapOf("t_temp" to "0", "t_work_mode" to "3"), anterior)
        assertEquals(21, estado.temperatura)
        assertEquals(ModoAire.SECO, estado.modo)
    }

    @Test
    fun codigosDeModoIdaYVuelta() {
        for (modo in ModoAire.entries) {
            assertEquals(modo, AireHisense.modoDeCodigo(AireHisense.codigoModo(modo)))
        }
    }
}
