package cl.yiyo0o.appmicasa

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import cl.yiyo0o.appmicasa.comandos.Ejecutor
import cl.yiyo0o.appmicasa.comandos.Interprete
import cl.yiyo0o.appmicasa.consultas.Consulta
import cl.yiyo0o.appmicasa.consultas.DatosInternet
import cl.yiyo0o.appmicasa.consultas.InterpreteConsultas
import cl.yiyo0o.appmicasa.consultas.Respuestas
import cl.yiyo0o.appmicasa.dispositivos.CasaReal
import cl.yiyo0o.appmicasa.dispositivos.Credenciales
import cl.yiyo0o.appmicasa.dispositivos.ErrorEquipo
import cl.yiyo0o.appmicasa.dispositivos.EstadoCasa
import cl.yiyo0o.appmicasa.dispositivos.ModoAire
import cl.yiyo0o.appmicasa.ia.CerebroIA
import cl.yiyo0o.appmicasa.ia.ClienteGemini
import cl.yiyo0o.appmicasa.ia.ErrorIA
import cl.yiyo0o.appmicasa.ia.Herramientas
import cl.yiyo0o.appmicasa.ia.Memoria
import cl.yiyo0o.appmicasa.voz.Hablante
import cl.yiyo0o.appmicasa.voz.ReconocedorVosk
import cl.yiyo0o.appmicasa.voz.ReconocedorVoz
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.vosk.Model
import java.io.File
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
    /** Línea de diagnóstico: versión y si cada equipo es real o simulado. */
    val diagnostico: String = "",
)

/**
 * El asistente vive mientras viva la app: lo usan la pantalla y el servicio de escucha.
 *
 * Escucha una frase y responde en voz alta. Las órdenes claras para el aire o la luz
 * las resuelve el intérprete por reglas; lo demás, si hay clave de Gemini, la IA
 * (frases libres, gustos, preguntas, recordar). Si no hay clave, no hay internet o se acabó
 * el cupo gratis, responde el intérprete por reglas: primero una orden para el aire
 * o la luz; si no lo es, una consulta de datos (hora, fecha, clima, dólar, UF).
 * El aire va por ConnectLife y la luz por la red local; si falta su configuración
 * en local.properties, ese equipo queda simulado.
 */
class Asistente(context: Context) {

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val appContext = context.applicationContext

    private val reconocedor = ReconocedorVoz(context)

    /** Reconocedor sin internet para cuando el teléfono está bloqueado; existe si la escucha está activa. */
    private var reconocedorVosk: ReconocedorVosk? = null

    /** El servicio de escucha entrega aquí el modelo de Vosk cuando lo tiene cargado. */
    fun usarModeloVosk(modelo: Model?) {
        reconocedorVosk?.detener()
        reconocedorVosk = modelo?.let { ReconocedorVosk(it) }
    }

    /** true si la pantalla está apagada o bloqueada. */
    private fun telefonoBloqueado(): Boolean {
        val energia = appContext.getSystemService(PowerManager::class.java)
        val bloqueo = appContext.getSystemService(KeyguardManager::class.java)
        return !energia.isInteractive || bloqueo.isKeyguardLocked
    }
    private val hablante = Hablante(context).apply {
        alTerminarDeHablar = {
            _ui.update {
                if (it.estado == EstadoAsistente.HABLANDO) it.copy(estado = EstadoAsistente.EN_ESPERA) else it
            }
        }
    }

    private val _ui = MutableStateFlow(UiAsistente())
    val ui: StateFlow<UiAsistente> = _ui.asStateFlow()

    private val casa = CasaReal(
        Credenciales(
            correoConnectLife = BuildConfig.CONNECTLIFE_CORREO,
            claveConnectLife = BuildConfig.CONNECTLIFE_CLAVE,
            ipLuz = BuildConfig.XIAOMI_IP,
            tokenLuz = BuildConfig.XIAOMI_TOKEN,
        )
    )
    val estadoCasa: StateFlow<EstadoCasa> = casa.estado
    private val interprete = Interprete { casa.estado.value.luces.map { it.pieza } }
    private val ejecutor = Ejecutor(casa)
    private val datos = DatosInternet()

    /** Lo que la IA aprendió del usuario; vive en el teléfono. */
    private val memoria = Memoria(File(appContext.filesDir, "memoria_ia.txt"))

    /** La IA (Gemini). null si no hay gemini.clave en local.properties. */
    private val cerebro: CerebroIA? = BuildConfig.GEMINI_CLAVE.takeIf { it.isNotBlank() }?.let { clave ->
        CerebroIA(
            ClienteGemini(clave, BuildConfig.GEMINI_MODELO.ifBlank { ClienteGemini.MODELO_POR_DEFECTO }),
            Herramientas(casa, memoria, ::responderConsulta),
            memoria,
        )
    }

    /** Aviso fijo si algún equipo está simulado; se muestra en vez de "sin error". */
    private var avisoSimulado: String? = null

