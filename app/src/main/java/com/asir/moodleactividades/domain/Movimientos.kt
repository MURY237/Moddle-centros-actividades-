package com.asir.moodleactividades.domain

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Para filtrar la lista de movimientos. */
enum class CategoriaMovimiento(val etiqueta: String) {
    NOTAS("Notas"),
    ACTIVIDADES("Actividades"),
    PLAZOS("Plazos"),
    ENTREGAS("Entregas")
}

/** Qué notificación merece cada movimiento: cada clase tiene su interruptor en Ajustes. */
enum class ClaseAviso {
    NOTAS,
    NOVEDADES,
    OTROS,

    /** Se apunta en Movimientos, pero no suena: o lo ha hecho el propio alumno o es ruido. */
    NINGUNO
}

enum class TipoMovimiento(
    val etiqueta: String,
    val categoria: CategoriaMovimiento,
    val aviso: ClaseAviso
) {
    NOTA_NUEVA("Nota nueva", CategoriaMovimiento.NOTAS, ClaseAviso.NOTAS),
    NOTA_CAMBIADA("Nota cambiada", CategoriaMovimiento.NOTAS, ClaseAviso.NOTAS),

    /** Estaba oculta en Moodle y el profesor la ha publicado. */
    NOTA_PUBLICADA("Nota publicada", CategoriaMovimiento.NOTAS, ClaseAviso.NOTAS),
    COMENTARIO("Comentario del profesor", CategoriaMovimiento.NOTAS, ClaseAviso.NOTAS),
    NOTA_RETIRADA("Nota retirada", CategoriaMovimiento.NOTAS, ClaseAviso.OTROS),
    NOTA_OCULTADA("Nota ocultada", CategoriaMovimiento.NOTAS, ClaseAviso.NINGUNO),

    /** Solo cuando cambia sin que cambie ninguna nota suelta: si no, va con ella. */
    TOTAL_CAMBIADO("Total del curso", CategoriaMovimiento.NOTAS, ClaseAviso.NINGUNO),
    ACTIVIDAD_NUEVA("Actividad nueva", CategoriaMovimiento.ACTIVIDADES, ClaseAviso.NOVEDADES),
    ACTIVIDAD_RETIRADA("Actividad retirada", CategoriaMovimiento.ACTIVIDADES, ClaseAviso.OTROS),
    PLAZO_CAMBIADO("Plazo cambiado", CategoriaMovimiento.PLAZOS, ClaseAviso.OTROS),

    /** Lo normal es que la haya hecho el propio alumno: se apunta como justificante. */
    ENTREGA_REGISTRADA("Entrega registrada", CategoriaMovimiento.ENTREGAS, ClaseAviso.NINGUNO),
    ENTREGA_REABIERTA("Vuelve a estar pendiente", CategoriaMovimiento.ENTREGAS, ClaseAviso.OTROS)
}

/**
 * Algo que ha cambiado en Moodle entre una consulta y la siguiente. Se guarda tal cual en el
 * registro de movimientos, así que todo lo nuevo que se le añada tiene que llevar un valor
 * por defecto: si no, la lista guardada dejaría de poder leerse.
 */
@Serializable
data class Movimiento(
    /** Segundos desde 1970: cuándo lo vio la app, que no tiene por qué ser cuándo ocurrió. */
    val momento: Long,
    val tipo: TipoMovimiento,
    val curso: String,
    val nombre: String,
    val tipoActividad: TipoActividad? = null,
    val notaAntes: String? = null,
    val notaDespues: String? = null,
    val notaMaxima: Double? = null,
    /** La nota sigue oculta en Moodle: el alumno la conoce por la app, no por el libro. */
    val oculta: Boolean = false,
    /** Null si no se puede decidir o no hay nota. */
    val aprobada: Boolean? = null,
    val comentario: String? = null,
    val totalAntes: String? = null,
    val totalDespues: String? = null,
    val fechaAntes: Long? = null,
    val fechaDespues: Long? = null,
    /** Varias actividades de una asignatura a la vez se cuentan en un solo movimiento. */
    val cantidad: Int = 1,
    /** Sus nombres, cuando son varias. */
    val incluidas: List<String> = emptyList(),
    val url: String? = null,
    val claveNota: String? = null,
    val claveActividad: String? = null,
    /** La pone el registro al guardarlo. */
    val id: String = ""
) {
    /**
     * Lo que lo identifica sin contar cuándo se vio: dos cargas a la vez (la de la pantalla y
     * la de fondo) detectan lo mismo, y con esto se apunta y se avisa una sola vez.
     */
    val firma: String
        get() = listOf(
            tipo.name, curso, nombre, notaAntes, notaDespues, fechaAntes, fechaDespues,
            comentario, cantidad
        ).joinToString("|")

    /** Se abre en Notas; si no, en Tareas. */
    val enNotas: Boolean get() = tipo.categoria == CategoriaMovimiento.NOTAS

    /** La ficha que se abre al tocarlo; null si no hay una (varias juntas o ya retirada). */
    val claveDestino: String?
        get() = if (enNotas) {
            claveNota
        } else {
            claveActividad.takeIf { tipo != TipoMovimiento.ACTIVIDAD_RETIRADA }
        }
}

