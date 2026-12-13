package cl.yiyo0o.appmicasa.voz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PalabraActivacionTest {

    @Test
    fun detectaEnResultadoYParcial() {
        assertTrue(PalabraActivacion.detectada("{\n  \"text\" : \"oye casa\"\n}"))
        assertTrue(PalabraActivacion.detectada("{\"partial\" : \"oye casa\"}"))
    }

    @Test
    fun ignoraOtrasCosas() {
        assertFalse(PalabraActivacion.detectada("{\"text\" : \"[unk]\"}"))
        assertFalse(PalabraActivacion.detectada("{\"partial\" : \"\"}"))
        assertFalse(PalabraActivacion.detectada(null))
        assertFalse(PalabraActivacion.detectada("{\"partial\" : \"oye\"}"))
    }

    @Test
    fun gramaticaEsJsonValido() {
        assertEquals("[\"oye casa\", \"[unk]\"]", PalabraActivacion.GRAMATICA)
    }

    @Test
    fun extraeTextoDeVosk() {
        assertEquals("prende la luz", TextoVosk.extraer("{\n  \"text\" : \"prende la luz\"\n}"))
        assertEquals("", TextoVosk.extraer("{\"text\" : \"\"}"))
        assertEquals(null, TextoVosk.extraer("{}"))
    }
}
