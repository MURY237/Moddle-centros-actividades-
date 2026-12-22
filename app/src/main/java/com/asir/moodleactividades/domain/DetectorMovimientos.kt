package com.asir.moodleactividades.domain

import kotlin.math.abs

/**
 * Qué ha cambiado en Moodle entre dos consultas: notas nuevas o corregidas, comentarios,
 * actividades que aparecen o desaparecen, plazos que se mueven y entregas que se registran o
 * se reabren. Va aparte del trabajo de fondo y de las pantallas para que sea lógica pura y
 * los tests puedan cubrirla, y para que las dos detecten lo mismo.
 *
 * La regla de oro: sin una consulta anterior con la que comparar no hay movimientos. En la
 * primera carga todo parecería nuevo y se avisaría del curso entero de golpe.
 */
object DetectorMovimientos {

    /** Más que esto a la vez en una asignatura se cuenta en un solo movimiento. */
    const val MAX_SUELTAS = 4

    private val CON_ENTREGA = setOf(TipoActividad.TAREA, TipoActividad.CUESTIONARIO)

    private val POR_PLAZO = compareBy<Actividad>({ it.fechaLimite ?: Long.MAX_VALUE }, { it.nombre })

    /**
     * [cuestionariosAntes] y [cuestionariosAhora] dicen si cada carga leyó los cuestionarios
     * por su API o, porque el centro no la abre, del calendario, con otros identificadores.
     */
    fun deActividades(
        antes: List<Actividad>?,
        ahora: List<Actividad>,
        cuestionariosAntes: Boolean,
        cuestionariosAhora: Boolean,
        momento: Long
    ): List<Movimiento> {
        // Una copia vacía también vale como «no hay con qué comparar»: si el centro contestó
        // una vez con la lista en blanco, a la siguiente todo saldría como nuevo.
        if (antes.isNullOrEmpty()) return emptyList()

        // Los cuestionarios solo se comparan si las dos cargas los leyeron igual: el día que
        // se pasa del calendario a la API no son nuevos, es que antes no se veían.
        val mismosCuestionarios = cuestionariosAntes == cuestionariosAhora
        val comparable = { actividad: Actividad ->
            actividad.tipo != TipoActividad.CUESTIONARIO || mismosCuestionarios
        }
        val previas = antes.filter(comparable).associateBy { it.clave }
        val actuales = ahora.filter(comparable).associateBy { it.clave }

        val nuevas = actuales.values.filter { it.clave !in previas }
        // El calendario solo trae lo pendiente dentro de unas fechas: que algo salga de él no
        // es que se haya retirado. Tampoco un cuestionario del calendario, que se va al hacerlo.
        val retiradas = previas.values.filter { previa ->
            previa.clave !in actuales &&
                previa.tipo in CON_ENTREGA &&
                (previa.tipo == TipoActividad.TAREA || cuestionariosAhora)
        }
        val cambios = actuales.values.flatMap { actual ->
            previas[actual.clave]?.let { cambiosDe(it, actual, momento, cuestionariosAhora) }.orEmpty()
        }

        return agrupar(nuevas.sortedWith(POR_PLAZO), TipoMovimiento.ACTIVIDAD_NUEVA, momento) +
            agrupar(retiradas.sortedWith(POR_PLAZO), TipoMovimiento.ACTIVIDAD_RETIRADA, momento) +
            cambios
    }

    /**
     * [legado] es una copia anterior de una versión que no apuntaba de dónde salía cada
     * asignatura ni los comentarios: se compara como entonces, solo lo que ya estaba.
     * [veredicto] decide si la nota aprueba, con lo que el alumno haya corregido a mano.
     */
    fun deNotas(
        antes: List<NotasDeCurso>?,
        ahora: List<NotasDeCurso>,
        momento: Long,
        legado: Boolean = false,
        veredicto: (Calificacion) -> Boolean? = { Aprobado.evaluar(it).aprobada }
    ): List<Movimiento> {
        if (antes == null) return emptyList()
        val previos = antes.associateBy { it.curso }
        // Una asignatura que no estaba (recién matriculada) tampoco tiene con qué compararse.
        return ahora.flatMap { curso ->
            previos[curso.curso]?.let { deCurso(it, curso, momento, legado, veredicto) }.orEmpty()
        }
    }

