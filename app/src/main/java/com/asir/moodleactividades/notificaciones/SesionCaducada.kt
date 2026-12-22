package com.asir.moodleactividades.notificaciones

import android.content.Context
import com.asir.moodleactividades.data.SesionStore
import com.asir.moodleactividades.data.net.MoodleException

/**
 * Cuando Moodle anula el acceso, las comprobaciones de fondo fallan todas y los avisos dejan
 * de llegar sin que nadie se entere. Se dice una vez, y tocar el aviso lleva a volver a entrar.
 */
object SesionCaducada {

    /**
     * Solo con el token anulado. Moodle usa otros códigos («accessexception») tanto para un
     * token vencido como para una función que el centro no abre, y no es cuestión de asustar.
     */
    fun avisarSiLoEs(contexto: Context, fallo: Throwable) {
        if ((fallo as? MoodleException)?.codigo != "invalidtoken") return
        val token = SesionStore(contexto).leer()?.token ?: return
        val prefs = contexto.applicationContext.getSharedPreferences("sesion_caducada", Context.MODE_PRIVATE)
        // Una vez por sesión: la huella del token cambia al volver a entrar.
        val huella = token.hashCode()
        if (prefs.getInt(AVISADA, 0) == huella) return
        prefs.edit().putInt(AVISADA, huella).apply()
        Recordatorios.avisarDeSesionCaducada(contexto)
    }

    private const val AVISADA = "avisada"
}
