package com.asir.moodleactividades.domain

/**
 * Las notas que la app conoce por las propias actividades (tareas y exámenes tipo test) y
 * que el libro de calificaciones no enseña: porque el profesor la tiene oculta, porque aún
 * no la ha publicado o porque el centro no deja leer el libro.
 */
object NotasDeActividades {

    private val TIPOS_CON_NOTA = setOf(TipoActividad.TAREA, TipoActividad.CUESTIONARIO)

    fun comoCalificacion(actividad: Actividad) = Calificacion(
        curso = actividad.curso,
        nombre = actividad.nombre,
        nota = actividad.nota.orEmpty(),
        porcentaje = "",
        // Sin el libro de calificaciones, la actividad es lo único que dice sobre cuánto
        // es: sin esto, un 1,80 sobre 2 se daba por suspenso.
        notaMaxima = actividad.notaMaxima ?: 0.0,
        esTotalDelCurso = false,
        tipo = actividad.tipo,
        fecha = actividad.fechaLimite,
        url = actividad.url,
        oculta = actividad.notaOculta
    )

    /**
     * Completa lo leído del libro con lo que se sabe por las actividades:
     * - Una calificación que el libro trae sin nota se rellena con la de su actividad, y queda
     *   como oculta: si el libro no la enseña, en Moodle no se ve.
     * - Un cuestionario con nota que falta en el libro se añade, y cualquier actividad oculta
     *   también, con nota o sin ella: con la configuración por defecto, Moodle no lista al
     *   alumno las notas ocultas, y así al menos se sabe que están.
     *
     * Una actividad se reconoce por su enlace o, si el libro no lo trae, por tipo y nombre.
     * Aplicarlo dos veces no duplica nada.
     */
    fun completar(cursos: List<NotasDeCurso>, actividades: List<Actividad>): List<NotasDeCurso> {
        // Con nota o, aunque no se sepa cuál, oculta: también tiene que salir, en morado.
        val porCurso = actividades
            .filter { it.tipo in TIPOS_CON_NOTA && (!it.nota.isNullOrBlank() || it.notaOculta) }
            .groupBy { it.curso }
        if (porCurso.isEmpty()) return cursos

        val presentes = cursos.mapTo(mutableSetOf()) { it.curso }
        // Una asignatura cuyas únicas notas son de actividades no sale del libro.
        val nuevas = porCurso
            .filter { (curso, suyas) -> curso.isNotBlank() && curso !in presentes && suyas.any(::seAnade) }
            .map { (curso, _) -> NotasDeCurso(curso = curso, total = null, calificaciones = emptyList()) }

        return (cursos + nuevas).map { curso ->
            val conNota = porCurso[curso.curso].orEmpty()
            if (conNota.isEmpty()) return@map curso

            val usadas = mutableSetOf<Actividad>()
            val rellenas = curso.calificaciones.map { calificacion ->
                val propia = conNota.firstOrNull { it.mismaQue(calificacion) } ?: return@map calificacion
                usadas += propia
                if (calificacion.calificada) {
                    calificacion
                } else {
                    calificacion.copy(
                        nota = propia.nota.orEmpty(),
                        notaMaxima = calificacion.notaMaxima.takeIf { it > 0 } ?: propia.notaMaxima ?: 0.0,
                        oculta = true
                    )
                }
            }
            val faltan = conNota.filter { it !in usadas && seAnade(it) }.map(::comoCalificacion)
            if (faltan.isEmpty() && rellenas == curso.calificaciones) {
                curso
            } else {
                curso.copy(
                    calificaciones = (rellenas + faltan)
                        .sortedWith(compareByDescending<Calificacion> { it.fecha ?: Long.MIN_VALUE }.thenBy { it.nombre })
                )
            }
        }
    }

    private fun seAnade(actividad: Actividad): Boolean =
        actividad.tipo == TipoActividad.CUESTIONARIO || actividad.notaOculta

    private fun Actividad.mismaQue(calificacion: Calificacion): Boolean =
        if (!calificacion.url.isNullOrBlank()) {
            calificacion.url == url
        } else {
            calificacion.tipo == tipo && calificacion.nombre.trim() == nombre.trim()
        }
}
