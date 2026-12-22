package com.asir.moodleactividades.data.net

import com.asir.moodleactividades.domain.Adjunto
import com.asir.moodleactividades.domain.DetalleEntrega
import com.asir.moodleactividades.domain.IntentoCuestionario

/**
 * La entrega que cuenta. En una tarea de grupo el registro personal se queda en «new» y la
 * entrega real vive en el del grupo, así que gana el que esté más avanzado.
 */
internal fun UltimoIntentoDto.entregaVigente(): EntregaDto? =
    listOfNotNull(submission, teamsubmission).maxByOrNull { avanceDeEntrega(it.status) }

private fun avanceDeEntrega(estado: String): Int = when (estado.lowercase()) {
    "submitted" -> 3
    "reopened" -> 2
    "draft" -> 1
    else -> 0
}

internal fun EstadoEntregaDto.comoDetalle(): DetalleEntrega {
    val entrega = lastattempt?.entregaVigente()
    // «new» y «reopened» tienen registro, pero no hay nada entregado en él.
    val estado = entrega?.status?.lowercase()
    val hayEntrega = estado == "submitted" || estado == "draft"
    val delProfesor = feedback?.plugins.orEmpty()
    return DetalleEntrega(
        momento = entrega?.timemodified?.takeIf { hayEntrega && it > 0 },
        borrador = estado == "draft",
        intento = (entrega?.attemptnumber ?: 0).coerceAtLeast(0) + 1,
        ficheros = entrega?.plugins.orEmpty().ficheros("submission_files"),
        texto = entrega?.plugins.orEmpty().texto("onlinetext"),
        corregida = feedback?.gradeddate?.takeIf { it > 0 },
        comentario = delProfesor.texto("comments"),
        // «download» es el PDF ya anotado; las demás zonas de editpdf son piezas sueltas suyas.
        devueltos = delProfesor.ficheros("feedback_files") + delProfesor.ficheros("download")
    )
}

private fun List<PluginEntregaDto>.ficheros(zona: String): List<Adjunto> =
    flatMap { it.fileareas }
        .filter { it.area == zona }
        .flatMap { it.files }
        .filter { it.filename.isNotBlank() && it.fileurl.isNotBlank() }
        .distinctBy { it.fileurl }
        .map { Adjunto(nombre = it.filename, url = it.fileurl, tamano = it.filesize, tipo = it.mimetype) }

private fun List<PluginEntregaDto>.texto(tipo: String): String =
    filter { it.type == tipo }.flatMap { it.editorfields }.firstOrNull { it.text.isNotBlank() }
        ?.let { htmlGuardable(it.text) }.orEmpty()

internal fun IntentosCuestionarioDto.comoIntentos(): List<IntentoCuestionario> =
    attempts
        .sortedBy { it.attempt }
        .map { IntentoCuestionario(it.attempt, it.state, it.timestart, it.timefinish.takeIf { fin -> fin > 0 }) }