/**
 * Un movimiento de verdad no se repite idéntico: la nota que se retira se retira una vez. La
 * 2.11 apuntaba el mismo cada hora cuando dos calificaciones de una asignatura se llamaban
 * igual; esto quita esas repeticiones del registro, todas, porque ninguna era real.
 */
object LimpiezaMovimientos {

    fun sinRepetidos(movimientos: List<Movimiento>): List<Movimiento> {
        val veces = movimientos.groupingBy { it.firma }.eachCount()
        return movimientos.filter { veces.getValue(it.firma) == 1 }
    }
}

/**
 * Cómo se cuenta un movimiento, igual en la notificación que en la lista: un título que se
 * entiende solo («Nota nueva: 8,50 / 10»), una línea de contexto y los detalles.
 */
object TextosMovimiento {

    private val ESPANOL = Locale.forLanguageTag("es-ES")
    private val FECHA: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", ESPANOL)

    /** Cuántos nombres se enseñan de un movimiento que junta varias actividades. */
    const val MAX_NOMBRES = 5

    fun titulo(movimiento: Movimiento): String = with(movimiento) {
        when (tipo) {
            TipoMovimiento.NOTA_NUEVA ->
                (if (oculta) "Nota oculta: " else "Nota nueva: ") + nota(notaDespues, notaMaxima)

            TipoMovimiento.NOTA_CAMBIADA ->
                "Nota cambiada: ${notaAntes.orEmpty()} → " + nota(notaDespues, notaMaxima)

            TipoMovimiento.NOTA_PUBLICADA -> "Nota publicada: " + nota(notaDespues, notaMaxima)
            TipoMovimiento.NOTA_OCULTADA -> "Nota ocultada en Moodle"
            TipoMovimiento.NOTA_RETIRADA -> "Nota retirada"
            TipoMovimiento.COMENTARIO -> "Comentario nuevo del profesor"
            TipoMovimiento.TOTAL_CAMBIADO ->
                "Total del curso: ${totalAntes.orEmpty()} → " + nota(totalDespues, notaMaxima)

            TipoMovimiento.ACTIVIDAD_NUEVA ->
                if (cantidad > 1) "$cantidad actividades nuevas" else "${nuevaDe(tipoActividad)}: $nombre"

            TipoMovimiento.ACTIVIDAD_RETIRADA ->
                if (cantidad > 1) "$cantidad actividades retiradas" else "Ya no está en Moodle: $nombre"

            TipoMovimiento.PLAZO_CAMBIADO -> "${cambioDePlazo(fechaAntes, fechaDespues)}: $nombre"
            TipoMovimiento.ENTREGA_REGISTRADA ->
                if (tipoActividad == TipoActividad.CUESTIONARIO) {
                    "Intento terminado: $nombre"
                } else {
                    "Entrega registrada: $nombre"
                }

            TipoMovimiento.ENTREGA_REABIERTA -> "Vuelve a estar pendiente: $nombre"
        }
    }

    /** La línea de contexto: de qué actividad y asignatura se habla. */
    fun subtitulo(movimiento: Movimiento): String = with(movimiento) {
        when {
            tipo == TipoMovimiento.TOTAL_CAMBIADO || cantidad > 1 -> curso
            enNotas -> listOf(nombre, curso).filter { it.isNotBlank() }.joinToString(" · ")
            else -> curso
        }
    }