    /**
     * Lo que se guarda como copia para la próxima comparación. Una asignatura cuyo libro no
     * ha respondido esta vez conserva la última versión leída del libro: si se guardara la
     * deducida de las actividades, las dos comparaciones siguientes no valdrían y una nota
     * publicada entretanto no se avisaría nunca.
     */
    fun copiaAGuardar(anterior: List<NotasDeCurso>?, ahora: List<NotasDeCurso>): List<NotasDeCurso> {
        val previos = anterior.orEmpty().associateBy { it.curso }
        return ahora.map { curso ->
            val previo = previos[curso.curso]
            if (!curso.delLibro && previo?.delLibro == true) previo else curso
        }
    }

    /** Con cifras se comparan los valores: «8,5» y «8,50» son la misma nota. */
    fun distintas(una: String, otra: String): Boolean {
        val a = Aprobado.valorDe(una)
        val b = Aprobado.valorDe(otra)
        return if (a != null && b != null) abs(a - b) > 0.0001 else !una.trim().equals(otra.trim(), ignoreCase = true)
    }

    // ------------------------------------------------------------------ actividades

    private fun cambiosDe(
        previa: Actividad,
        actual: Actividad,
        momento: Long,
        cuestionariosPorApi: Boolean
    ): List<Movimiento> {
        val cambios = mutableListOf<Movimiento>()
        // Hasta la 2.11 no se leían ni las prórrogas ni el cmid: que la copia de entonces tenga
        // otro plazo no quiere decir que el profesor lo haya ampliado ahora.
        val prorrogaSinLeer = previa.cmid == 0L && actual.prorroga != null
        if (previa.fechaLimite != actual.fechaLimite && !prorrogaSinLeer) {
            cambios += deActividad(actual, TipoMovimiento.PLAZO_CAMBIADO, momento)
                .copy(fechaAntes = previa.fechaLimite)
        }
        cambioDeEntrega(previa, actual, cuestionariosPorApi)?.let {
            cambios += deActividad(actual, it, momento)
        }
        return cambios
    }

    private fun cambioDeEntrega(previa: Actividad, actual: Actividad, cuestionariosPorApi: Boolean): TipoMovimiento? {
        val antes = previa.estado == EstadoActividad.ENTREGADA
        val ahora = actual.estado == EstadoActividad.ENTREGADA
        if (antes == ahora) return null

        val fiable = when (actual.tipo) {
            // El de un cuestionario sale de sus intentos; el del calendario solo mira la fecha.
            TipoActividad.CUESTIONARIO -> cuestionariosPorApi
            // El de una tarea con nota se deduce de la nota, y un fallo al leerla lo cambia
            // sin que en Moodle haya pasado nada. El de una sin nota es lo que dice Moodle.
            TipoActividad.TAREA -> previa.nota.isNullOrBlank() && actual.nota.isNullOrBlank()
            else -> false
        }
        if (!fiable) return null
        return if (ahora) TipoMovimiento.ENTREGA_REGISTRADA else TipoMovimiento.ENTREGA_REABIERTA
    }

    private fun agrupar(actividades: List<Actividad>, tipo: TipoMovimiento, momento: Long): List<Movimiento> =
        actividades.groupBy { it.curso }.flatMap { (curso, suyas) ->
            if (suyas.size <= MAX_SUELTAS) {
                suyas.map { actividad ->
                    deActividad(actividad, tipo, momento).let {
                        // Lo retirado ya no tiene página a la que llevar.
                        if (tipo == TipoMovimiento.ACTIVIDAD_RETIRADA) it.copy(url = null) else it
                    }
                }
            } else {
                listOf(
                    Movimiento(
                        momento = momento,
                        tipo = tipo,
                        curso = curso,
                        nombre = "${suyas.size} actividades",
                        cantidad = suyas.size,
                        incluidas = suyas.map { it.nombre }
                    )
                )
            }
        }

