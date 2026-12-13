package cl.yiyo0o.appmicasa.dispositivos.connectlife

import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher

/**
 * Firma de las peticiones al gateway de ConnectLife (hijuconn).
 *
 * El protocolo no es oficial: se tomó de la biblioteca abierta
 * github.com/oyvindwe/connectlife (api.py). Los valores fijos son los que usa
 * la app pública de ConnectLife; no son datos personales.
 */
object FirmaConnectLife {
    const val APP_ID = "47110565134383"
    const val APP_SECRET = "yOzhz6junYno-nmULM3Wr7PU_dpSZN22ZdluvVWZ4uW5ZwwG8fIGCHTbrhcnU-iv"
    const val IDIOMA = "12"
    const val ZONA_HORARIA = "1.0"
    const val VERSION = "5.0"
    private const val SUFIJO = "D9519A4B756946F081B7BB5B5E8D1197"

    private const val CLAVE_PUBLICA =
        "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAyyWrNG6q475HIHu7sMVu" +
            "vHof6vlgPeixmxa4EL/UsvVvHPz33NnWoQetQqit9TBNzUjMXw0KlY9PXM4iqHUU" +
            "U+dSyNDq1jZWIiJ2C2FccppswJtIKL3NRMFvT9PFh6NlP/4FUcQKojgKFbF7Kacc" +
            "JPKYHlwaO7qgoIjLxAHlSOXGpucJcOkPzT2EqsSVnW8sn8kenvNmghXDayhgxsh6" +
            "AyxK4kehJplEnmX/iYCfNoFXknGcLqFWYccgBz3fybvx30C/0IgU1980L8QsUAv5" +
            "esZmN8ugnbRgLRxKRlkQQLxQAiZMZdKTAx665YflT3YMHJvEFE8c2XFgoxHzSMc4" +
            "BwIDAQAB"

    private val clavePublica: PublicKey by lazy {
        KeyFactory.getInstance("RSA")
            .generatePublic(X509EncodedKeySpec(Base64.getDecoder().decode(CLAVE_PUBLICA)))
    }

    /**
     * Campos que van en toda petición al gateway, sin la firma.
     * [nonce] debe ser distinto en cada petición (32 caracteres hexadecimales).
     */
    fun camposBase(token: String, ahoraMs: Long, nonce: String): LinkedHashMap<String, Any> =
        linkedMapOf(
            "accessToken" to token,
            "appId" to APP_ID,
            "appSecret" to APP_SECRET,
            "languageId" to IDIOMA,
            "randStr" to nonce,
            "timeStamp" to ahoraMs.toString(),
            "timezone" to ZONA_HORARIA,
            "version" to VERSION,
        )

    /** Texto que se firma: claves ordenadas, "clave=valor" unidas por "&", más el sufijo. */
    fun textoAFirmar(campos: Map<String, Any>): String =
        campos.keys.filter { it != "sign" }.sorted().joinToString("&") { clave ->
            "$clave=${valorPlano(campos.getValue(clave))}"
        } + SUFIJO

    /** SHA-256 del texto, cifrado con la clave pública RSA (PKCS#1) y en Base64. */
    fun firmar(campos: Map<String, Any>): String {
        val resumen = MessageDigest.getInstance("SHA-256").digest(textoAFirmar(campos).toByteArray())
        val rsa = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        rsa.init(Cipher.ENCRYPT_MODE, clavePublica)
        return Base64.getEncoder().encodeToString(rsa.doFinal(resumen))
    }

    private fun valorPlano(valor: Any): String = when (valor) {
        is Map<*, *> -> Json.escribir(valor)
        else -> valor.toString()
    }
}

/** JSON compacto que respeta el orden de las claves (igual que json.dumps de Python). */
object Json {
    fun escribir(valor: Any?): String = StringBuilder().also { escribir(valor, it) }.toString()

    private fun escribir(valor: Any?, sb: StringBuilder) {
        when (valor) {
            null -> sb.append("null")
            is Map<*, *> -> {
                sb.append('{')
                valor.entries.forEachIndexed { i, (k, v) ->
                    if (i > 0) sb.append(',')
                    texto(k.toString(), sb)
                    sb.append(':')
                    escribir(v, sb)
                }
                sb.append('}')
            }
            is Number, is Boolean -> sb.append(valor.toString())
            else -> texto(valor.toString(), sb)
        }
    }

    private fun texto(s: String, sb: StringBuilder) {
        sb.append('"')
        for (c in s) {
            when {
                c == '"' -> sb.append("\\\"")
                c == '\\' -> sb.append("\\\\")
                c == '\n' -> sb.append("\\n")
                c == '\r' -> sb.append("\\r")
                c == '\t' -> sb.append("\\t")
                c < ' ' || c > '~' -> sb.append(String.format("\\u%04x", c.code))
                else -> sb.append(c)
            }
        }
        sb.append('"')
    }
}
