package com.asir.moodleactividades.data

import android.content.Context
import com.asir.moodleactividades.data.net.limpiarHtml
import com.asir.moodleactividades.domain.AjusteNota
import com.asir.moodleactividades.domain.Calificacion
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Lo que el alumno ha corregido de sus notas —la nota máxima real o el resultado—, indexado
 * por lo que identifica a cada calificación. Solo vive en este móvil.
 */
class AjustesNotas(contexto: Context) {

    private val prefs = contexto.applicationContext
        .getSharedPreferences("ajustes_notas", Context.MODE_PRIVATE)

    fun leer(): Map<String, AjusteNota> {
        val guardado = prefs.getString(CLAVE, null) ?: return emptyMap()
        return runCatching { json.decodeFromString<Map<String, AjusteNota>>(guardado) }.getOrDefault(emptyMap())
            .mapKeys { (clave, _) -> claveAlDia(clave) }
    }

    /** Un ajuste vacío es volver a lo de Moodle: se borra en vez de guardarlo. */
    fun guardar(calificacion: Calificacion, ajuste: AjusteNota): Map<String, AjusteNota> {
        // La clave antigua sobra en cualquier caso: si se quedara, al borrar volvería a salir.
        val resto = leer() - calificacion.clave - calificacion.identidad
        val todos = if (ajuste.vacio) resto else resto + (calificacion.identidad to ajuste)
        prefs.edit().putString(CLAVE, json.encodeToString(todos)).apply()
        return todos
    }

    fun borrar() = prefs.edit().remove(CLAVE).apply()

    private companion object {
        const val CLAVE = "ajustes"
        val json = Json { ignoreUnknownKeys = true }
    }
}

/**
 * Hasta la 2.11 la asignatura iba en la clave como la manda Moodle («Redes &amp; Sistemas»);
 * ahora va como se lee. Los enlaces, que son la clave nueva, se quedan como están.
 */
internal fun claveAlDia(clave: String): String {
    val curso = clave.substringBefore('|')
    if (curso == clave || clave.startsWith("https://")) return clave
    return limpiarHtml(curso) + clave.substring(curso.length)
}
