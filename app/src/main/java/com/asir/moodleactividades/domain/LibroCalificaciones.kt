package com.asir.moodleactividades.domain

/** Lo que enseña al alumno el libro de calificaciones de un curso, actividad a actividad. */
data class LibroCurso(
    /** Por módulo e instancia: «assign-12», «quiz-81». */
    val entradas: Map<String, EntradaLibro>
) {
    fun de(modulo: String, instancia: Long): EntradaLibro? = entradas[clave(modulo, instancia)]

    companion object {
        fun clave(modulo: String, instancia: Long) = "$modulo-$instancia"
    }
}

data class EntradaLibro(
    /** La nota tal como la enseña el libro; null si no enseña ninguna. */
    val nota: String?,
    /** El profesor la tiene oculta, para siempre o hasta una fecha. */
    val oculta: Boolean
)

object NotaOculta {

    /**
     * La nota de una actividad está oculta para el alumno cuando, con el libro del curso leído:
     * - el libro la marca como oculta (las «ocultas hasta una fecha» se listan así);
     * - el libro ni la lista, y la actividad se califica: con la configuración por defecto de
     *   Moodle, una nota oculta del todo no sale en el libro del alumno, ni siquiera con «-»;
     * - el libro la lista sin nota, pero la app la conoce por otra vía (la propia actividad) o
     *   de cuando aún se veía.
     *
     * Sin libro, porque el centro no lo abre o no respondió, no se puede saber y no se marca.
     */
    fun es(nota: String?, libro: LibroCurso?, entrada: EntradaLibro?, calificable: Boolean = true): Boolean = when {
        libro == null -> false
        entrada == null -> calificable
        entrada.oculta -> true
        else -> !nota.isNullOrBlank() && entrada.nota == null
    }
}
