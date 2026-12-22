package com.asir.moodleactividades.data

import com.asir.moodleactividades.data.net.Llamada
import com.asir.moodleactividades.data.net.MoodleClient
import com.asir.moodleactividades.data.net.MoodleException
import com.asir.moodleactividades.data.net.SiteInfoDto
import com.asir.moodleactividades.data.net.decodificar
import com.asir.moodleactividades.domain.InformeMoodle
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/** Pregunta al Moodle del centro y lo resume con [InformeMoodle], que es quien quita los nombres. */
class InformadorMoodle(private val sesionStore: SesionStore) {

    suspend fun generar(versionApp: String): String {
        val sesion = sesionStore.leer() ?: throw MoodleException(null, "No hay ninguna sesión iniciada.")
        val cliente = MoodleClient(sesion.urlSitio, sesion.token)
        val info: SiteInfoDto = cliente.decodificar(cliente.invocar("core_webservice_get_site_info"))
        val idAlumno = if (sesion.idUsuario > 0) sesion.idUsuario else info.userid

        val lineas = mutableListOf(
            "Informe de Moodle · app $versionApp",
            "Moodle: " + info.release.ifBlank { "no dice la versión" }
        )
        lineas += InformeMoodle.deFunciones(info.functions.mapTo(mutableSetOf()) { it.name })

        val cursos = leer(cliente, Llamada.de("core_enrol_get_users_courses", "userid" to idAlumno)) as? JsonArray
        lineas += cursos?.let(InformeMoodle::deAsignaturas) ?: "Asignaturas: no se han podido leer"
        val ids = cursos.orEmpty().mapNotNull { (it as? JsonObject)?.get("id")?.jsonPrimitive?.contentOrNull?.toLongOrNull() }

        val contenidos = cliente.invocarVarias(ids.map { Llamada.de("core_course_get_contents", "courseid" to it) }, porLote = 3)
        contenidos.forEachIndexed { indice, crudo ->
            lineas += resumir(crudo, "Asignatura ${indice + 1}") { InformeMoodle.deContenido(indice + 1, it as JsonArray) }
        }
        val libros = cliente.invocarVarias(
            ids.map { Llamada.de("gradereport_user_get_grade_items", "courseid" to it, "userid" to idAlumno) }
        )
        libros.forEachIndexed { indice, crudo ->
            lineas += resumir(crudo, "Libro ${indice + 1}") { InformeMoodle.deLibro(indice + 1, it as JsonObject) }
        }

        lineas += resumir(pedir(cliente, "mod_assign_get_assignments"), "Tareas") { InformeMoodle.deTareas(it as JsonObject) }
        lineas += resumir(pedir(cliente, "mod_quiz_get_quizzes_by_courses"), "Cuestionarios") { InformeMoodle.deCuestionarios(it as JsonObject) }
        lineas += resumir(pedir(cliente, "mod_forum_get_forums_by_courses"), "Foros") { InformeMoodle.deForos(it as JsonArray) }
        return lineas.joinToString("\n")
    }

    private suspend fun pedir(cliente: MoodleClient, funcion: String): Result<String> = runCatching { cliente.invocar(funcion) }

    private suspend fun leer(cliente: MoodleClient, llamada: Llamada): JsonElement? =
        runCatching { Json.parseToJsonElement(cliente.invocar(llamada)) }.getOrNull()

    /** Que falle una cosa también es información: se dice el código, que no lleva datos de nadie. */
    private fun resumir(crudo: Result<String>, que: String, como: (JsonElement) -> String): String =
        crudo.mapCatching { como(Json.parseToJsonElement(it)) }.getOrElse { fallo ->
            "$que: no responde (" + ((fallo as? MoodleException)?.codigo ?: fallo::class.simpleName) + ")"
        }
}
