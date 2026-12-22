package com.asir.moodleactividades.domain

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Un apartado de la lista de tareas, con su rótulo. */
data class ApartadoTareas(val clave: String, val titulo: String, val actividades: List<Actividad>)

/** Qué enseña la lista de tareas con cada filtro y en qué orden. */
object ListaTareas {

    /**
     * Todavía se puede hacer: está en plazo, o el profesor la admite con retraso. Es lo que
     * se entiende por «pendiente», aunque para Moodle la segunda ya haya vencido.
     */
    fun porHacer(actividad: Actividad, ahora: Long): Boolean = when (actividad.estado) {
        EstadoActividad.PENDIENTE -> true
        EstadoActividad.NO_ENTREGADA -> admiteRetraso(actividad, ahora)
        EstadoActividad.ENTREGADA -> false
    }

    fun admiteRetraso(actividad: Actividad, ahora: Long): Boolean =
        actividad.estado == EstadoActividad.NO_ENTREGADA && (actividad.cierre ?: 0) > ahora

    fun encaja(actividad: Actividad, filtro: FiltroEstado, ahora: Long): Boolean = when (filtro) {
        FiltroEstado.TODAS -> true
        FiltroEstado.PENDIENTES -> porHacer(actividad, ahora)
        FiltroEstado.ENTREGADAS -> actividad.estado == EstadoActividad.ENTREGADA
        FiltroEstado.NO_ENTREGADAS -> actividad.estado == EstadoActividad.NO_ENTREGADA && !admiteRetraso(actividad, ahora)
    }

    /** Cuántas hay de cada, para el número que lleva cada filtro. */
    fun contar(actividades: List<Actividad>, ahora: Long): Map<FiltroEstado, Int> =
        FiltroEstado.entries.associateWith { filtro -> actividades.count { encaja(it, filtro, ahora) } }

    /**
     * Lo que queda por hacer, agrupado por lo que falta y con lo más próximo delante. Lo que
     * ya pasó, por meses y con lo último delante: ahí se busca hacia atrás.
     */
    fun apartados(
        actividades: List<Actividad>,
        filtro: FiltroEstado,
        ahora: Long,
        zona: ZoneId = ZoneId.systemDefault()
    ): List<ApartadoTareas> {
        val visibles = actividades.filter { encaja(it, filtro, ahora) }
        val (porHacer, resto) = visibles.partition { porHacer(it, ahora) }
        return porPlazo(porHacer, ahora, zona) + porMes(resto, ahora, zona)
    }

    private fun porPlazo(actividades: List<Actividad>, ahora: Long, zona: ZoneId): List<ApartadoTareas> {
        val (conRetraso, enPlazo) = actividades.partition { admiteRetraso(it, ahora) }
        val primero = conRetraso.sortedWith(compareBy({ it.cierre }, { it.nombre }))
            .takeIf { it.isNotEmpty() }
            ?.let { ApartadoTareas("CON_RETRASO", "Fuera de plazo, pero se admite", it) }
        val demas = enPlazo
            .sortedWith(compareBy({ it.fechaLimite ?: Long.MAX_VALUE }, { it.nombre }))
            .groupBy { Clasificador.grupo(it.fechaLimite, ahora, zona) }
            .toSortedMap(compareBy { it.ordinal })
            .map { (grupo, lista) -> ApartadoTareas(grupo.name, grupo.etiqueta, lista) }
        return listOfNotNull(primero) + demas
    }

    private fun porMes(actividades: List<Actividad>, ahora: Long, zona: ZoneId): List<ApartadoTareas> {
        val hoy = Instant.ofEpochSecond(ahora).atZone(zona).toLocalDate()
        val (conFecha, sinFecha) = actividades.partition { (it.fechaLimite ?: 0) > 0 }
        val meses = conFecha
            .sortedWith(compareByDescending<Actividad> { it.fechaLimite }.thenBy { it.nombre })
            .groupBy { YearMonth.from(Instant.ofEpochSecond(it.fechaLimite!!).atZone(zona)) }
            .map { (mes, lista) -> ApartadoTareas(mes.toString(), nombreDeMes(mes, hoy), lista) }
        val aparte = sinFecha.sortedBy { it.nombre }.takeIf { it.isNotEmpty() }
            ?.let { ApartadoTareas("HECHAS_SIN_FECHA", GrupoPlazo.SIN_FECHA.etiqueta, it) }
        return meses + listOfNotNull(aparte)
    }

    /** «Diciembre»; con el año solo si no es el de ahora. */
    fun nombreDeMes(mes: YearMonth, hoy: LocalDate): String =
        mes.format(if (mes.year == hoy.year) MES else MES_Y_ANO).replaceFirstChar { it.uppercase(ESPANOL) }

    private val ESPANOL = Locale.forLanguageTag("es-ES")
    private val MES = DateTimeFormatter.ofPattern("LLLL", ESPANOL)
    private val MES_Y_ANO = DateTimeFormatter.ofPattern("LLLL 'de' yyyy", ESPANOL)
}
