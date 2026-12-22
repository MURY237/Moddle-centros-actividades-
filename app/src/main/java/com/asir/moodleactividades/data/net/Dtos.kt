package com.asir.moodleactividades.data.net

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SiteInfoDto(
    val sitename: String = "",
    /** El nombre de usuario de Moodle. Moodle lo llama «username». */
    @SerialName("username")
    val usuario: String = "",
    val fullname: String = "",
    val userid: Long = 0,
    val release: String = "",
    // Cada sitio decide qué funciones abre a la app móvil, así que la única forma de saber
    // qué se puede pedir es preguntárselo a él.
    val functions: List<FuncionDto> = emptyList()
)

@Serializable
data class FuncionDto(
    val name: String = "",
    val version: String = ""
)

@Serializable
data class AssignmentsDto(
    val courses: List<CursoConTareasDto> = emptyList()
)

@Serializable
data class CursoConTareasDto(
    val id: Long = 0,
    val fullname: String = "",
    val shortname: String = "",
    val assignments: List<TareaDto> = emptyList()
) {
    val nombreLegible: String get() = nombreDeCurso(fullname, shortname)
}

/**
 * Cómo se llama una asignatura, igual venga de donde venga: Tareas, Notas y Asignaturas se
 * cruzan por el nombre. Moodle lo manda preparado para la web, con «&amp;» por «&».
 */
internal fun nombreDeCurso(largo: String, corto: String): String = limpiarHtml(largo).ifBlank { limpiarHtml(corto) }

@Serializable
data class TareaDto(
    val id: Long = 0,
    val cmid: Long = 0,
    val course: Long = 0,
    val name: String = "",
    val duedate: Long = 0,
    val cutoffdate: Long = 0,
    val allowsubmissionsfromdate: Long = 0,
    /** La nota máxima; negativa si se califica con una escala, cero si no se califica. */
    val grade: Double = 0.0,
    val intro: String = "",
    val introattachments: List<ArchivoDto> = emptyList(),
    val introfiles: List<ArchivoDto> = emptyList()
)

@Serializable
data class ArchivoDto(
    val filename: String = "",
    val fileurl: String = "",
    val filesize: Long = 0,
    val mimetype: String = ""
)

@Serializable
data class EstadoEntregaDto(
    val lastattempt: UltimoIntentoDto? = null,
    val feedback: FeedbackDto? = null
)

@Serializable
data class FeedbackDto(
    val gradefordisplay: String = "",
    val grade: NotaEntregaDto? = null,
    val gradeddate: Long = 0,
    /** Lo que devuelve el profesor: comentarios, ficheros y el PDF anotado. */
    val plugins: List<PluginEntregaDto> = emptyList()
)

@Serializable
data class NotaEntregaDto(
    val grade: String = ""
)

@Serializable
data class UltimoIntentoDto(
    val submission: EntregaDto? = null,
    val teamsubmission: EntregaDto? = null,
    val graded: Boolean = false,
    val submissionsenabled: Boolean = true,
    /** Hasta cuándo puede entregar este alumno, si el profesor le ha dado una prórroga. */
    val extensionduedate: Long? = null
)

@Serializable
data class EntregaDto(
    val status: String = "new",
    val gradingstatus: String = "",
    val timemodified: Long = 0,
    /** Empieza en 0. */
    val attemptnumber: Int = 0,
    val plugins: List<PluginEntregaDto> = emptyList()
)

/**
 * Cada forma de entregar o de corregir es un complemento con sus ficheros y sus textos: «file»
 * y «onlinetext» al entregar; «comments», «file» y «editpdf» al corregir.
 */
@Serializable
data class PluginEntregaDto(
    val type: String = "",
    val fileareas: List<ZonaFicherosDto> = emptyList(),
    val editorfields: List<CampoTextoDto> = emptyList()
)

@Serializable
data class ZonaFicherosDto(
    val area: String = "",
    val files: List<ArchivoDto> = emptyList()
)

