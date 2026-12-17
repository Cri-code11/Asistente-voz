package cl.yiyo0o.appmicasa.voz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PalabraActivacionTest {

    /** Arma un resultado final de Vosk como el que entrega con setWords(true). */
    private fun resultado(vararg palabras: Pair<String, Double>): String {
        val lista = palabras.mapIndexed { i, (p, c) ->
            "{\n      \"conf\" : $c,\n      \"end\" : ${i + 1}.0,\n      \"start\" : $i.5,\n      \"word\" : \"$p\"\n    }"
        }.joinToString(", ")
        val texto = palabras.joinToString(" ") { it.first }
        return "{\n  \"result\" : [$lista],\n  \"text\" : \"$texto\"\n}"
    }

    @Test
    fun detectaFraseClara() {
        assertTrue(PalabraActivacion.detectada(resultado("oye" to 1.0, "casa" to 1.0)))
        assertTrue(PalabraActivacion.detectada(resultado("[unk]" to 1.0, "oye" to 0.95, "casa" to 0.99)))
    }

    @Test
    fun ignoraParciales() {
        assertFalse(PalabraActivacion.detectada("{\"partial\" : \"oye casa\"}"))
    }

    @Test
    fun ignoraConfianzaBaja() {
        val dudoso = resultado("oye" to 0.6, "casa" to 0.95)
        assertFalse(PalabraActivacion.detectada(dudoso, Exigencia.ALTA))
        assertFalse(PalabraActivacion.detectada(resultado("oye" to 0.85, "casa" to 1.0), Exigencia.ALTA))
        assertTrue(PalabraActivacion.detectada(resultado("oye" to 0.85, "casa" to 1.0), Exigencia.NORMAL))
        assertFalse(PalabraActivacion.detectada(resultado("oye" to 0.95, "casa" to 1.0), Exigencia.MAXIMA))
    }

    @Test
    fun ignoraConversacionLarga() {
        val charla = resultado(
            "que" to 1.0, "[unk]" to 1.0, "oye" to 1.0, "casa" to 1.0, "la" to 1.0, "[unk]" to 1.0,
        )
        assertFalse(PalabraActivacion.detectada(charla, Exigencia.ALTA))
        assertFalse(PalabraActivacion.detectada(charla, Exigencia.NORMAL))
        val conRuido = resultado("[unk]" to 1.0, "oye" to 1.0, "casa" to 1.0, "[unk]" to 1.0, "ya" to 1.0)
        assertTrue(PalabraActivacion.detectada(conRuido, Exigencia.NORMAL))
        assertFalse(PalabraActivacion.detectada(conRuido, Exigencia.ALTA))
    }

    @Test
    fun exigePalabrasSeguidas() {
        assertFalse(PalabraActivacion.detectada(resultado("oye" to 1.0, "[unk]" to 1.0, "casa" to 1.0)))
        assertFalse(PalabraActivacion.detectada(resultado("casa" to 1.0, "oye" to 1.0)))
        assertFalse(PalabraActivacion.detectada(resultado("mi" to 1.0, "casa" to 1.0)))
    }

    @Test
    fun sinDetalleExigeTextoExacto() {
        assertTrue(PalabraActivacion.detectada("{\n  \"text\" : \"oye casa\"\n}"))
        assertFalse(PalabraActivacion.detectada("{\"text\" : \"[unk] oye casa la\"}"))
        assertFalse(PalabraActivacion.detectada("{\"text\" : \"[unk]\"}"))
        assertFalse(PalabraActivacion.detectada(null))
    }

    @Test
    fun gramaticaIncluyeFraseYDesconocido() {
        val g = PalabraActivacion.GRAMATICA
        assertTrue(g.startsWith("[\"oye casa\", "))
        assertTrue(g.endsWith("\"[unk]\"]"))
        assertTrue(g.contains("\"mi casa\""))
    }

    @Test
    fun exigenciaDesdeNombre() {
        assertEquals(Exigencia.MAXIMA, Exigencia.desdeNombre("MAXIMA"))
        assertEquals(Exigencia.PREDETERMINADA, Exigencia.desdeNombre(null))
        assertEquals(Exigencia.PREDETERMINADA, Exigencia.desdeNombre("otra"))
    }

    @Test
    fun extraeTextoDeVosk() {
        assertEquals("prende la luz", TextoVosk.extraer("{\n  \"text\" : \"prende la luz\"\n}"))
        assertEquals("", TextoVosk.extraer("{\"text\" : \"\"}"))
        assertEquals(null, TextoVosk.extraer("{}"))
    }
}
