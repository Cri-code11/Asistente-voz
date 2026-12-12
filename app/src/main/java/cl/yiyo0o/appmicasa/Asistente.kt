package cl.yiyo0o.appmicasa

import android.content.Context
import cl.yiyo0o.appmicasa.comandos.Ejecutor
import cl.yiyo0o.appmicasa.comandos.Interprete
import cl.yiyo0o.appmicasa.consultas.Consulta
import cl.yiyo0o.appmicasa.consultas.DatosInternet
import cl.yiyo0o.appmicasa.consultas.InterpreteConsultas
import cl.yiyo0o.appmicasa.consultas.Respuestas
import cl.yiyo0o.appmicasa.dispositivos.CasaSimulada
import cl.yiyo0o.appmicasa.dispositivos.ControlCasa
import cl.yiyo0o.appmicasa.dispositivos.EstadoCasa
import cl.yiyo0o.appmicasa.dispositivos.ModoAire
import cl.yiyo0o.appmicasa.voz.Hablante
import cl.yiyo0o.appmicasa.voz.ReconocedorVoz
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime

enum class EstadoAsistente { EN_ESPERA, ESCUCHANDO, PENSANDO, HABLANDO }

/** Estado de la escucha siempre activa (palabra de activación). */
sealed interface EstadoEscucha {
    data object Desactivada : EstadoEscucha
    data class Preparando(val progreso: Int?) : EstadoEscucha
    data object Activa : EstadoEscucha
    data class Error(val mensaje: String) : EstadoEscucha
}

data class Mensaje(val deUsuario: Boolean, val texto: String)

data class UiAsistente(
    val estado: EstadoAsistente = EstadoAsistente.EN_ESPERA,
    val textoParcial: String = "",
    val mensajes: List<Mensaje> = emptyList(),
    val error: String? = null,
    val escucha: EstadoEscucha = EstadoEscucha.Desactivada,
)

/**
 * El asistente vive mientras viva la app: lo usan la pantalla y el servicio de escucha.
 *
 * Escucha una frase y responde en voz alta: primero intenta una orden para el aire
 * o la luz; si no lo es, una consulta de datos (hora, fecha, clima, dólar, UF).
 * El aire y la luz todavía son simulados.
 */
class Asistente(context: Context) {

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val reconocedor = ReconocedorVoz(context)
    private val hablante = Hablante(context).apply {
        alTerminarDeHablar = {
            _ui.update {
                if (it.estado == EstadoAsistente.HABLANDO) it.copy(estado = EstadoAsistente.EN_ESPERA) else it
            }
        }
    }

    private val _ui = MutableStateFlow(UiAsistente())
    val ui: StateFlow<UiAsistente> = _ui.asStateFlow()

    private val casa: ControlCasa = CasaSimulada()
    val estadoCasa: StateFlow<EstadoCasa> = casa.estado
    private val interprete = Interprete { casa.estado.value.luces.map { it.pieza } }
    private val ejecutor = Ejecutor(casa)
    private val datos = DatosInternet()

    fun alternarEscucha() {
        when (_ui.value.estado) {
            EstadoAsistente.ESCUCHANDO -> detenerEscucha()
            else -> escucharOrden()
        }
    }

    /** Escucha una orden completa con el reconocedor de Google. */
    fun escucharOrden() {
        alcance.launch {
            if (!reconocedor.disponible) {
                _ui.update { it.copy(error = "Este equipo no tiene un reconocedor de voz disponible.") }
                return@launch
            }
            hablante.callar()
            _ui.update { it.copy(estado = EstadoAsistente.ESCUCHANDO, textoParcial = "", error = null) }
            reconocedor.escuchar(object : ReconocedorVoz.Oyente {
                override fun alEmpezar() = Unit

                override fun alResultadoParcial(texto: String) {
                    _ui.update { it.copy(textoParcial = texto) }
                }

                override fun alResultado(texto: String) {
                    responder(texto)
                }

                override fun alError(mensaje: String) {
                    _ui.update { it.copy(error = mensaje) }
                }

                override fun alTerminar() {
                    _ui.update {
                        if (it.estado == EstadoAsistente.ESCUCHANDO) {
                            it.copy(estado = EstadoAsistente.EN_ESPERA, textoParcial = "")
                        } else {
                            it.copy(textoParcial = "")
                        }
                    }
                }
            })
        }
    }

    private fun detenerEscucha() {
        reconocedor.detener()
        _ui.update { it.copy(estado = EstadoAsistente.EN_ESPERA, textoParcial = "") }
    }

    /** Lo usa el servicio de escucha para mostrar su estado en pantalla. */
    fun actualizarEscucha(estado: EstadoEscucha) {
        _ui.update { it.copy(escucha = estado) }
    }

    private fun responder(textoUsuario: String) {
        _ui.update {
            it.copy(estado = EstadoAsistente.PENSANDO, mensajes = it.mensajes + Mensaje(true, textoUsuario))
        }
        alcance.launch {
            val comandos = interprete.interpretar(textoUsuario)
            val respuesta = if (comandos.isNotEmpty()) {
                ejecutor.ejecutar(comandos)
            } else {
                val consulta = InterpreteConsultas.interpretar(textoUsuario)
                if (consulta != null) responderConsulta(consulta) else NO_ENTENDI
            }
            _ui.update {
                it.copy(
                    estado = EstadoAsistente.HABLANDO,
                    mensajes = it.mensajes + Mensaje(false, respuesta),
                )
            }
            hablante.decir(respuesta)
        }
    }

    private suspend fun responderConsulta(consulta: Consulta): String = try {
        when (consulta) {
            Consulta.HORA -> Respuestas.hora(LocalTime.now())
            Consulta.FECHA -> Respuestas.fecha(LocalDate.now())
            Consulta.CLIMA_AHORA -> datos.climaAhora()
            Consulta.CLIMA_MANANA -> datos.climaManana()
            Consulta.DOLAR -> datos.dolar()
            Consulta.UF -> datos.uf()
        }
    } catch (e: IOException) {
        "No pude conectarme a internet para responder eso."
    } catch (e: org.json.JSONException) {
        "El servicio respondió algo que no entendí. Intenta más tarde."
    }

    // ---------- Control manual desde el panel ----------

    fun alternarAire() {
        alcance.launch { casa.encenderAire(!casa.estado.value.aire.encendido) }
    }

    fun cambiarTemperatura(delta: Int) {
        alcance.launch { casa.fijarTemperatura(casa.estado.value.aire.temperatura + delta) }
    }

    fun siguienteModo() {
        alcance.launch {
            val modos = ModoAire.entries
            val actual = casa.estado.value.aire.modo
            casa.fijarModo(modos[(modos.indexOf(actual) + 1) % modos.size])
        }
    }

    fun alternarLuz(id: String) {
        alcance.launch {
            val luz = casa.estado.value.luces.firstOrNull { it.id == id } ?: return@launch
            casa.encenderLuces(listOf(id), !luz.encendida)
        }
    }

    private companion object {
        const val NO_ENTENDI = "No entendí. Puedo manejar el aire y la luz, y decirte la hora, " +
            "la fecha, el clima, el dólar o la UF."
    }
}