    /** Lo que no cabe en el título, una idea por línea. */
    fun detalle(movimiento: Movimiento, zona: ZoneId = ZoneId.systemDefault()): List<String> =
        with(movimiento) {
            val lineas = mutableListOf<String>()
            when (tipo) {
                TipoMovimiento.NOTA_NUEVA,
                TipoMovimiento.NOTA_CAMBIADA,
                TipoMovimiento.NOTA_PUBLICADA -> {
                    aprobada?.let { lineas += if (it) "Aprobada" else "Suspensa" }
                    if (tipo == TipoMovimiento.NOTA_PUBLICADA && notaAntes != null) {
                        lineas += "Antes de publicarla: $notaAntes"
                    }
                    if (oculta) lineas += "Sigue oculta en Moodle: el profesor aún no la ha publicado"
                }

                TipoMovimiento.COMENTARIO ->
                    notaDespues?.let { lineas += "Nota: " + nota(it, notaMaxima) }

                TipoMovimiento.NOTA_OCULTADA -> {
                    lineas += "El profesor la ha ocultado: en Moodle ya no se ve"
                    notaAntes?.let { lineas += "Última nota que se veía: $it" }
                }

                TipoMovimiento.NOTA_RETIRADA -> notaAntes?.let { lineas += "Antes: $it" }
                TipoMovimiento.TOTAL_CAMBIADO -> Unit
                TipoMovimiento.ACTIVIDAD_NUEVA,
                TipoMovimiento.ACTIVIDAD_RETIRADA ->
                    if (cantidad > 1) {
                        lineas += incluidas.take(MAX_NOMBRES)
                        if (incluidas.size > MAX_NOMBRES) lineas += "y ${incluidas.size - MAX_NOMBRES} más"
                    } else if (tipo == TipoMovimiento.ACTIVIDAD_NUEVA) {
                        lineas += "Plazo: " + fecha(fechaDespues, zona)
                    } else {
                        lineas += "El profesor la ha ocultado o borrado"
                    }

                TipoMovimiento.PLAZO_CAMBIADO -> {
                    lineas += "Antes: " + fecha(fechaAntes, zona)
                    lineas += "Ahora: " + fecha(fechaDespues, zona)
                }

                TipoMovimiento.ENTREGA_REGISTRADA ->
                    lineas += if (tipoActividad == TipoActividad.CUESTIONARIO) {
                        "Moodle ya tiene tu intento terminado"
                    } else {
                        "Moodle ya tiene tu entrega"
                    }

                TipoMovimiento.ENTREGA_REABIERTA ->
                    lineas += "Moodle ya no la da por entregada: reabierta o devuelta a borrador"
            }
            if (!comentario.isNullOrBlank() && tipo != TipoMovimiento.NOTA_OCULTADA) {
                lineas += "Comentario: $comentario"
            }
            if (totalAntes != null && totalDespues != null && tipo != TipoMovimiento.TOTAL_CAMBIADO) {
                lineas += "Total del curso: $totalAntes → $totalDespues"
            }
            lineas
        }

    /** «8,50 / 10»; sin máximo, o si la nota es con palabras («Apto»), tal cual. */
    fun nota(valor: String?, maxima: Double?): String {
        val texto = valor.orEmpty()
        if (maxima == null || maxima <= 0 || Aprobado.valorDe(texto) == null) return texto
        return "$texto / ${Aprobado.cifra(maxima)}"
    }

    fun fecha(segundos: Long?, zona: ZoneId = ZoneId.systemDefault()): String {
        if (segundos == null || segundos <= 0) return "sin fecha límite"
        return Instant.ofEpochSecond(segundos).atZone(zona).format(FECHA)
    }

    private fun nuevaDe(tipo: TipoActividad?): String = when (tipo) {
        TipoActividad.TAREA -> "Nueva tarea"
        TipoActividad.CUESTIONARIO -> "Nuevo cuestionario"
        TipoActividad.FORO -> "Nuevo foro"
        else -> "Nueva actividad"
    }

    private fun cambioDePlazo(antes: Long?, despues: Long?): String = when {
        antes == null -> "Ahora con plazo"
        despues == null -> "Ya sin plazo"
        despues > antes -> "Plazo ampliado"
        else -> "Plazo adelantado"
    }
}
