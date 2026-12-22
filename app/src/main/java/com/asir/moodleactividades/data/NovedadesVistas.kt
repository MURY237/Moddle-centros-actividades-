package com.asir.moodleactividades.data

import android.content.Context

/** Si ya se han contado las novedades de esta versión a quien venía de una anterior. */
class NovedadesVistas(contexto: Context) {

    private val app = contexto.applicationContext
    private val prefs = app.getSharedPreferences("novedades", Context.MODE_PRIVATE)

    fun pendientes(): Boolean {
        if (prefs.getInt(CONTADAS, 0) >= ACTUAL) return false
        if (recienInstalada()) {
            // No hay un antes con el que comparar, ni lo habrá al actualizar a la siguiente.
            marcar()
            return false
        }
        return true
    }

    fun marcar() = prefs.edit().putInt(CONTADAS, ACTUAL).apply()

    private fun recienInstalada(): Boolean = runCatching {
        val paquete = app.packageManager.getPackageInfo(app.packageName, 0)
        paquete.firstInstallTime == paquete.lastUpdateTime
    }.getOrDefault(true)

    private companion object {
        const val CONTADAS = "contadas"

        /** Solo cambia cuando hay algo que contar: la 3.0 cambió las pantallas de sitio. */
        const val ACTUAL = 3
    }
}
