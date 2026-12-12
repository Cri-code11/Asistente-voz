package cl.yiyo0o.appmicasa.consultas

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class RespuestasTest {

    @Test
    fun hora() {
        assertEquals("Son las 6 y cuarto de la tarde.", Respuestas.hora(LocalTime.of(18, 15)))
        assertEquals("Es la 1 en punto de la tarde.", Respuestas.hora(LocalTime.of(13, 0)))
        assertEquals("Son las 12 y 5 de la madrugada.", Respuestas.hora(LocalTime.of(0, 5)))
        assertEquals("Son las 9 y media de la mañana.", Respuestas.hora(LocalTime.of(9, 30)))
    }

    @Test
    fun fecha() {
        assertEquals("Hoy es sábado 12 de diciembre de 2026.", Respuestas.fecha(LocalDate.of(2026, 12, 12)))
    }

    @Test
    fun clima() {
        assertEquals("En Santiago hay 24 grados y despejado.", Respuestas.climaAhora("Santiago", 23.6, 0))
        assertEquals(
            "Mañana en Santiago: entre 12 y 29 grados, parcialmente nublado, con 30 por ciento de probabilidad de lluvia.",
            Respuestas.climaManana("Santiago", 12.2, 28.7, 30, 2),
        )
        assertEquals(
            "Mañana en Santiago: entre 12 y 29 grados, despejado, sin lluvia.",
            Respuestas.climaManana("Santiago", 12.2, 28.7, 0, 0),
        )
    }

    @Test
    fun indicadores() {
        assertEquals("El dólar está a 951 pesos.", Respuestas.dolar(950.6))
        assertEquals("La UF está a 39.512 pesos.", Respuestas.uf(39512.3))
    }
}
