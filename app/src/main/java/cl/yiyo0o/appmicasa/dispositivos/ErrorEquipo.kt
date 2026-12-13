package cl.yiyo0o.appmicasa.dispositivos

import java.io.IOException

/** Falla al hablar con un equipo real. [mensaje] se dice en voz alta tal cual. */
class ErrorEquipo(val mensaje: String, causa: Throwable? = null) : IOException(mensaje, causa)
