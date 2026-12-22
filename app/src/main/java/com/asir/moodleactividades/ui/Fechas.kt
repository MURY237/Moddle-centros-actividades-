package com.asir.moodleactividades.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val ESPANOL = Locale.forLanguageTag("es-ES")
private val FORMATO_FECHA = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", ESPANOL)
private val FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm", ESPANOL)
private val FORMATO_DIA_SEMANA = DateTimeFormatter.ofPattern("EEEE", ESPANOL)
private val FORMATO_DIA = DateTimeFormatter.ofPattern("EEE d MMM", ESPANOL)
private val FORMATO_CORTO = DateTimeFormatter.ofPattern("d MMM", ESPANOL)
private val FORMATO_HOY = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", ESPANOL)

fun formatearFecha(epochSegundos: Long?, zona: ZoneId = ZoneId.systemDefault()): String {
    if (epochSegundos == null || epochSegundos <= 0) return "Sin fecha límite"
    return Instant.ofEpochSecond(epochSegundos).atZone(zona).format(FORMATO_FECHA)
        .replaceFirstChar { it.uppercase(ESPANOL) }
}

fun textoRelativo(
    epochSegundos: Long?,
    ahora: Long = System.currentTimeMillis() / 1000,
    zona: ZoneId = ZoneId.systemDefault()
): String {
    if (epochSegundos == null || epochSegundos <= 0) return ""

    val hoy = Instant.ofEpochSecond(ahora).atZone(zona).toLocalDate()
    val dia = Instant.ofEpochSecond(epochSegundos).atZone(zona).toLocalDate()
    val dias = ChronoUnit.DAYS.between(hoy, dia)

    return when {
        dias == 0L -> "Vence hoy"
        dias == 1L -> "Vence mañana"
        dias > 1L -> "Faltan $dias días"
        dias == -1L -> "Venció ayer"
        else -> "Venció hace ${-dias} días"
    }
}

/** Para el historial de avisos, donde lo que importa es cuánto hace que llegó. */
fun haceCuanto(epochSegundos: Long, ahora: Long = System.currentTimeMillis() / 1000): String {
    val segundos = (ahora - epochSegundos).coerceAtLeast(0)
    return when {
        segundos < 60 -> "Ahora mismo"
        segundos < 3600 -> "Hace ${segundos / 60} min"
        segundos < 86_400 -> "Hace ${segundos / 3600} h"
        segundos < 172_800 -> "Ayer"
        segundos < 2_592_000 -> "Hace ${segundos / 86_400} días"
        else -> formatearFecha(epochSegundos)
    }
}

/** Como se dice hablando: «Mañana a las 23:59», «El viernes a las 14:00» o la fecha entera. */
fun cuando(
    epochSegundos: Long?,
    ahora: Long = System.currentTimeMillis() / 1000,
    zona: ZoneId = ZoneId.systemDefault()
): String {
    if (epochSegundos == null || epochSegundos <= 0) return "Sin fecha límite"
    val fecha = Instant.ofEpochSecond(epochSegundos).atZone(zona)
    val dias = ChronoUnit.DAYS.between(Instant.ofEpochSecond(ahora).atZone(zona).toLocalDate(), fecha.toLocalDate())
    val hora = fecha.format(FORMATO_HORA)
    return when (dias) {
        -1L -> "Ayer a las $hora"
        0L -> "Hoy a las $hora"
        1L -> "Mañana a las $hora"
        // A una semana justa, «el martes» sería tanto hoy como el que viene.
        in 2L..6L -> "El ${fecha.format(FORMATO_DIA_SEMANA)} a las $hora"
        else -> formatearFecha(epochSegundos, zona)
    }
}

/** Lo mismo sin la hora, para lo que solo tiene día: «Hoy», «El jueves», «Vie 8 ene». */
fun cuandoEsElDia(
    epochSegundos: Long,
    ahora: Long = System.currentTimeMillis() / 1000,
    zona: ZoneId = ZoneId.systemDefault()
): String {
    val dia = Instant.ofEpochSecond(epochSegundos).atZone(zona).toLocalDate()
    return when (ChronoUnit.DAYS.between(Instant.ofEpochSecond(ahora).atZone(zona).toLocalDate(), dia)) {
        0L -> "Hoy"
        1L -> "Mañana"
        in 2L..6L -> "El " + dia.format(FORMATO_DIA_SEMANA)
        else -> dia.format(FORMATO_DIA).replaceFirstChar { it.uppercase(ESPANOL) }
    }
}

/** «A las 23:59», para cuando el día ya está dicho. */
fun horaDe(epochSegundos: Long?, zona: ZoneId = ZoneId.systemDefault()): String =
    epochSegundos?.takeIf { it > 0 }?.let { "A las " + Instant.ofEpochSecond(it).atZone(zona).format(FORMATO_HORA) }.orEmpty()

/** «Martes, 22 de diciembre». */
fun fechaDeHoy(hoy: LocalDate): String = hoy.format(FORMATO_HOY).replaceFirstChar { it.uppercase(ESPANOL) }

/** «18 dic», para cuando apenas hay sitio. */
fun fechaCorta(epochSegundos: Long, zona: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochSecond(epochSegundos).atZone(zona).format(FORMATO_CORTO).trimEnd('.')
