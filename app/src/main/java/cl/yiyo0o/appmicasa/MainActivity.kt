package cl.yiyo0o.appmicasa

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.yiyo0o.appmicasa.servicio.ServicioEscucha
import cl.yiyo0o.appmicasa.ui.PantallaPrincipal
import cl.yiyo0o.appmicasa.ui.theme.AppMiCasaTheme
import cl.yiyo0o.appmicasa.voz.Exigencia

class MainActivity : ComponentActivity() {

    private val viewModel: AsistenteViewModel by viewModels()
    private var tienePermiso by mutableStateOf(false)
    private var exigencia by mutableStateOf(Exigencia.PREDETERMINADA)
    private val preferencias by lazy { getSharedPreferences("ajustes", Context.MODE_PRIVATE) }

    /** Qué hacer cuando el usuario conteste el permiso de micrófono. */
    private var trasPermisoMicrofono: (() -> Unit)? = null

    private val pedirMicrofono =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
            tienePermiso = concedido
            if (concedido) trasPermisoMicrofono?.invoke()
            trasPermisoMicrofono = null
        }

    // La escucha funciona aunque se niegue; solo no se verá la notificación.
    private val pedirNotificaciones =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { iniciarEscucha() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Modo panel: la pantalla no se apaga mientras la app está abierta.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        tienePermiso = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        exigencia = AjustesEscucha.exigencia(this)

        setContent {
            AppMiCasaTheme {
                val ui by viewModel.ui.collectAsStateWithLifecycle()
                val casa by viewModel.estadoCasa.collectAsStateWithLifecycle()
                PantallaPrincipal(
                    ui = ui,
                    casa = casa,
                    tienePermiso = tienePermiso,
                    alAlternarAire = viewModel::alternarAire,
                    alCambiarTemperatura = viewModel::cambiarTemperatura,
                    alCambiarModo = viewModel::siguienteModo,
                    alAlternarLuz = viewModel::alternarLuz,
                    alTocarMicrofono = { conMicrofono { viewModel.alternarEscucha() } },
                    alCambiarEscucha = ::cambiarEscucha,
                    exigencia = exigencia,
                    alCambiarExigencia = { nueva ->
                        // El detector la lee cada vez que vuelve a escuchar: no hay que reiniciar nada.
                        exigencia = nueva
                        AjustesEscucha.guardarExigencia(this, nueva)
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Si la escucha estaba activa, se vuelve a encender al abrir la app
        // (por ejemplo, después de reiniciar el teléfono).
        val quiereEscucha = preferencias.getBoolean(PREF_ESCUCHA, false)
        if (quiereEscucha && tienePermiso && viewModel.ui.value.escucha is EstadoEscucha.Desactivada) {
            ServicioEscucha.iniciar(this)
        }
    }

    private fun conMicrofono(accion: () -> Unit) {
        if (tienePermiso) {
            accion()
        } else {
            trasPermisoMicrofono = accion
            pedirMicrofono.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun cambiarEscucha(activar: Boolean) {
        preferencias.edit { putBoolean(PREF_ESCUCHA, activar) }
        if (!activar) {
            ServicioEscucha.detener(this)
            return
        }
        conMicrofono {
            val faltaNotificar = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            if (faltaNotificar) {
                pedirNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                iniciarEscucha()
            }
        }
    }

    private fun iniciarEscucha() {
        ServicioEscucha.iniciar(this)
    }

    private companion object {
        const val PREF_ESCUCHA = "escucha_siempre_activa"
    }
}
