package com.asir.moodleactividades.domain

import java.time.Instant
import java.time.ZoneId

object Clasificador {

    private val ESTADOS_ENTREGADOS = setOf("submitted")

    fun estado(estadoEntrega: String?, fechaLimite: Long?, ahora: Long): EstadoActividad = when {
        estadoEntrega?.lowercase() in ESTADOS_ENTREGADOS -> EstadoActividad.ENTREGADA
        fechaLimite != null && fechaLimite > 0 && fechaLimite < ahora -> EstadoActividad.NO_ENTREGADA
        else -> EstadoActividad.PENDIENTE
    }

    fun grupo(fechaLimite: Long?, ahora: Long, zona: ZoneId = ZoneId.systemDefault()): GrupoPlazo {
        if (fechaLimite == null || fechaLimite <= 0) return GrupoPlazo.SIN_FECHA
        if (fechaLimite < ahora) return GrupoPlazo.VENCIDA

        val hoy = Instant.ofEpochSecond(ahora).atZone(zona).toLocalDate()
        val dia = Instant.ofEpochSecond(fechaLimite).atZone(zona).toLocalDate()
        val diasRestantes = java.time.temporal.ChronoUnit.DAYS.between(hoy, dia)

        return when {
            diasRestantes <= 0L -> GrupoPlazo.HOY
            diasRestantes <= 7L -> GrupoPlazo.ESTA_SEMANA
            diasRestantes <= 30L -> GrupoPlazo.ESTE_MES
            else -> GrupoPlazo.MAS_ADELANTE
        }
    }

    /**
     * Un cuestionario está hecho en cuanto tiene un intento terminado. Uno empezado y sin
     * enviar cuenta como no hecho: si el cuestionario ya cerró, Moodle no lo va a calificar.
     */
    fun estadoCuestionario(estadosIntentos: List<String>, cierre: Long?, ahora: Long): EstadoActividad =
        if (estadosIntentos.any { it.equals("finished", ignoreCase = true) }) {
            EstadoActividad.ENTREGADA
        } else {
            estado(null, cierre, ahora)
        }

    fun tipoDesdeModulo(modulo: String?): TipoActividad = when (modulo?.lowercase()) {
        "assign" -> TipoActividad.TAREA
        "quiz" -> TipoActividad.CUESTIONARIO
        "forum" -> TipoActividad.FORO
        else -> TipoActividad.OTRA
    }

    /** Merece aviso lo que sigue sin entregarse y vence dentro de la ventana indicada. */
    fun porVencer(actividades: List<Actividad>, ahora: Long, ventanaSegundos: Long): List<Actividad> =
        actividades.filter { actividad ->
            val limite = actividad.fechaLimite ?: return@filter false
            actividad.estado != EstadoActividad.ENTREGADA &&
                limite > ahora &&
                limite - ahora <= ventanaSegundos
        }

    /**
     * Las que el alumno ha marcado como entregadas cuentan como tales en todo: listas,
     * resumen, filtros y recordatorios.
     */
    fun aplicarMarcas(actividades: List<Actividad>, marcadas: Set<String>): List<Actividad> =
        if (marcadas.isEmpty()) {
            actividades
        } else {
            actividades.map { actividad ->
                if (actividad.clave in marcadas && actividad.estado != EstadoActividad.ENTREGADA) {
                    actividad.copy(estado = EstadoActividad.ENTREGADA, marcadaEntregada = true)
                } else {
                    actividad
                }
            }
        }
}