@Serializable
data class CampoTextoDto(
    val name: String = "",
    val text: String = ""
)

@Serializable
data class NotasTareasDto(
    val assignments: List<NotasDeTareaDto> = emptyList()
)

@Serializable
data class NotasDeTareaDto(
    val assignmentid: Long = 0,
    val grades: List<NotaAlumnoDto> = emptyList()
)

@Serializable
data class NotaAlumnoDto(
    val userid: Long = 0,
    val grade: String = ""
)

@Serializable
data class NotasCursoDto(
    val usergrades: List<NotasUsuarioDto> = emptyList()
)

@Serializable
data class NotasUsuarioDto(
    val courseid: Long = 0,
    val gradeitems: List<ItemNotaDto> = emptyList()
)

@Serializable
data class ItemNotaDto(
    val itemname: String? = null,
    val itemtype: String = "",
    val itemmodule: String? = null,
    val iteminstance: Long = 0,
    val cmid: Long? = null,
    val gradeformatted: String = "",
    val percentageformatted: String = "",
    val grademax: Double = 0.0,
    val gradedategraded: Long? = null,
    val gradedatesubmitted: Long? = null,
    /** El profesor la tiene oculta: al alumno se le enseña «-» en vez de la nota. */
    val gradeishidden: Boolean = false,
    /** Oculta hasta una fecha: en su lugar se enseña cuándo se entregó. */
    val gradehiddenbydate: Boolean = false,
    /** Lo que ha escrito el profesor al corregir, en HTML. Solo viene si el centro lo enseña. */
    val feedback: String? = null
)

@Serializable
data class CursoMatriculadoDto(
    val id: Long = 0,
    val fullname: String = "",
    val shortname: String = ""
) {
    val nombreLegible: String get() = nombreDeCurso(fullname, shortname)
}

@Serializable
data class EventosCalendarioDto(
    val events: List<EventoDto> = emptyList()
)

@Serializable
data class EventoDto(
    val id: Long = 0,
    val name: String = "",
    val timesort: Long = 0,
    val modulename: String? = null,
    val url: String = "",
    val course: CursoEventoDto? = null
)

@Serializable
data class CursoEventoDto(
    val id: Long = 0,
    val fullname: String = ""
)

/** mod_quiz_get_quizzes_by_courses: los cuestionarios de todas las asignaturas del alumno. */
@Serializable
data class CuestionariosDto(
    val quizzes: List<CuestionarioDto> = emptyList()
)

@Serializable
data class CuestionarioDto(
    val id: Long = 0,
    val course: Long = 0,
    val coursemodule: Long = 0,
    val name: String = "",
    val intro: String = "",
    val timeopen: Long = 0,
    /** Cuándo se cierra; cero si no tiene cierre. */
    val timeclose: Long = 0,
    /** La nota máxima del cuestionario (sobre 10, sobre 2…). */
    val grade: Double = 0.0,
    /** En segundos; cero si no tiene. */
    val timelimit: Long = 0,
    /** Cuántas veces se puede hacer; cero si no hay límite. */
    val attempts: Int = 0
)

/** mod_quiz_get_user_attempts: en qué estado está cada intento y cuándo se hizo. */
@Serializable
data class IntentosCuestionarioDto(
    val attempts: List<IntentoCuestionarioDto> = emptyList()
)

@Serializable
data class IntentoCuestionarioDto(
    /** «inprogress», «overdue», «finished» o «abandoned». */
    val state: String = "",
    /** Empieza en 1. */
    val attempt: Int = 0,
    val timestart: Long = 0,
    /** Cero si no se ha terminado. */
    val timefinish: Long = 0
)

/** mod_quiz_get_user_best_grade: la nota que cuenta, según como califique el cuestionario. */
@Serializable
data class MejorNotaCuestionarioDto(
    val hasgrade: Boolean = false,
    val grade: Double? = null
)
