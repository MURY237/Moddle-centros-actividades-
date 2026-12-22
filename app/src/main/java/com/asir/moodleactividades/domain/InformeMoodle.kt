package com.asir.moodleactividades.domain

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Cómo está montado un Moodle, contado en números: qué tipos de actividad usa cada asignatura,
 * de qué clase son los ficheros, qué trae el libro de calificaciones. Ni nombres, ni textos,
 * ni notas, ni enlaces: se puede pasar a quien mantiene la app sin enseñar nada de nadie.
 */
object InformeMoodle {

    /** Las que usa o podría usar la app: cada centro decide cuáles abre. */
    val FUNCIONES = listOf(
        "tool_mobile_call_external_functions",
        "core_enrol_get_users_courses",
        "core_course_get_contents",
        "core_course_get_updates_since",
        "core_completion_update_activity_completion_status_manually",
        "core_calendar_get_action_events_by_timesort",
        "mod_assign_get_assignments",
        "mod_assign_get_submission_status",
        "mod_assign_save_submission",
        "mod_quiz_get_quizzes_by_courses",
        "mod_quiz_get_user_attempts",
        "mod_quiz_get_user_best_grade",
        "gradereport_user_get_grade_items",
        "mod_forum_get_forums_by_courses",
        "mod_forum_get_forum_discussions",
        "message_popup_get_popup_notifications",
        "core_message_get_conversations"
    )

    fun deFunciones(abiertas: Set<String>): List<String> {
        val (si, no) = FUNCIONES.partition { it in abiertas }
        return listOf(
            "Funciones abiertas: ${abiertas.size}",
            "  Sí: " + si.joinToString(", ").ifBlank { "ninguna de las que usa la app" },
            "  No: " + no.joinToString(", ").ifBlank { "ninguna" }
        )
    }

    /** core_enrol_get_users_courses. */
    fun deAsignaturas(cursos: JsonArray): String {
        val datos = cursos.objetos()
        return "Asignaturas: ${datos.size}" + detalle(
            "formato" to contar(datos.map { it.texto("format") }),
            "con progreso" to datos.count { it["progress"].let { p -> p != null && p !is JsonNull } }.toString(),
            "con fecha de fin" to datos.count { it.numero("enddate") > 0 }.toString(),
            "escondidas" to datos.count { it.verdadero("hidden") }.toString()
        )
    }

    /** core_course_get_contents. */
    fun deContenido(numero: Int, temas: JsonArray): String {
        val secciones = temas.objetos()
        val modulos = secciones.flatMap { (it["modules"] as? JsonArray).objetos() }
        val contenidos = modulos.flatMap { (it["contents"] as? JsonArray).objetos() }
        return "Asignatura $numero: ${secciones.size} temas, ${modulos.size} elementos" + detalle(
            "tipos" to contar(modulos.map { it.texto("modname") }),
            "ficheros" to contar(contenidos.filter { it.texto("type") == "file" }.map { extension(it.texto("filename")) }),
            "con candado" to modulos.count { "uservisible" in it && !it.verdadero("uservisible") }.toString(),
            "con seguimiento" to modulos.count { it.numero("completion") > 0 }.toString(),
            "con descripción" to modulos.count { it.texto("description").isNotBlank() }.toString(),
            "temas con texto" to secciones.count { it.texto("summary").isNotBlank() }.toString(),
            "temas ocultos" to secciones.count { "uservisible" in it && !it.verdadero("uservisible") }.toString()
        )
    }

