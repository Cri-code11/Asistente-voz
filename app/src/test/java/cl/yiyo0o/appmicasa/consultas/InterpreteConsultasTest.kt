package cl.yiyo0o.appmicasa.consultas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InterpreteConsultasTest {

    private fun q(frase: String) = InterpreteConsultas.interpretar(frase)

    @Test
    fun hora() {
        assertEquals(Consulta.HORA, q("¿Qué hora es?"))
    }

    @Test
    fun fecha() {
        assertEquals(Consulta.FECHA, q("qué día es hoy"))
        assertEquals(Consulta.FECHA, q("dime la fecha"))
    }

    @Test
    fun climaAhora() {
        assertEquals(Consulta.CLIMA_AHORA, q("¿Cómo está el clima?"))
        assertEquals(Consulta.CLIMA_AHORA, q("qué temperatura hace afuera"))
        assertEquals(Consulta.CLIMA_AHORA, q("está lloviendo"))
        assertEquals(Consulta.CLIMA_AHORA, q("cómo está el tiempo en la mañana"))
    }

    @Test
    fun climaManana() {
        assertEquals(Consulta.CLIMA_MANANA, q("¿Va a llover mañana?"))
        assertEquals(Consulta.CLIMA_MANANA, q("cómo estará el clima mañana"))
    }

    @Test
    fun indicadores() {
        assertEquals(Consulta.DOLAR, q("a cuánto está el dólar"))
        assertEquals(Consulta.UF, q("valor de la UF"))
        assertEquals(Consulta.UF, q("cuánto vale la unidad de fomento"))
    }

    @Test
    fun noEsConsulta() {
        assertNull(q("cuéntame un chiste"))
        assertNull(q(""))
    }
}