    private fun deActividad(actividad: Actividad, tipo: TipoMovimiento, momento: Long) = Movimiento(
        momento = momento,
        tipo = tipo,
        curso = actividad.curso,
        nombre = actividad.nombre,
        tipoActividad = actividad.tipo,
        fechaDespues = actividad.fechaLimite,
        url = actividad.url,
        claveActividad = actividad.clave
    )

    // ------------------------------------------------------------------ notas

    private fun deCurso(
        previo: NotasDeCurso,
        curso: NotasDeCurso,
        momento: Long,
        legado: Boolean,
        veredicto: (Calificacion) -> Boolean?
    ): List<Movimiento> {
        // Del libro una vez y de las actividades la otra no se comparan: lo que falta en la
        // deducida sigue en Moodle, y lo que aparece no es nuevo.
        if (!legado && previo.delLibro != curso.delLibro) return emptyList()
        // Lo que aparece ya con nota (un examen que el profesor crea y califica de una vez)
        // solo es nuevo si el libro respondió las dos veces: si no, es que antes no se veía.
        val valenLasNuevas = !legado && previo.delLibro && curso.delLibro

        val previas = previo.calificaciones.filterNot { it.esTotalDelCurso }.groupBy(::identidad)
        val sueltos = curso.calificaciones
            .filterNot { it.esTotalDelCurso }
            .groupBy(::identidad)
            .flatMap { (id, actuales) -> emparejar(previas[id].orEmpty(), actuales) }
            .mapNotNull { (anterior, actual) ->
                val tipo = when {
                    anterior != null -> comparar(anterior, actual, comentarios = !legado)
                    valenLasNuevas && actual.calificada -> TipoMovimiento.NOTA_NUEVA
                    else -> null
                }
                tipo?.let { deCalificacion(it, anterior, actual, momento, veredicto) }
            }

        // El total se mueve con cada nota: va dentro de ellas, y solo suelto si cambia sin
        // que cambie ninguna (una nota oculta, un cambio de ponderación…).
        val totalAntes = previo.total?.nota?.takeIf { it.isNotBlank() }
        val totalAhora = curso.total?.nota?.takeIf { it.isNotBlank() }
        if (totalAntes == null || totalAhora == null || !distintas(totalAntes, totalAhora)) return sueltos
        if (sueltos.isNotEmpty()) return sueltos.map { it.copy(totalAntes = totalAntes, totalDespues = totalAhora) }
        return listOf(
            Movimiento(
                momento = momento,
                tipo = TipoMovimiento.TOTAL_CAMBIADO,
                curso = curso.curso,
                nombre = curso.total?.nombre ?: "Total del curso",
                totalAntes = totalAntes,
                totalDespues = totalAhora,
                notaMaxima = curso.total?.notaMaxima?.takeIf { it > 0 },
                url = curso.total?.url
            )
        )
    }

    /**
     * Qué calificación es cada una. El nombre no basta: una asignatura puede tener dos con el
     * mismo («Examen UD2» como tarea para subirlo y como nota del examen), y emparejar la que
     * no tiene nota con la que sí daba una «Nota retirada» en cada comprobación. El enlace
     * lleva el identificador de la actividad en Moodle; sin enlace, el tipo y el nombre.
     */
    private fun identidad(calificacion: Calificacion): String =
        calificacion.url?.takeIf { it.isNotBlank() }
            ?: "${calificacion.tipo.name}|${calificacion.nombre.trim()}"

