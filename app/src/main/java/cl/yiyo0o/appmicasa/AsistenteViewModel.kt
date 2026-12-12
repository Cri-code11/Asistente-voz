package cl.yiyo0o.appmicasa

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cl.yiyo0o.appmicasa.comandos.Ejecutor
import cl.yiyo0o.appmicasa.comandos.Interprete
import cl.yiyo0o.appmicasa.dispositivos.CasaSimulada
import cl.yiyo0o.appmicasa.dispositivos.ControlCasa
import cl.yiyo0o.appmicasa.dispositivos.EstadoCasa
import cl.yiyo0o.appmicasa.dispositivos.ModoAire
import cl.yiyo0o.appmicasa.voz.Hablante
import cl.yiyo0o.appmicasa.voz.ReconocedorVoz
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class EstadoAsistente { EN_ESPERA, ESCUCHANDO, HABLANDO }

data class Mensaje(val deUsuario: Boolean, val texto: String)

data class UiAsistente(
    val estado: EstadoAsistente = EstadoAsistente.EN_ESPERA,
    val textoParcial: String = "",
    val mensajes: List<Mensaje> = emptyList(),
    val error: String? = null,
)

/**
 * Escucha una frase, la pasa al intérprete de comandos y responde en voz alta.
 * Etapa 2: el aire y las luces son simulados; las preguntas llegarán en la etapa 3.
 */
class AsistenteViewModel(app: Application) : AndroidViewModel(app) {

    private val reconocedor = ReconocedorVoz(app)
    private val hablante = Hablante(app).apply {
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

    fun alternarEscucha() {
        when (_ui.value.estado) {
            EstadoAsistente.ESCUCHANDO -> detenerEscucha()
            else -> escuchar()
        }
    }

    private fun escuchar() {
        if (!reconocedor.disponible) {
            _ui.update { it.copy(error = "Este equipo no tiene un reconocedor de voz disponible.") }
            return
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

    private fun detenerEscucha() {
        reconocedor.detener()
        _ui.update { it.copy(estado = EstadoAsistente.EN_ESPERA, textoParcial = "") }
    }

    private fun responder(textoUsuario: String) {
        _ui.update { it.copy(mensajes = it.mensajes + Mensaje(true, textoUsuario)) }
        viewModelScope.launch {
            val comandos = interprete.interpretar(textoUsuario)
            val respuesta = if (comandos.isEmpty()) {
                "Todavía no sé hacer eso. Por ahora entiendo órdenes para el aire y las luces."
            } else {
                ejecutor.ejecutar(comandos)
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

    // ---------- Control manual desde el panel ----------

    fun alternarAire() {
        viewModelScope.launch { casa.encenderAire(!casa.estado.value.aire.encendido) }
    }

    fun cambiarTemperatura(delta: Int) {
        viewModelScope.launch { casa.fijarTemperatura(casa.estado.value.aire.temperatura + delta) }
    }

    fun siguienteModo() {
        viewModelScope.launch {
            val modos = ModoAire.entries
            val actual = casa.estado.value.aire.modo
            casa.fijarModo(modos[(modos.indexOf(actual) + 1) % modos.size])
        }
    }

    fun alternarLuz(id: String) {
        viewModelScope.launch {
            val luz = casa.estado.value.luces.firstOrNull { it.id == id } ?: return@launch
            casa.encenderLuces(listOf(id), !luz.encendida)
        }
    }

    override fun onCleared() {
        reconocedor.detener()
        hablante.liberar()
    }
}
