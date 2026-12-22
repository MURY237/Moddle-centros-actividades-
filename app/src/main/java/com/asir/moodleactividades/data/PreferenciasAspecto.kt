package com.asir.moodleactividades.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class TemaApp(val etiqueta: String) {
    SISTEMA("Automático"),
    CLARO("Claro"),
    OSCURO("Oscuro")
}

data class Aspecto(
    val tema: TemaApp = TemaApp.SISTEMA,
    /** Los del fondo de pantalla, desde Android 12, en vez del azul de la app. */
    val coloresDelMovil: Boolean = false
)

/** Cómo se ve la app en este móvil. No es de la cuenta: cerrar sesión no lo cambia. */
class PreferenciasAspecto(contexto: Context) {

    private val prefs = contexto.applicationContext.getSharedPreferences("aspecto", Context.MODE_PRIVATE)

    private val _estado = MutableStateFlow(
        Aspecto(
            tema = TemaApp.entries.firstOrNull { it.name == prefs.getString(TEMA, null) } ?: TemaApp.SISTEMA,
            coloresDelMovil = prefs.getBoolean(COLORES, false)
        )
    )
    val estado: StateFlow<Aspecto> = _estado.asStateFlow()

    fun cambiar(nuevo: Aspecto) {
        prefs.edit().putString(TEMA, nuevo.tema.name).putBoolean(COLORES, nuevo.coloresDelMovil).apply()
        _estado.value = nuevo
    }

    private companion object {
        const val TEMA = "tema"
        const val COLORES = "colores_del_movil"
    }
}