    /**
     * Empareja las calificaciones de antes y de ahora con la misma identidad. Casi siempre hay
     * una de cada; si aun así se repiten, primero se apartan las que no han cambiado y el resto
     * se empareja en orden, para que dos iguales no se comparen cruzadas. Lo que queda sin
     * pareja ahora ha aparecido (antes = null); lo que queda sin pareja de antes se ignora.
     */
    private fun emparejar(
        antes: List<Calificacion>,
        ahora: List<Calificacion>
    ): List<Pair<Calificacion?, Calificacion>> {
        if (antes.size == 1 && ahora.size == 1) return listOf(antes.single() to ahora.single())
        val libres = antes.toMutableList()
        val cambiadas = ahora.filter { actual ->
            val igual = libres.indexOfFirst { sinCambios(it, actual) }
            if (igual >= 0) libres.removeAt(igual)
            igual < 0
        }
        return cambiadas.map { actual -> libres.removeFirstOrNull() to actual }
    }

    private fun sinCambios(una: Calificacion, otra: Calificacion): Boolean =
        una.calificada == otra.calificada &&
            (!una.calificada || !distintas(una.nota, otra.nota)) &&
            una.oculta == otra.oculta &&
            una.comentario == otra.comentario

    private fun comparar(anterior: Calificacion, actual: Calificacion, comentarios: Boolean): TipoMovimiento? {
        val comentarioNuevo = comentarios && actual.comentario.isNotBlank() &&
            actual.comentario != anterior.comentario
        return when {
            // Un comentario sin nota también cuenta: «revisa el apartado 3» es una corrección.
            !anterior.calificada && !actual.calificada ->
                if (comentarioNuevo) TipoMovimiento.COMENTARIO else null

            !anterior.calificada -> TipoMovimiento.NOTA_NUEVA
            !actual.calificada -> when {
                actual.oculta && !anterior.oculta -> TipoMovimiento.NOTA_OCULTADA
                // Una nota oculta se conoce por la actividad, y la actividad puede perderla por
                // un fallo al leerla: que deje de saberse no es que el profesor la quite.
                !anterior.oculta && !actual.oculta -> TipoMovimiento.NOTA_RETIRADA
                else -> null
            }

            anterior.oculta && !actual.oculta -> TipoMovimiento.NOTA_PUBLICADA
            distintas(anterior.nota, actual.nota) -> TipoMovimiento.NOTA_CAMBIADA
            !anterior.oculta && actual.oculta -> TipoMovimiento.NOTA_OCULTADA
            comentarioNuevo -> TipoMovimiento.COMENTARIO
            else -> null
        }
    }

    private fun deCalificacion(
        tipo: TipoMovimiento,
        anterior: Calificacion?,
        actual: Calificacion,
        momento: Long,
        veredicto: (Calificacion) -> Boolean?
    ): Movimiento {
        val previa = anterior?.nota?.takeIf { anterior.calificada }
        val notaAntes = when (tipo) {
            TipoMovimiento.NOTA_CAMBIADA, TipoMovimiento.NOTA_RETIRADA, TipoMovimiento.NOTA_OCULTADA -> previa
            // Publicada con la misma nota que se conocía: el antes no aporta nada.
            TipoMovimiento.NOTA_PUBLICADA -> previa?.takeIf { distintas(it, actual.nota) }
            else -> null
        }
        val conNota = actual.calificada && tipo != TipoMovimiento.NOTA_OCULTADA
        return Movimiento(
            momento = momento,
            tipo = tipo,
            curso = actual.curso,
            nombre = actual.nombre,
            tipoActividad = actual.tipo,
            notaAntes = notaAntes,
            notaDespues = actual.nota.takeIf { actual.calificada },
            notaMaxima = actual.notaMaxima.takeIf { it > 0 },
            oculta = actual.oculta,
            aprobada = if (conNota) veredicto(actual) else null,
            comentario = actual.comentario.takeIf { it.isNotBlank() },
            url = actual.url,
            claveNota = actual.identidad
        )
    }
}
