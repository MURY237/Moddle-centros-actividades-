package com.asir.moodleactividades.ui.avisos

import com.asir.moodleactividades.data.Aviso
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class DiaAviso(val etiqueta: String) {
    HOY("Hoy"),
    AYER("Ayer"),
    SEMANA("Últimos 7 días"),
    ANTES("Anteriores")
}

/** Reparte los avisos por antigüedad en días naturales, en el orden en que llegan. */
internal fun agruparPorDia(
    avisos: List<Aviso>,
    ahora: Long,
    zona: ZoneId = ZoneId.systemDefault()
): List<Pair<DiaAviso, List<Aviso>>> = agruparPorDia(avisos, ahora, zona) { it.momento }

/** Lo mismo para cualquier lista con fecha: los movimientos se reparten igual. */
internal fun <T> agruparPorDia(
    elementos: List<T>,
    ahora: Long,
    zona: ZoneId = ZoneId.systemDefault(),
    momento: (T) -> Long
): List<Pair<DiaAviso, List<T>>> {
    val hoy = Instant.ofEpochSecond(ahora).atZone(zona).toLocalDate()
    return elementos
        .groupBy { elemento ->
            val dia = Instant.ofEpochSecond(momento(elemento)).atZone(zona).toLocalDate()
            when (ChronoUnit.DAYS.between(dia, hoy)) {
                in Long.MIN_VALUE..0L -> DiaAviso.HOY
                1L -> DiaAviso.AYER
                in 2L..6L -> DiaAviso.SEMANA
                else -> DiaAviso.ANTES
            }
        }
        .toSortedMap(compareBy { it.ordinal })
        .map { (dia, lista) -> dia to lista }
}
