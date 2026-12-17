package cl.yiyo0o.appmicasa.servicio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import cl.yiyo0o.appmicasa.AjustesEscucha
import cl.yiyo0o.appmicasa.AppMiCasa
import cl.yiyo0o.appmicasa.EstadoAsistente
import cl.yiyo0o.appmicasa.EstadoEscucha
import cl.yiyo0o.appmicasa.MainActivity
import cl.yiyo0o.appmicasa.R
import cl.yiyo0o.appmicasa.voz.DetectorPalabra
import cl.yiyo0o.appmicasa.voz.ModeloVosk
import cl.yiyo0o.appmicasa.voz.PalabraActivacion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Servicio en primer plano que mantiene el micrófono abierto con Vosk y despierta
 * al asistente cuando oye la palabra de activación.
 *
 * Android solo deja iniciarlo con la app abierta (restricción del micrófono "mientras se usa").
 */
class ServicioEscucha : Service() {

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val asistente by lazy { (application as AppMiCasa).asistente }
    private var detector: DetectorPalabra? = null
    private val tono by lazy { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACCION_DETENER) {
            detenerTodo()
            return START_NOT_STICKY
        }
        crearCanal()
        try {
            ServiceCompat.startForeground(
                this,
                ID_NOTIFICACION,
                notificacion("Preparando la escucha…"),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } catch (e: Exception) {
            // Por ejemplo, si Android no deja abrir el micrófono desde segundo plano.
            Log.e(TAG, "No se pudo iniciar en primer plano", e)
            asistente.actualizarEscucha(EstadoEscucha.Error("Abre la app para activar la escucha."))
            stopSelf()
            return START_NOT_STICKY
        }
        if (detector == null) prepararDetector()
        return START_STICKY
    }

    private fun prepararDetector() {
        alcance.launch {
            asistente.actualizarEscucha(EstadoEscucha.Preparando(null))
            val modelo = try {
                ModeloVosk(this@ServicioEscucha).cargar { pct ->
                    asistente.actualizarEscucha(EstadoEscucha.Preparando(pct))
                }
            } catch (e: Exception) {
                Log.e(TAG, "No se pudo cargar el modelo de Vosk", e)
                asistente.actualizarEscucha(
                    EstadoEscucha.Error("No pude descargar el modelo de voz. Revisa internet e intenta de nuevo.")
                )
                stopSelf()
                return@launch
            }
            lateinit var nuevo: DetectorPalabra
            asistente.usarModeloVosk(modelo)
            nuevo = DetectorPalabra(modelo, { AjustesEscucha.exigencia(this@ServicioEscucha) }) {
                // El detector ya soltó el micrófono: un tono corto avisa que escuchó
                // y luego se escucha la orden completa.
                tono.startTone(ToneGenerator.TONE_PROP_BEEP, 150)
                asistente.escucharOrden()
                alcance.launch {
                    // Si el reconocedor no pudo partir, el estado no cambia: volver a escuchar.
                    delay(1_000)
                    if (asistente.ui.value.estado == EstadoAsistente.EN_ESPERA && !nuevo.escuchando) {
                        nuevo.iniciar()
                    }
                }
            }
            detector = nuevo
            asistente.actualizarEscucha(EstadoEscucha.Activa)
            actualizarNotificacion("Di \"${PalabraActivacion.FRASE}\" para hablarme")

            // Mientras el asistente escucha una orden, piensa o habla, Vosk suelta el micrófono.
            asistente.ui
                .map { it.estado == EstadoAsistente.EN_ESPERA }
                .distinctUntilChanged()
                .collect { libre -> if (libre) nuevo.iniciar() else nuevo.detener() }
        }
    }

    private fun detenerTodo() {
        detector?.detener()
        detector = null
        asistente.usarModeloVosk(null)
        asistente.actualizarEscucha(EstadoEscucha.Desactivada)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        detector?.detener()
        detector = null
        asistente.usarModeloVosk(null)
        tono.release()
        if (asistente.ui.value.escucha !is EstadoEscucha.Error) {
            asistente.actualizarEscucha(EstadoEscucha.Desactivada)
        }
        alcance.cancel()
        super.onDestroy()
    }

    // ---------- Notificación ----------

    private fun crearCanal() {
        val canal = NotificationChannel(CANAL, "Escucha del asistente", NotificationManager.IMPORTANCE_LOW)
        canal.description = "Aviso fijo mientras el asistente escucha la palabra de activación"
        getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
    }

    private fun notificacion(texto: String): Notification {
        val abrir = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val detener = PendingIntent.getService(
            this, 1,
            Intent(this, ServicioEscucha::class.java).setAction(ACCION_DETENER),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(R.drawable.ic_mic)
            .setContentTitle("Asistente Casa")
            .setContentText(texto)
            .setOngoing(true)
            .setContentIntent(abrir)
            .addAction(R.drawable.ic_stop, "Detener", detener)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun actualizarNotificacion(texto: String) {
        getSystemService(NotificationManager::class.java).notify(ID_NOTIFICACION, notificacion(texto))
    }

    companion object {
        private const val TAG = "ServicioEscucha"
        private const val CANAL = "escucha"
        private const val ID_NOTIFICACION = 1
        private const val ACCION_DETENER = "cl.yiyo0o.appmicasa.DETENER_ESCUCHA"

        fun iniciar(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, ServicioEscucha::class.java))
        }

        fun detener(context: Context) {
            context.startService(Intent(context, ServicioEscucha::class.java).setAction(ACCION_DETENER))
        }
    }
}