    /** gradereport_user_get_grade_items. */
    fun deLibro(numero: Int, libro: JsonObject): String {
        val items = (libro["usergrades"] as? JsonArray).objetos().flatMap { (it["gradeitems"] as? JsonArray).objetos() }
        return "Libro $numero: ${items.size} filas" + detalle(
            "tipos" to contar(items.map { listOf(it.texto("itemtype"), it.texto("itemmodule")).filter(String::isNotBlank).joinToString("/") }),
            "con nota" to items.count { it.texto("gradeformatted").any(Char::isDigit) }.toString(),
            "ocultas" to items.count { it.verdadero("gradeishidden") || it.verdadero("gradehiddenbydate") }.toString(),
            "con porcentaje" to items.count { it.texto("percentageformatted").any(Char::isDigit) }.toString(),
            "con peso" to items.count { it.texto("weightformatted").any(Char::isDigit) }.toString(),
            "con comentario" to items.count { it.texto("feedback").isNotBlank() }.toString(),
            "máximos" to contar(items.map { it.texto("grademax").removeSuffix(".0") })
        )
    }

    /** mod_assign_get_assignments. */
    fun deTareas(respuesta: JsonObject): String {
        val tareas = (respuesta["courses"] as? JsonArray).objetos().flatMap { (it["assignments"] as? JsonArray).objetos() }
        val entrega = tareas.flatMap { (it["configs"] as? JsonArray).objetos() }
            .filter { it.texto("subtype") == "assignsubmission" && it.texto("name") == "enabled" && it.texto("value") == "1" }
        return "Tareas: ${tareas.size}" + detalle(
            "sin plazo" to tareas.count { it.numero("duedate") <= 0 }.toString(),
            "con corte" to tareas.count { it.numero("cutoffdate") > 0 }.toString(),
            "con apertura" to tareas.count { it.numero("allowsubmissionsfromdate") > 0 }.toString(),
            "en grupo" to tareas.count { it.numero("teamsubmission") > 0 }.toString(),
            "con adjuntos" to tareas.count { (it["introattachments"] as? JsonArray).orEmpty().isNotEmpty() }.toString(),
            "se entrega" to contar(entrega.map { it.texto("plugin") })
        )
    }

    /** mod_quiz_get_quizzes_by_courses. */
    fun deCuestionarios(respuesta: JsonObject): String {
        val cuestionarios = (respuesta["quizzes"] as? JsonArray).objetos()
        return "Cuestionarios: ${cuestionarios.size}" + detalle(
            "con cierre" to cuestionarios.count { it.numero("timeclose") > 0 }.toString(),
            "con tiempo" to cuestionarios.count { it.numero("timelimit") > 0 }.toString(),
            "de un intento" to cuestionarios.count { it.numero("attempts") == 1L }.toString()
        )
    }

    /** mod_forum_get_forums_by_courses. */
    fun deForos(foros: JsonArray): String = "Foros: ${foros.size}" + detalle("tipos" to contar(foros.objetos().map { it.texto("type") }))

    private fun detalle(vararg datos: Pair<String, String>): String = datos
        .filter { (_, valor) -> valor.isNotBlank() && valor != "0" }
        .joinToString("") { (nombre, valor) -> "\n  $nombre: $valor" }

    private fun contar(cosas: List<String>): String = cosas
        .filter { it.isNotBlank() }
        .groupingBy { it }.eachCount()
        .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .joinToString(", ") { (cual, cuantas) -> "$cual $cuantas" }

    /** Solo la extensión: el nombre de un fichero puede llevar el de una persona. */
    private fun extension(nombre: String): String =
        nombre.substringAfterLast('.', "").lowercase().takeIf { it.length in 1..5 && it.all(Char::isLetterOrDigit) } ?: "sin extensión"

    private fun JsonArray?.objetos(): List<JsonObject> = orEmpty().filterIsInstance<JsonObject>()
    private fun JsonArray?.orEmpty(): List<JsonElement> = this ?: emptyList()
    private fun JsonObject.texto(campo: String): String = (this[campo] as? JsonPrimitive)?.contentOrNull.orEmpty()
    private fun JsonObject.numero(campo: String): Long = texto(campo).toDoubleOrNull()?.toLong() ?: 0L
    private fun JsonObject.verdadero(campo: String): Boolean = texto(campo).let { it == "true" || it == "1" }
}
