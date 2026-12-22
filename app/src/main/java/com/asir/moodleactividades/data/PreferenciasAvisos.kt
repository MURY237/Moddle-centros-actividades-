package com.asir.moodleactividades.data

import android.content.Context

data class AjustesAvisos(
    val avisarEntregas: Boolean = true,
    val antelacionHoras: Int = 48,
    val comprobacionesDiarias: Int = 4,
    val horaPreferida: Int = 8,
    val avisarNuevas: Boolean = true,
    val avisarNotas: Boolean = true,
    /** Mensajes y exámenes nuevos de los grupos, con la app cerrada. */
    val avisarGrupos: Boolean = true,
    /** Plazos que se mueven, entregas que vuelven a estar pendientes, actividades retiradas. */
    val avisarCambios: Boolean = true,
    /**
     * Cada cuánto se mira solo el libro de calificaciones, que es rápido, para avisar de una
     * nota sin esperar a la comprobación completa. 0: solo con la completa.
     */
    val minutosNotas: Int = 60,
    /** Lo que se publica en el foro de avisos de cada asignatura. Va con las notas. */
    val avisarAnuncios: Boolean = true,
    /** Apuntes y demás materiales, nuevos o cambiados. Va con la comprobación completa. */
    val avisarMaterial: Boolean = true
) {
    /** Hay algo que comprobar en segundo plano con la cuenta de Moodle. */
    val algunoDeMoodle: Boolean
        get() = avisarEntregas || avisarNuevas || avisarCambios || avisarMaterial || algunoRapido

    /** Lo que se mira a menudo, porque son pocas peticiones: notas y anuncios. */
    val algunoRapido: Boolean get() = avisarNotas || avisarAnuncios

    val horasEntreComprobaciones: Long
        get() = (24L / comprobacionesDiarias.coerceIn(1, 24)).coerceAtLeast(1L)

    val antelacionSegundos: Long get() = antelacionHoras * 3600L

    companion object {
        val ANTELACIONES = listOf(6, 12, 24, 48, 72, 168)
        val FRECUENCIAS = listOf(1, 2, 4, 6, 12, 24)
        val MINUTOS_NOTAS = listOf(30, 60, 120, 0)

        fun etiquetaMinutosNotas(minutos: Int): String = when {
            minutos <= 0 -> "Solo con las demás"
            minutos < 60 -> "Cada $minutos min"
            minutos == 60 -> "Cada hora"
            else -> "Cada ${minutos / 60} horas"
        }

        fun etiquetaAntelacion(horas: Int): String = when {
            horas < 24 -> "$horas horas antes"
            horas == 24 -> "1 día antes"
            horas % 168 == 0 -> "${horas / 168} semana antes"
            else -> "${horas / 24} días antes"
        }

        fun etiquetaFrecuencia(veces: Int): String = when {
            veces == 1 -> "1 vez al día"
            veces >= 24 -> "Cada hora"
            veces >= 12 -> "Cada ${24 / veces} horas"
            else -> "$veces veces al día"
        }

        fun etiquetaHora(hora: Int): String = "%02d:00".format(hora)
    }
}

class PreferenciasAvisos(contexto: Context) {

    private val prefs = contexto.applicationContext
        .getSharedPreferences("avisos", Context.MODE_PRIVATE)

    fun leer(): AjustesAvisos {
        val porDefecto = AjustesAvisos()
        return AjustesAvisos(
            avisarEntregas = prefs.getBoolean(ENTREGAS, porDefecto.avisarEntregas),
            antelacionHoras = prefs.getInt(ANTELACION, porDefecto.antelacionHoras),
            comprobacionesDiarias = prefs.getInt(FRECUENCIA, porDefecto.comprobacionesDiarias),
            horaPreferida = prefs.getInt(HORA, porDefecto.horaPreferida),
            avisarNuevas = prefs.getBoolean(NUEVAS, porDefecto.avisarNuevas),
            avisarNotas = prefs.getBoolean(NOTAS, porDefecto.avisarNotas),
            avisarGrupos = prefs.getBoolean(GRUPOS, porDefecto.avisarGrupos),
            avisarCambios = prefs.getBoolean(CAMBIOS, porDefecto.avisarCambios),
            minutosNotas = prefs.getInt(MINUTOS_NOTAS, porDefecto.minutosNotas),
            avisarAnuncios = prefs.getBoolean(ANUNCIOS, porDefecto.avisarAnuncios),
            avisarMaterial = prefs.getBoolean(MATERIAL, porDefecto.avisarMaterial)
        )
    }

    fun guardar(ajustes: AjustesAvisos) {
        prefs.edit()
            .putBoolean(ENTREGAS, ajustes.avisarEntregas)
            .putInt(ANTELACION, ajustes.antelacionHoras)
            .putInt(FRECUENCIA, ajustes.comprobacionesDiarias)
            .putInt(HORA, ajustes.horaPreferida)
            .putBoolean(NUEVAS, ajustes.avisarNuevas)
            .putBoolean(NOTAS, ajustes.avisarNotas)
            .putBoolean(GRUPOS, ajustes.avisarGrupos)
            .putBoolean(CAMBIOS, ajustes.avisarCambios)
            .putInt(MINUTOS_NOTAS, ajustes.minutosNotas)
            .putBoolean(ANUNCIOS, ajustes.avisarAnuncios)
            .putBoolean(MATERIAL, ajustes.avisarMaterial)
            .apply()
    }

    private companion object {
        const val ENTREGAS = "avisar_entregas"
        const val ANTELACION = "antelacion_horas"
        const val FRECUENCIA = "comprobaciones_diarias"
        const val HORA = "hora_preferida"
        const val NUEVAS = "avisar_nuevas"
        const val NOTAS = "avisar_notas"
        const val GRUPOS = "avisar_grupos"
        const val CAMBIOS = "avisar_cambios"
        const val MINUTOS_NOTAS = "minutos_notas"
        const val ANUNCIOS = "avisar_anuncios"
        const val MATERIAL = "avisar_material"
    }
}
