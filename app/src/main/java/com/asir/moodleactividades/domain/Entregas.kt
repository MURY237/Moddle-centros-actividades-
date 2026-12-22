package com.asir.moodleactividades.domain

/**
 * Lo que consta en Moodle de una tarea al abrir su ficha: qué se ha entregado y qué ha devuelto
 * el profesor. No va con la lista: son muchos datos para leerlos de todas las tareas cada vez.
 */
data class DetalleEntrega(
    /** Cuándo se entregó o se guardó por última vez; null si no hay nada entregado. */
    val momento: Long? = null,
    /** Guardada, pero sin enviar: para Moodle es como no haber entregado. */
    val borrador: Boolean = false,
    /** Si se ha entregado más de una vez, la última. */
    val intento: Int = 1,
    val ficheros: List<Adjunto> = emptyList(),
    /** HTML: las tareas en las que se escribe la respuesta en vez de subir un fichero. */
    val texto: String = "",
    val corregida: Long? = null,
    /** HTML. */
    val comentario: String = "",
    /** Los ficheros que devuelve el profesor, con el PDF anotado incluido. */
    val devueltos: List<Adjunto> = emptyList()
) {
    val vacio: Boolean
        get() = momento == null && ficheros.isEmpty() && texto.isBlank() &&
            comentario.isBlank() && devueltos.isEmpty()
}

/** Un intento de un cuestionario. */
data class IntentoCuestionario(val numero: Int, val estado: String, val inicio: Long, val fin: Long?) {
    val terminado: Boolean get() = estado.equals("finished", ignoreCase = true)

    /** Lo que se tardó, en segundos. */
    val tardanza: Long? get() = fin?.takeIf { inicio in 1..it }?.let { it - inicio }
}
