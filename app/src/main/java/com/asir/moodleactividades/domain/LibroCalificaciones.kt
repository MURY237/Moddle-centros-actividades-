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
     * Una nota que la app conoce está oculta si el libro la marca así, o si el libro de ese
     * curso ha respondido sin enseñarla: la app la sabe por otra vía (la propia tarea o el
     * cuestionario) o de cuando aún se veía, pero en Moodle el alumno no la ve.
     *
     * Sin libro, porque el centro no lo abre o no respondió, no se puede saber y no se marca.
     */
    fun es(nota: String?, libro: LibroCurso?, entrada: EntradaLibro?): Boolean =
        !nota.isNullOrBlank() && libro != null && (entrada?.oculta == true || entrada?.nota == null)
}
