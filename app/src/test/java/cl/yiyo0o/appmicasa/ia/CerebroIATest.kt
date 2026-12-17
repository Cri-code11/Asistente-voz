package cl.yiyo0o.appmicasa.ia

import cl.yiyo0o.appmicasa.consultas.Consulta
import cl.yiyo0o.appmicasa.dispositivos.CasaSimulada
import cl.yiyo0o.appmicasa.dispositivos.ModoAire
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.time.LocalDateTime

class CerebroIATest {

    private val casa = CasaSimulada()
    private val memoria = Memoria(File.createTempFile("memoria", ".txt").apply { deleteOnExit() })
    private val herramientas = Herramientas(casa, memoria) { consulta ->
        if (consulta == Consulta.DOLAR) "El dólar está a 950 pesos." else "?"
    }

    /** Respuestas preparadas de Gemini, en orden; guarda lo que se le mandó. */
    private val respuestas = ArrayDeque<String>()
    private val enviados = mutableListOf<JSONObject>()
    private val gemini = ClienteGemini("clave", "modelo") { url, cuerpo, clave ->
        assertTrue(url.endsWith("/models/modelo:generateContent"))
        assertEquals("clave", clave)
        enviados += JSONObject(cuerpo)
        200 to respuestas.removeFirst()
    }
    private val cerebro = CerebroIA(gemini, herramientas, memoria) { LocalDateTime.of(2026, 12, 17, 20, 0) }

    private fun llamada(nombre: String, args: String, id: String? = null): String {
        val idJson = if (id != null) ""","id":"$id"""" else ""
        return """{"candidates":[{"content":{"role":"model","parts":[
            {"functionCall":{"name":"$nombre","args":$args$idJson},"thoughtSignature":"firma"}]}}]}"""
    }

    private fun texto(t: String) = """{"candidates":[{"content":{"role":"model","parts":[{"text":"$t"}]}}]}"""

    @Test
    fun prendeElAireConLaHerramientaYDevuelveElResultado() = runBlocking {
        respuestas += llamada("controlar_aire", """{"encendido":true,"temperatura":23,"modo":"frio"}""", id = "a1")
        respuestas += texto("Listo, **aire** a 23 en frío.")

        val dicho = cerebro.responder("ponme el aire como me gusta")

        assertEquals("Listo, aire a 23 en frío.", dicho)
        val aire = casa.estado.value.aire
        assertTrue(aire.encendido)
        assertEquals(23, aire.temperatura)
        assertEquals(ModoAire.FRIO, aire.modo)

        // La segunda pregunta lleva el pedido del modelo tal cual y el resultado con el mismo id.
        val contenidos = enviados[1].getJSONArray("contents")
        val delModelo = contenidos.getJSONObject(1).getJSONArray("parts").getJSONObject(0)
        assertEquals("firma", delModelo.getString("thoughtSignature"))
        val respuesta = contenidos.getJSONObject(2).getJSONArray("parts").getJSONObject(0).getJSONObject("functionResponse")
        assertEquals("controlar_aire", respuesta.getString("name"))
        assertEquals("a1", respuesta.getString("id"))
        assertTrue(respuesta.getJSONObject("response").getString("resultado").contains("23"))
    }

    @Test
    fun recuerdaGustosYLosIncluyeEnLasInstrucciones() = runBlocking {
        respuestas += llamada("recordar", """{"dato":"Le gusta el aire a 22 grados."}""")
        respuestas += texto("Anotado.")
        cerebro.responder("acuérdate que me gusta el aire a 22")

        assertEquals(listOf("Le gusta el aire a 22 grados."), memoria.datos())
        respuestas += texto("Hola.")
        cerebro.responder("hola")
        val sistema = enviados.last().getJSONObject("systemInstruction").getJSONArray("parts")
            .getJSONObject(0).getString("text")
        assertTrue(sistema.contains("- Le gusta el aire a 22 grados."))
    }

    @Test
    fun mantieneElContextoDeLaConversacion() = runBlocking {
        respuestas += texto("Son las ocho.")
        cerebro.responder("qué hora es")
        respuestas += texto("Ok.")
        cerebro.responder("gracias")
        val contenidos: JSONArray = enviados.last().getJSONArray("contents")
        assertEquals(3, contenidos.length())
        assertEquals("qué hora es", contenidos.getJSONObject(0).getJSONArray("parts").getJSONObject(0).getString("text"))
    }

    @Test
    fun consultaDatosReales() = runBlocking {
        respuestas += llamada("consultar_dato", """{"dato":"dolar"}""")
        respuestas += texto("El dólar está a 950 pesos.")
        assertEquals("El dólar está a 950 pesos.", cerebro.responder("a cuánto está el dólar"))
        val resultado = enviados[1].getJSONArray("contents").getJSONObject(2).getJSONArray("parts")
            .getJSONObject(0).getJSONObject("functionResponse").getJSONObject("response").getString("resultado")
        assertEquals("El dólar está a 950 pesos.", resultado)
    }

    @Test
    fun sinCupoLanzaErrorIA() = runBlocking {
        val sinCupo = ClienteGemini("clave", "modelo") { _, _, _ -> 429 to "{}" }
        try {
            CerebroIA(sinCupo, herramientas, memoria).responder("hola")
            fail("Debía lanzar ErrorIA")
        } catch (e: ErrorIA) {
            assertTrue(e.mensaje.contains("cupo"))
        }
    }

    @Test
    fun luzConPiezaDesconocidaUsaLaUnicaLuz() = runBlocking {
        respuestas += llamada("controlar_luz", """{"encendida":true,"pieza":"dormitorio"}""")
        respuestas += texto("Prendí la luz.")
        cerebro.responder("prende la luz del dormitorio")
        assertTrue(casa.estado.value.luces.single().encendida)
    }
}
