package cl.yiyo0o.appmicasa

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import cl.yiyo0o.appmicasa.voz.Hablante
import cl.yiyo0o.appmicasa.voz.ReconocedorVoz
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class EstadoAsistente { EN_ESPERA, ESCUCHANDO, HABLANDO }

data class Mensaje(val deUsuario: Boolean, val texto: String)

data class UiAsistente(
    val estado: EstadoAsistente = EstadoAsistente.EN_ESPERA,
    val textoParcial: String = "",
    val mensajes: List<Mensaje> = emptyList(),
    val error: String? = null,
)

/**
 * Etapa 1: escucha una frase, la muestra y la repite en voz alta.
 * En la etapa 2 la respuesta vendrá del intérprete de comandos.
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
        val respuesta = "Escuché: $textoUsuario"
        _ui.update {
            it.copy(
                estado = EstadoAsistente.HABLANDO,
                mensajes = it.mensajes + Mensaje(true, textoUsuario) + Mensaje(false, respuesta),
            )
        }
        hablante.decir(respuesta)
    }

    override fun onCleared() {
        reconocedor.detener()
        hablante.liberar()
    }
}
