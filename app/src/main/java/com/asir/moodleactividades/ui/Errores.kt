package com.asir.moodleactividades.ui

import com.asir.moodleactividades.data.Conectividad
import com.asir.moodleactividades.data.net.MoodleException
import retrofit2.HttpException
import java.io.IOException

/** Qué ha pasado, dicho para el alumno: si es su conexión, el centro o la sesión. */
fun mensajeDeError(fallo: Throwable, conectividad: Conectividad, que: String): String = when {
    fallo is MoodleException && fallo.esTokenInvalido -> "Tu sesión ha caducado. Vuelve a iniciar sesión."
    fallo is MoodleException -> fallo.message ?: "Error de Moodle."
    fallo is HttpException && fallo.code() in 401..403 ->
        "El servidor del centro ha rechazado la petición. Espera unos segundos y reinténtalo."
    fallo is HttpException -> "El servidor del centro respondió con un error (${fallo.code()})."
    fallo is IOException && !conectividad.hayInternet() -> "Tu móvil no tiene conexión a internet."
    fallo is IOException ->
        "El Moodle del centro no responde. Tu conexión a internet funciona; el problema está " +
            "en el servidor del centro."
    else -> "No se pudo cargar $que: ${fallo.message ?: fallo::class.simpleName}"
}
