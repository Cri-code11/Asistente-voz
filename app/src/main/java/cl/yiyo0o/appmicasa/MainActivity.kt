package cl.yiyo0o.appmicasa

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.yiyo0o.appmicasa.ui.PantallaPrincipal
import cl.yiyo0o.appmicasa.ui.theme.AppMiCasaTheme

class MainActivity : ComponentActivity() {

    private val viewModel: AsistenteViewModel by viewModels()
    private var tienePermiso by mutableStateOf(false)

    private val pedirMicrofono =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
            tienePermiso = concedido
            if (concedido) viewModel.alternarEscucha()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Modo panel: la pantalla no se apaga mientras la app está abierta.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        tienePermiso = ContextCompat.checkSelfPermission(
            this, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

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
                    alTocarMicrofono = {
                        if (tienePermiso) {
                            viewModel.alternarEscucha()
                        } else {
                            pedirMicrofono.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                )
            }
        }
    }
}
