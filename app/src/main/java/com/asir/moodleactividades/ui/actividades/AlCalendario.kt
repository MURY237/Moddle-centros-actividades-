package com.asir.moodleactividades.ui.actividades

import android.content.Intent
import android.provider.CalendarContract
import com.asir.moodleactividades.domain.Actividad
import com.asir.moodleactividades.domain.TipoActividad

/**
 * Apuntar una entrega en el calendario del móvil. Lo hace la app de calendario, con el evento
 * ya relleno: así no hace falta pedir permiso para leer ni tocar el calendario de nadie.
 */
object AlCalendario {

    private const val MEDIA_HORA = 30 * 60L

    fun evento(actividad: Actividad): Intent? {
        val limite = actividad.fechaLimite?.takeIf { it > 0 } ?: return null
        val que = if (actividad.tipo == TipoActividad.CUESTIONARIO) "Cuestionario" else "Entrega"
        return Intent(Intent.ACTION_INSERT)
            .setData(CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, "$que: ${actividad.nombre}")
            .putExtra(CalendarContract.Events.DESCRIPTION, listOfNotNull(actividad.curso, actividad.url).joinToString("\n"))
            // Acaba cuando vence: lo que importa en el calendario es la hora límite.
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, (limite - MEDIA_HORA) * 1000)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, limite * 1000)
    }
}