    init {
        _ui.update {
            it.copy(
                diagnostico = "Versión ${BuildConfig.VERSION_NAME} · aire " +
                    (if (casa.aireReal) "real" else "SIMULADO") + " · luz " +
                    (if (casa.luzReal) "real" else "SIMULADA") + " · IA " +
                    (if (cerebro != null) "Gemini" else "sin clave"),
            )
        }
        avisarEquiposSimulados()
        sincronizarCasa()
    }

    /**
     * Si falta la configuración de un equipo, la app lo simula y los botones no hacen
     * nada de verdad. Se avisa en pantalla para que se note.
     */
    private fun avisarEquiposSimulados() {
        val faltan = buildList {
            if (!casa.aireReal) add("el aire (connectlife.correo y connectlife.clave)")
            if (!casa.luzReal) add("la luz (xiaomi.ip y xiaomi.token de 32 caracteres)")
        }
        if (faltan.isNotEmpty()) {
            android.util.Log.w("Asistente", "Equipos simulados: $faltan")
            avisoSimulado = "Modo simulado: la app no encontró en local.properties los datos de " +
                faltan.joinToString(" ni de ") + "."
            _ui.update { it.copy(error = avisoSimulado) }
        }
    }

    /** Lee el estado real del aire y la luz para mostrarlo en el panel. */
    fun sincronizarCasa() {
        conEquipo { casa.sincronizar() }
    }

    fun alternarEscucha() {
        when (_ui.value.estado) {
            EstadoAsistente.ESCUCHANDO -> detenerEscucha()
            else -> escucharOrden()
        }
    }

    /**
     * Escucha una orden completa: con el reconocedor de Google si el teléfono está
     * desbloqueado, o con Vosk (sin internet) si está bloqueado.
     */
    fun escucharOrden() {
        alcance.launch {
            val vosk = reconocedorVosk
            val usarVosk = vosk != null && telefonoBloqueado()
            if (!usarVosk && !reconocedor.disponible) {
                _ui.update { it.copy(error = "Este equipo no tiene un reconocedor de voz disponible.") }
                return@launch
            }
            hablante.callar()
            _ui.update { it.copy(estado = EstadoAsistente.ESCUCHANDO, textoParcial = "", error = null) }
            val oyente = object : ReconocedorVoz.Oyente {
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
            }
            if (usarVosk && vosk != null) vosk.escuchar(oyente) else reconocedor.escuchar(oyente)
        }
    }

    private fun detenerEscucha() {
        reconocedor.detener()
        reconocedorVosk?.detener()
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
            // Las órdenes claras de aire y luz van directo al intérprete por reglas: es inmediato,
            // no gasta cupo y no depende de que la IA decida usar la herramienta.
            val comandos = interprete.interpretar(textoUsuario)
            val respuesta = if (comandos.isNotEmpty()) {
                ejecutor.ejecutar(comandos)
            } else {
                responderConIA(textoUsuario) ?: responderConReglas(textoUsuario)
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

    /** Respuesta de la IA, o null si no hay IA o falló (entonces responden las reglas). */
    private suspend fun responderConIA(textoUsuario: String): String? {
        val ia = cerebro ?: return null
        return try {
            ia.responder(textoUsuario).also { _ui.update { it.copy(error = avisoSimulado) } }
        } catch (e: ErrorIA) {
            android.util.Log.w("Asistente", "IA: ${e.mensaje}", e)
            _ui.update { it.copy(error = e.mensaje) }
            null
        } catch (e: org.json.JSONException) {
            _ui.update { it.copy(error = "La IA respondió algo que no entendí.") }
            null
        }
    }

    private suspend fun responderConReglas(textoUsuario: String): String {
        val comandos = interprete.interpretar(textoUsuario)
        if (comandos.isNotEmpty()) return ejecutor.ejecutar(comandos)
        val consulta = InterpreteConsultas.interpretar(textoUsuario)
        return if (consulta != null) responderConsulta(consulta) else NO_ENTENDI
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
        conEquipo { casa.encenderAire(!casa.estado.value.aire.encendido) }
    }

    fun cambiarTemperatura(delta: Int) {
        conEquipo { casa.fijarTemperatura(casa.estado.value.aire.temperatura + delta) }
    }

    fun siguienteModo() {
        conEquipo {
            val modos = ModoAire.entries
            val actual = casa.estado.value.aire.modo
            casa.fijarModo(modos[(modos.indexOf(actual) + 1) % modos.size])
        }
    }

    fun alternarLuz(id: String) {
        conEquipo {
            val luz = casa.estado.value.luces.firstOrNull { it.id == id } ?: return@conEquipo
            casa.encenderLuces(listOf(id), !luz.encendida)
        }
    }

    /** Ejecuta una acción del panel y muestra en pantalla si el equipo falla. */
    private fun conEquipo(accion: suspend () -> Unit) {
        alcance.launch {
            try {
                accion()
                _ui.update { it.copy(error = avisoSimulado) }
            } catch (e: ErrorEquipo) {
                android.util.Log.w("Asistente", "Equipo: ${e.mensaje}", e)
                _ui.update { it.copy(error = e.mensaje) }
            }
        }
    }

    private companion object {
        const val NO_ENTENDI = "No entendí. Puedo manejar el aire y la luz, y decirte la hora, " +
            "la fecha, el clima, el dólar o la UF."
    }
}
