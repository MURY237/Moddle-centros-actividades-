package com.asir.moodleactividades.data

import com.asir.moodleactividades.data.net.MoodleClient
import com.asir.moodleactividades.data.net.SiteInfoDto
import com.asir.moodleactividades.data.net.decodificar

/**
 * El identificador del alumno en su Moodle, que piden varias consultas. Las sesiones de las
 * primeras versiones no lo guardaban: a esas se les pregunta una vez y se apunta.
 */
internal suspend fun idDelAlumno(cliente: MoodleClient, sesion: Sesion, almacen: SesionStore): Long {
    if (sesion.idUsuario > 0) return sesion.idUsuario
    val info: SiteInfoDto = cliente.decodificar(cliente.invocar("core_webservice_get_site_info"))
    if (info.userid > 0) almacen.guardar(sesion.copy(idUsuario = info.userid))
    return info.userid
}
