package com.asir.moodleactividades.data

import android.content.Context
import com.asir.moodleactividades.data.net.SsoLogin

data class Sesion(
    val urlSitio: String,
    val token: String,
    val usuario: String,
    val nombreCompleto: String,
    val nombreSitio: String,
    val idUsuario: Long = 0
)

/**
 * La sesión de Moodle. El token da acceso a todo el Moodle del alumno, así que va cifrado
 * con el almacén de claves; lo demás (nombre, sitio) no es secreto y va en preferencias
 * normales. Las versiones anteriores lo guardaban en claro: se migra solo al leerlo.
 */
class SesionStore(contexto: Context) {

    private val prefs = contexto.applicationContext
        .getSharedPreferences("sesion", Context.MODE_PRIVATE)

    private val cifradas by lazy { PreferenciasCifradas.abrir(contexto, "sesion_cifrada") }

    fun guardar(sesion: Sesion) {
        PreferenciasCifradas.escribir(cifradas, prefs, CLAVE_TOKEN, sesion.token)
        prefs.edit()
            .putString(CLAVE_URL, sesion.urlSitio)
            .putString(CLAVE_USUARIO, sesion.usuario)
            .putString(CLAVE_NOMBRE, sesion.nombreCompleto)
            .putString(CLAVE_SITIO, sesion.nombreSitio)
            .putLong(CLAVE_ID_USUARIO, sesion.idUsuario)
            .apply()
    }

    fun leer(): Sesion? {
        val url = prefs.getString(CLAVE_URL, null) ?: return null
        val token = PreferenciasCifradas.leerMigrando(cifradas, prefs, CLAVE_TOKEN) ?: return null
        return Sesion(
            urlSitio = url,
            token = token,
            usuario = prefs.getString(CLAVE_USUARIO, "").orEmpty(),
            nombreCompleto = prefs.getString(CLAVE_NOMBRE, "").orEmpty(),
            nombreSitio = prefs.getString(CLAVE_SITIO, "").orEmpty(),
            idUsuario = prefs.getLong(CLAVE_ID_USUARIO, 0)
        )
    }

    /**
     * Entre preguntar a Moodle y guardar lo que contesta puede haberse cerrado la sesión, o
     * entrado otra persona: entonces la respuesta ya no es de quien usa la app.
     */
    fun sigueAbierta(sesion: Sesion): Boolean = leer()?.token == sesion.token

    /** De quién era la última sesión, para saber si quien entra es otro; null si no se sabe. */
    fun ultimoAlumno(): String? = prefs.getString(CLAVE_ULTIMO_ALUMNO, null)

    fun ultimaUrl(): String = prefs.getString(CLAVE_URL, "").orEmpty()

    fun guardarSsoPendiente(urlSitio: String, passport: String, ahora: Long = System.currentTimeMillis() / 1000) {
        prefs.edit()
            .putString(CLAVE_URL, urlSitio)
            .putString(CLAVE_PASSPORT, passport)
            .putLong(CLAVE_PASSPORT_MOMENTO, ahora)
            .apply()
    }

    /**
     * El acceso con iDEA que está a medias. Vale media hora: un acceso que se dejó sin
     * terminar no debe seguir aceptando respuestas días después.
     */
    fun ssoPendiente(ahora: Long = System.currentTimeMillis() / 1000): Pair<String, String>? {
        val url = prefs.getString(CLAVE_URL, null) ?: return null
        val passport = prefs.getString(CLAVE_PASSPORT, null) ?: return null
        val momento = prefs.getLong(CLAVE_PASSPORT_MOMENTO, 0)
        if (!SsoLogin.pendienteVigente(momento, ahora)) {
            limpiarSsoPendiente()
            return null
        }
        return url to passport
    }

    fun limpiarSsoPendiente() {
        prefs.edit().remove(CLAVE_PASSPORT).remove(CLAVE_PASSPORT_MOMENTO).apply()
    }

    /** Cierra la sesión. Se queda solo la URL del centro, para no tener que volver a escribirla. */
    fun borrar() {
        PreferenciasCifradas.borrar(cifradas, prefs, CLAVE_TOKEN)
        val alumno = prefs.getLong(CLAVE_ID_USUARIO, 0).takeIf { it > 0 }?.let { alumnoDe(ultimaUrl(), it) }
        prefs.edit()
            .apply { if (alumno != null) putString(CLAVE_ULTIMO_ALUMNO, alumno) }
            .remove(CLAVE_USUARIO)
            .remove(CLAVE_NOMBRE)
            .remove(CLAVE_SITIO)
            .remove(CLAVE_ID_USUARIO)
            .remove(CLAVE_PASSPORT)
            .remove(CLAVE_PASSPORT_MOMENTO)
            .apply()
    }

    companion object {
        private const val CLAVE_URL = "url_sitio"
        private const val CLAVE_TOKEN = "token"
        private const val CLAVE_USUARIO = "usuario"
        private const val CLAVE_NOMBRE = "nombre"
        private const val CLAVE_SITIO = "sitio"
        private const val CLAVE_PASSPORT = "passport"
        private const val CLAVE_PASSPORT_MOMENTO = "passport_momento"
        private const val CLAVE_ID_USUARIO = "id_usuario"
        private const val CLAVE_ULTIMO_ALUMNO = "ultimo_alumno"

        /** El número de alumno solo vale dentro de su Moodle. */
        fun alumnoDe(urlSitio: String, idUsuario: Long) = "$idUsuario@$urlSitio"
    }
}
