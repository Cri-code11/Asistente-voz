package cl.yiyo0o.appmicasa.voz

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.vosk.Model
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

/**
 * Descarga una sola vez el modelo pequeño de español de Vosk (39 MB, licencia Apache 2.0)
 * y lo deja en la memoria interna de la app.
 */
class ModeloVosk(context: Context) {

    private val carpeta = File(context.filesDir, "vosk")
    private val modelo = File(carpeta, NOMBRE)
    private val marcaListo = File(carpeta, "$NOMBRE.listo")

    val descargado: Boolean get() = marcaListo.exists() && modelo.isDirectory

    /** Devuelve el modelo listo para usar; si falta, lo descarga informando el avance de 0 a 100. */
    suspend fun cargar(alAvanzar: (Int) -> Unit): Model = withContext(Dispatchers.IO) {
        if (!descargado) descargar(alAvanzar)
        Model(modelo.absolutePath)
    }

    private fun descargar(alAvanzar: (Int) -> Unit) {
        carpeta.mkdirs()
        modelo.deleteRecursively()
        val zip = File(carpeta, "$NOMBRE.zip")

        val conexion = URL(URL_MODELO).openConnection() as HttpURLConnection
        try {
            conexion.connectTimeout = 15_000
            conexion.readTimeout = 30_000
            if (conexion.responseCode !in 200..299) {
                throw IOException("No se pudo descargar el modelo de voz (HTTP ${conexion.responseCode}).")
            }
            val total = conexion.contentLengthLong
            conexion.inputStream.use { entrada ->
                zip.outputStream().use { salida ->
                    val buffer = ByteArray(64 * 1024)
                    var leidos = 0L
                    var ultimo = -1
                    while (true) {
                        val n = entrada.read(buffer)
                        if (n < 0) break
                        salida.write(buffer, 0, n)
                        leidos += n
                        if (total > 0) {
                            val pct = (leidos * 100 / total).toInt()
                            if (pct != ultimo) {
                                ultimo = pct
                                alAvanzar(pct)
                            }
                        }
                    }
                }
            }
        } finally {
            conexion.disconnect()
        }

        descomprimir(zip, carpeta)
        zip.delete()
        if (!modelo.isDirectory) throw IOException("El modelo descargado no tiene la carpeta esperada.")
        marcaListo.createNewFile()
    }

    private fun descomprimir(zip: File, destino: File) {
        val raiz = destino.canonicalPath + File.separator
        ZipInputStream(zip.inputStream().buffered()).use { entrada ->
            while (true) {
                val item = entrada.nextEntry ?: break
                val archivo = File(destino, item.name)
                // Evita que un zip escriba fuera de la carpeta.
                if (!archivo.canonicalPath.startsWith(raiz)) throw IOException("Ruta inválida en el zip.")
                if (item.isDirectory) {
                    archivo.mkdirs()
                } else {
                    archivo.parentFile?.mkdirs()
                    archivo.outputStream().use { entrada.copyTo(it) }
                }
            }
        }
    }

    private companion object {
        const val NOMBRE = "vosk-model-small-es-0.42"
        const val URL_MODELO = "https://alphacephei.com/vosk/models/$NOMBRE.zip"
    }
}
