package com.asir.moodleactividades.domain

/** Una nota llevada a una escala de 10, para poder compararlas: un 1,80 sobre 2 es un 9. */
data class NotaSobreDiez(val calificacion: Calificacion, val valor: Double)

data class EstadisticaCurso(
    /** Las que son una cifra, por fecha. Un «Apto» no se puede promediar. */
    val notas: List<NotaSobreDiez> = emptyList(),
    /** Evaluables que siguen sin nota: es lo que queda por jugar. */
    val porCalificar: Int = 0
) {
    /**
     * Las que cuentan. Una oculta puede cambiar hasta que se publique, y Moodle tampoco la
     * mete en su total: se ve en la gráfica, pero no en la media.
     */
    val visibles: List<NotaSobreDiez> get() = notas.filterNot { it.calificacion.oculta }

    val ocultas: Int get() = notas.size - visibles.size

    val media: Double? get() = visibles.takeIf { it.isNotEmpty() }?.map { it.valor }?.average()

    val mejor: NotaSobreDiez? get() = visibles.maxByOrNull { it.valor }
    val peor: NotaSobreDiez? get() = visibles.minByOrNull { it.valor }
}

/** Qué media hace falta en lo que queda para llegar a un objetivo. */
sealed interface NotaNecesaria {
    /** Sacando de media [media] se llega justo. */
    data class Hace(val media: Double) : NotaNecesaria

    /** Se llega aunque lo que quede sea un cero. */
    data object YaLoTienes : NotaNecesaria

    /** Ni con un 10 en todo: se quedaría en [maxima]. */
    data class NoLlega(val maxima: Double) : NotaNecesaria

    /** Sin notas todavía, o sin nada por calificar, no hay cuenta que hacer. */
    data object SinCuenta : NotaNecesaria
}

object EstadisticasNotas {

    fun de(curso: NotasDeCurso, ajustes: Map<String, AjusteNota> = emptyMap()): EstadisticaCurso = EstadisticaCurso(
        notas = curso.calificaciones
            .filter { it.calificada }
            .mapNotNull { calificacion ->
                sobreDiez(calificacion, ajustes[calificacion.clave])?.let { NotaSobreDiez(calificacion, it) }
            }
            // Las que no tienen fecha, delante: no se sabe cuándo fueron, pero ya han pasado.
            .sortedBy { it.calificacion.fecha ?: 0L },
        porCalificar = curso.calificaciones.count { !it.calificada && !it.oculta }
    )

    /**
     * Null si no es una cifra o no se sabe sobre cuánto es. El porcentaje de Moodle manda
     * porque ya tiene en cuenta el mínimo, que no siempre es cero; lo que haya corregido el
     * alumno, por encima de todo.
     */
    fun sobreDiez(calificacion: Calificacion, ajuste: AjusteNota? = null): Double? {
        val valor = Aprobado.valorDe(calificacion.nota) ?: return null
        val maximaPropia = ajuste?.notaMaxima?.takeIf { it > 0 }
        val nota = if (maximaPropia != null) {
            valor / maximaPropia * 10
        } else {
            Aprobado.valorDe(calificacion.porcentaje)?.let { it / 10 }
                ?: Aprobado.evaluar(calificacion, ajuste).notaMaxima?.takeIf { it > 0 }?.let { valor / it * 10 }
        }
        return nota?.coerceIn(0.0, 10.0)
    }

    /** La cuenta supone que todo vale lo mismo: Moodle no dice cuánto pesará lo que falta. */
    fun necesaria(estadistica: EstadisticaCurso, objetivo: Double, quedan: Int): NotaNecesaria {
        val media = estadistica.media ?: return NotaNecesaria.SinCuenta
        if (quedan <= 0) return NotaNecesaria.SinCuenta
        val hechas = estadistica.visibles.size
        val hace = (objetivo * (hechas + quedan) - media * hechas) / quedan
        return when {
            hace <= 0 -> NotaNecesaria.YaLoTienes
            hace > 10 -> NotaNecesaria.NoLlega((media * hechas + 10.0 * quedan) / (hechas + quedan))
            else -> NotaNecesaria.Hace(hace)
        }
    }

    /** Las últimas que ha puesto el profesorado, de todas las asignaturas. */
    fun ultimas(cursos: List<NotasDeCurso>, cuantas: Int): List<Calificacion> =
        cursos.flatMap { it.calificaciones }
            .filter { it.calificada && it.fecha != null }
            .sortedByDescending { it.fecha }
            .take(cuantas)
}
