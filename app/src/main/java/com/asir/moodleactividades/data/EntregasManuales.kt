package com.asir.moodleactividades.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Las actividades que el alumno ha dado por entregadas a mano, por su clave. Sirve para los
 * exámenes y demás actividades sin nada que subir, que Moodle deja como «no entregadas» para
 * siempre. Solo vive en este móvil.
 */
class EntregasManuales(contexto: Context) {

    private val prefs = contexto.applicationContext
        .getSharedPreferences("entregas_manuales", Context.MODE_PRIVATE)

    fun leer(): Set<String> = prefs.getStringSet(CLAVE, null)?.toSet().orEmpty()

    fun cambiar(clave: String, entregada: Boolean): Set<String> {
        val todas = if (entregada) leer() + clave else leer() - clave
        // Siempre un conjunto nuevo: Android no garantiza guardar el que devolvió al leer.
        prefs.edit().putStringSet(CLAVE, HashSet(todas)).apply()
        _cambios.update { it + 1 }
        return todas
    }

    fun borrar() = prefs.edit().remove(CLAVE).apply()

    companion object {
        private const val CLAVE = "claves"
        private val _cambios = MutableStateFlow(0)

        /** Sube al marcar o desmarcar una: el widget deja de enseñar lo que se da por hecho. */
        val cambios: StateFlow<Int> = _cambios.asStateFlow()
    }
}
