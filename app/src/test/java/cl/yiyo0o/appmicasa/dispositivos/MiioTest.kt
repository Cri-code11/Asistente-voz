package cl.yiyo0o.appmicasa.dispositivos

import cl.yiyo0o.appmicasa.dispositivos.xiaomi.Miio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MiioTest {
    private val miio = Miio("00112233445566778899aabbccddeeff")
    private val json = """{"id":1,"method":"get_prop","params":["power"]}"""

    @Test
    fun paqueteIgualAlDeReferencia() {
        // Calculado con la implementación de referencia en Python (python-miio).
        val esperado = "213100500000000001020304000000101cfe61663a5d5623dc5c829758511318" +
            "a5516ec6151955dc2bb2d43e7c84c1833ad6abd2560c09de4318b095b7713e23" +
            "0bbed4ee40764c0304f323716693cc0a"
        val paquete = miio.paquete(json, 0x01020304, 0x10)
        assertEquals(esperado, paquete.joinToString("") { "%02x".format(it) })
    }

    @Test
    fun leeLoQueEscribe() {
        val paquete = miio.paquete(json, 7, 99)
        assertEquals(json, miio.leer(paquete))
        val cabecera = Miio.Cabecera.de(paquete)!!
        assertEquals(7, cabecera.idEquipo)
        assertEquals(99, cabecera.sello)
    }

    @Test
    fun holaNoTraeDatos() {
        assertNull(miio.leer(Miio.HOLA))
        assertEquals(32, Miio.Cabecera.de(Miio.HOLA)!!.largo)
    }

    @Test(expected = IllegalArgumentException::class)
    fun tokenInvalido() {
        Miio("no-es-un-token")
    }
}
