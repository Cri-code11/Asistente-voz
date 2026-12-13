package cl.yiyo0o.appmicasa

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import cl.yiyo0o.appmicasa.dispositivos.EstadoCasa
import kotlinx.coroutines.flow.StateFlow

/** Puente entre la pantalla y el asistente compartido de la app. */
class AsistenteViewModel(app: Application) : AndroidViewModel(app) {

    private val asistente = (app as AppMiCasa).asistente

    val ui: StateFlow<UiAsistente> = asistente.ui
    val estadoCasa: StateFlow<EstadoCasa> = asistente.estadoCasa

    fun alternarEscucha() = asistente.alternarEscucha()
    fun alternarAire() = asistente.alternarAire()
    fun cambiarTemperatura(delta: Int) = asistente.cambiarTemperatura(delta)
    fun siguienteModo() = asistente.siguienteModo()
    fun alternarLuz(id: String) = asistente.alternarLuz(id)
}
