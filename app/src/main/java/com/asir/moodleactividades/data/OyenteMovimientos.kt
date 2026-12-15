package com.asir.moodleactividades.data

import com.asir.moodleactividades.domain.NotasDeCurso

/**
 * Quien quiere enterarse de lo que cambia en Moodle cada vez que se consulta, sea desde la
 * pantalla o desde el trabajo de fondo. Recibe la copia anterior antes de que se sobrescriba:
 * si no, un refresco en pantalla se «comía» la novedad y la notificación no llegaba nunca.
 */
interface OyenteMovimientos {

    /** [antes] es null en la primera carga: entonces no hay con qué comparar. */
    fun actividades(antes: Instantanea?, ahora: Instantanea)

    fun notas(antes: InstantaneaNotas?, ahora: List<NotasDeCurso>, momento: Long)
}
