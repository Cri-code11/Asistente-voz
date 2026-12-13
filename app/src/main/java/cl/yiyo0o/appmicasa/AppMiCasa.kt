package cl.yiyo0o.appmicasa

import android.app.Application

/** Guarda el asistente compartido entre la pantalla y el servicio de escucha. */
class AppMiCasa : Application() {
    val asistente: Asistente by lazy { Asistente(this) }
}
