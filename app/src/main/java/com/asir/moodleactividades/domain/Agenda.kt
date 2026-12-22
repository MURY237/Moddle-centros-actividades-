package com.asir.moodleactividades.domain

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

/** Un examen apuntado en un grupo, con el nombre del grupo para saber de dónde sale. */
@Serializable
data class ExamenDeGrupo(val examen: Examen, val grupo: String)

/** Lo que cae un día: entregas de Moodle y exámenes apuntados en los grupos. */
data class DiaAgenda(
    val dia: LocalDate,
    val entregas: List<Actividad> = emptyList(),
    val examenes: List<ExamenDeGrupo> = emptyList()
) {
    val vacio: Boolean get() = entregas.isEmpty() && examenes.isEmpty()

    /** Lo ya entregado se ve en el día, pero no cuenta: no hay nada que hacer con ello. */
    val porHacer: List<Actividad> get() = entregas.filter { it.estado != EstadoActividad.ENTREGADA }
}

/** Algo que está por venir y tiene fecha: una entrega de Moodle o un examen de un grupo. */
sealed interface Cita {
    val momento: Long

    data class Entrega(val actividad: Actividad) : Cita {
        override val momento: Long get() = actividad.fechaLimite ?: 0L
    }

    /** Sin hora puesta, [momento] es el final de ese día: no se sabe cuándo toca. */
    data class Prueba(val examen: ExamenDeGrupo, override val momento: Long) : Cita {
        val conHora: Boolean get() = examen.examen.horaLocal != null
    }
}

/** Qué toca y cuándo. Lo usan Inicio, el calendario de Tareas y el widget. */
object Agenda {

    fun porDia(
        actividades: List<Actividad>,
        examenes: List<ExamenDeGrupo> = emptyList(),
        zona: ZoneId = ZoneId.systemDefault()
    ): Map<LocalDate, DiaAgenda> {
        val entregas = actividades
            .filter { (it.fechaLimite ?: 0) > 0 }
            .sortedWith(compareBy({ it.fechaLimite }, { it.nombre }))
            .groupBy { Instant.ofEpochSecond(it.fechaLimite!!).atZone(zona).toLocalDate() }
        val porFecha = examenes
            .mapNotNull { examen -> examen.examen.dia?.let { it to examen } }
            .groupBy({ it.first }, { it.second })
        return (entregas.keys + porFecha.keys).associateWith { dia ->
            DiaAgenda(
                dia = dia,
                entregas = entregas[dia].orEmpty(),
                // Los que no tienen hora, al final: no se sabe cuándo tocan.
                examenes = porFecha[dia].orEmpty().sortedBy { it.examen.horaLocal?.toSecondOfDay() ?: Int.MAX_VALUE }
            )
        }
    }

    /** Desde hoy, y no desde el lunes: lo que interesa es lo que viene. */
    fun semana(porDia: Map<LocalDate, DiaAgenda>, hoy: LocalDate, dias: Int = 7): List<DiaAgenda> =
        (0L until dias).map { hoy.plusDays(it) }.map { porDia[it] ?: DiaAgenda(it) }

    /** Lo que queda por entregar y aún está en plazo, lo más próximo primero. */
    fun proximas(actividades: List<Actividad>, ahora: Long): List<Actividad> =
        actividades
            .filter { it.estado == EstadoActividad.PENDIENTE && (it.fechaLimite ?: 0) > ahora }
            .sortedWith(compareBy({ it.fechaLimite }, { it.nombre }))

    /** Entregas y exámenes juntos, lo más próximo primero. */
    fun citas(
        actividades: List<Actividad>,
        examenes: List<ExamenDeGrupo>,
        ahora: Long,
        zona: ZoneId = ZoneId.systemDefault()
    ): List<Cita> {
        val pruebas = examenes.mapNotNull { examen ->
            val dia = examen.examen.dia ?: return@mapNotNull null
            val cuando = dia.atTime(examen.examen.horaLocal ?: LocalTime.of(23, 59)).atZone(zona).toEpochSecond()
            Cita.Prueba(examen, cuando).takeIf { cuando > ahora }
        }
        return (proximas(actividades, ahora).map { Cita.Entrega(it) } + pruebas).sortedBy { it.momento }
    }

    /**
     * Se ha pasado el plazo, pero el profesor sigue admitiendo entregas con retraso: es lo
     * único vencido con lo que todavía se puede hacer algo.
     */
    fun conRetraso(actividades: List<Actividad>, ahora: Long): List<Actividad> =
        actividades
            .filter { it.estado == EstadoActividad.NO_ENTREGADA && (it.cierre ?: 0) > ahora }
            .sortedWith(compareBy({ it.cierre }, { it.nombre }))

    /** «Quedan 5 h 20 min»: cuanto más cerca, más fino. */
    fun cuantoQueda(limite: Long, ahora: Long): String {
        val minutos = (limite - ahora).coerceAtLeast(0) / 60
        val horas = minutos / 60
        val dias = horas / 24
        return when {
            minutos < 1 -> "Vence ahora mismo"
            minutos < 60 -> quedan(minutos) + " $minutos min"
            // Con diez horas por delante, los minutos ya no dicen nada.
            horas < 24 -> quedan(horas) + " $horas h" + (minutos % 60).let { if (it == 0L || horas >= 10) "" else " $it min" }
            dias < 3 -> quedan(dias) + " " + (if (dias == 1L) "1 día" else "$dias días") +
                (horas % 24).let { if (it == 0L) "" else " y $it h" }
            else -> "Quedan $dias días"
        }
    }

    private fun quedan(cuantos: Long) = if (cuantos == 1L) "Queda" else "Quedan"

    fun saludo(hora: Int): String = when (hora) {
        in 6..13 -> "Buenos días"
        in 14..20 -> "Buenas tardes"
        else -> "Buenas noches"
    }

    /** Moodle da el nombre completo, a menudo en mayúsculas. Para saludar sobra el resto. */
    fun nombreDePila(completo: String): String {
        val primero = completo.trim().substringBefore(' ')
        // «Apellidos, Nombre»: hay centros que lo ponen así.
        val nombre = if (',' in completo) completo.substringAfter(',').trim().substringBefore(' ') else primero
        return nombre.lowercase(ESPANOL).replaceFirstChar { it.uppercase(ESPANOL) }
    }

    private val ESPANOL = Locale.forLanguageTag("es-ES")
}
