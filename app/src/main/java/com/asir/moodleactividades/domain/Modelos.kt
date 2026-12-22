package com.asir.moodleactividades.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

enum class EstadoActividad(val etiqueta: String) {
    PENDIENTE("Pendiente"),
    ENTREGADA("Entregada"),
    NO_ENTREGADA("No entregada")
}

enum class TipoActividad(val etiqueta: String) {
    TAREA("Tarea"),
    CUESTIONARIO("Cuestionario"),
    FORO("Foro"),
    OTRA("Actividad")
}

enum class GrupoPlazo(val etiqueta: String) {
    VENCIDA("Plazo vencido"),
    HOY("Hoy"),
    ESTA_SEMANA("Próximos 7 días"),
    ESTE_MES("Próximos 30 días"),
    MAS_ADELANTE("Más adelante"),
    SIN_FECHA("Sin fecha límite")
}

enum class FiltroEstado(val etiqueta: String) {
    PENDIENTES("Pendientes"),
    NO_ENTREGADAS("Sin entregar"),
    ENTREGADAS("Entregadas"),
    TODAS("Todas")
}

@Serializable
data class Adjunto(
    val nombre: String,
    val url: String,
    val tamano: Long = 0,
    val tipo: String = ""
)

@Serializable
data class Actividad(
    val id: Long,
    val nombre: String,
    val curso: String,
    val tipo: TipoActividad,
    val fechaLimite: Long?,
    val estado: EstadoActividad,
    val calificada: Boolean,
    val url: String?,
    val nota: String? = null,
    val descripcion: String = "",
    val adjuntos: List<Adjunto> = emptyList(),
    /** Sobre cuánto es la tarea, cuando Moodle lo dice. */
    val notaMaxima: Double? = null,
    /** La nota se conoce, pero en el libro de calificaciones de Moodle está oculta. */
    val notaOculta: Boolean = false,
    /** El identificador de la actividad dentro del curso, el mismo que lleva su enlace. */
    val cmid: Long = 0,
    val idCurso: Long = 0,
    /** Desde cuándo se puede hacer o entregar. */
    val apertura: Long? = null,
    /** Hasta cuándo se admite con retraso, si es después del plazo. */
    val cierre: Long? = null,
    /** El plazo propio de este alumno, si el profesor se lo ha ampliado. */
    val prorroga: Long? = null,
    /** Cuestionarios: cuánto dura, en segundos, y cuántas veces se puede hacer; 0 es sin límite. */
    val duracion: Long = 0,
    val intentos: Int = 0,
    /**
     * El alumno la ha dado por entregada aunque Moodle no lo sepa: un examen que solo tiene
     * nota no tiene nada que subir. No se guarda en la copia: se aplica al leerla.
     */
    @Transient val marcadaEntregada: Boolean = false
) {
    /** El id de una tarea puede coincidir con el de un evento: la clave lleva el tipo. */
    val clave: String get() = "${tipo.name}-$id"

    val tieneDetalle: Boolean get() = descripcion.isNotBlank() || adjuntos.isNotEmpty()
}

@Serializable
data class Calificacion(
    val curso: String,
    val nombre: String,
    val nota: String,
    val porcentaje: String,
    val notaMaxima: Double,
    val esTotalDelCurso: Boolean,
    val tipo: TipoActividad,
    val fecha: Long? = null,
    val url: String? = null,
    /**
     * Moodle no se la enseña al alumno: el profesor la tiene oculta o aún no la ha publicado
     * en el libro de calificaciones. Puede tener nota igualmente, si la app la conoce por la
     * propia actividad.
     */
    val oculta: Boolean = false,
    /** Lo que ha escrito el profesor al corregir, en texto plano; vacío si no hay nada. */
    val comentario: String = ""
) {
    val calificada: Boolean get() = nota.isNotBlank()

    /** Dónde está y cómo se llama. Puede repetirse: el examen y la tarea para subirlo. */
    val clave: String get() = "$curso|$nombre"

    /** Cuál es exactamente: su enlace lleva el identificador de Moodle. Sin enlace, [clave]. */
    val identidad: String get() = url?.takeIf { it.isNotBlank() } ?: clave
}

@Serializable
data class NotasDeCurso(
    val curso: String,
    val total: Calificacion?,
    val calificaciones: List<Calificacion>,
    /**
     * La lista sale del libro de calificaciones de Moodle, que ha respondido en esta consulta.
     * Si no, se ha deducido de las actividades, y lo que falte en ella no ha desaparecido de
     * Moodle: comparar una con otra daría por nuevas o retiradas notas que siguen igual.
     */
    val delLibro: Boolean = false
) {
    val calificadas: Int get() = calificaciones.count { it.calificada }

    /** Lo que decide qué asignatura va primero: su actividad más reciente. */
    val fechaMasReciente: Long
        get() = calificaciones.mapNotNull { it.fecha }.maxOrNull() ?: 0L
}

enum class FiltroNotas(val etiqueta: String) {
    TODAS("Todas"),
    CALIFICADAS("Con nota"),
    SIN_CALIFICAR("Sin calificar")
}

data class ResumenActividades(
    val pendientes: Int,
    val entregadas: Int,
    val noEntregadas: Int
)

object PlazoTarea {

    /**
     * El plazo que de verdad tiene el alumno: el de la tarea o, si el profesor le ha dado más
     * tiempo, el suyo. Una prórroga anterior al plazo no lo acorta.
     */
    fun efectivo(plazo: Long, prorroga: Long?): Long? {
        if (plazo <= 0) return prorroga?.takeIf { it > 0 }
        return maxOf(plazo, prorroga ?: 0L)
    }
}
