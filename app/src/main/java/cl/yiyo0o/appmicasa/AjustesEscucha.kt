package cl.yiyo0o.appmicasa

import android.content.Context
import androidx.core.content.edit
import cl.yiyo0o.appmicasa.voz.Exigencia

/** Ajustes guardados de la escucha siempre activa. */
object AjustesEscucha {
    private const val ARCHIVO = "ajustes"
    private const val PREF_EXIGENCIA = "exigencia_activacion"

    fun exigencia(context: Context): Exigencia = Exigencia.desdeNombre(
        context.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).getString(PREF_EXIGENCIA, null)
    )

    fun guardarExigencia(context: Context, exigencia: Exigencia) {
        context.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).edit {
            putString(PREF_EXIGENCIA, exigencia.name)
        }
    }
}
