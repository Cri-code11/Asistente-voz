package cl.yiyo0o.appmicasa.dispositivos.xiaomi

import java.nio.ByteBuffer
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Protocolo local miIO de Xiaomi (UDP, puerto 54321).
 *
 * Paquete = cabecera de 32 bytes + JSON cifrado con AES-128-CBC.
 * clave = md5(token), iv = md5(clave + token),
 * checksum = md5(cabecera[0..15] + token + datos cifrados).
 */
class Miio(tokenHex: String) {
    val token: ByteArray = hexABytes(tokenHex.trim())
    private val clave = md5(token)
    private val vectorInicial = md5(clave + token)

    init {
        require(token.size == 16) { "El token debe tener 32 caracteres hexadecimales." }
    }

    fun cifrar(texto: ByteArray): ByteArray = aes(Cipher.ENCRYPT_MODE).doFinal(texto)

    fun descifrar(datos: ByteArray): ByteArray = aes(Cipher.DECRYPT_MODE).doFinal(datos)

    /** Arma el paquete con un mensaje JSON para el equipo [idEquipo]. */
    fun paquete(json: String, idEquipo: Int, sello: Int): ByteArray {
        val datos = cifrar(json.toByteArray())
        val cabecera = ByteBuffer.allocate(32)
            .putShort(MAGICO)
            .putShort((32 + datos.size).toShort())
            .putInt(0)
            .putInt(idEquipo)
            .putInt(sello)
            .put(token)
            .array()
        val suma = md5(cabecera.copyOfRange(0, 16) + token + datos)
        System.arraycopy(suma, 0, cabecera, 16, 16)
        return cabecera + datos
    }

    /** Devuelve el JSON de la respuesta, o null si el paquete no trae datos. */
    fun leer(paquete: ByteArray, largo: Int = paquete.size): String? {
        val cab = Cabecera.de(paquete) ?: return null
        val fin = minOf(cab.largo, largo)
        if (fin <= 32) return null
        val texto = String(descifrar(paquete.copyOfRange(32, fin)), Charsets.UTF_8)
        return texto.trimEnd('\u0000', ' ', '\n')
    }

    private fun aes(modo: Int): Cipher = Cipher.getInstance("AES/CBC/PKCS5Padding").apply {
        init(modo, SecretKeySpec(clave, "AES"), IvParameterSpec(vectorInicial))
    }

    data class Cabecera(val largo: Int, val idEquipo: Int, val sello: Int) {
        companion object {
            fun de(paquete: ByteArray): Cabecera? {
                if (paquete.size < 32) return null
                val b = ByteBuffer.wrap(paquete)
                if (b.getShort(0) != MAGICO) return null
                return Cabecera(
                    largo = b.getShort(2).toInt() and 0xFFFF,
                    idEquipo = b.getInt(8),
                    sello = b.getInt(12),
                )
            }
        }
    }

    companion object {
        const val PUERTO = 54321
        private const val MAGICO: Short = 0x2131

        /** Paquete "hola": el equipo responde con su id y su sello de tiempo. */
        val HOLA: ByteArray = ByteArray(32) { 0xFF.toByte() }.also {
            it[0] = 0x21; it[1] = 0x31; it[2] = 0x00; it[3] = 0x20
        }

        fun md5(datos: ByteArray): ByteArray = MessageDigest.getInstance("MD5").digest(datos)

        fun hexABytes(hex: String): ByteArray {
            require(hex.length % 2 == 0 && hex.all { it in '0'..'9' || it.lowercaseChar() in 'a'..'f' }) {
                "El token debe tener 32 caracteres hexadecimales."
            }
            return ByteArray(hex.length / 2) { i -> hex.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
        }
    }
}
