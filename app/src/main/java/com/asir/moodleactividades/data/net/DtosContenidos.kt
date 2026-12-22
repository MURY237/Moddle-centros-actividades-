package com.asir.moodleactividades.data.net

import com.asir.moodleactividades.domain.Adjunto
import com.asir.moodleactividades.domain.Anuncio
import com.asir.moodleactividades.domain.Asignatura
import com.asir.moodleactividades.domain.FicheroCurso
import com.asir.moodleactividades.domain.Recurso
import com.asir.moodleactividades.domain.Tema
import com.asir.moodleactividades.domain.TipoRecurso
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** core_enrol_get_users_courses, con lo que hace falta para la lista de asignaturas. */
@Serializable
data class CursoDto(
    val id: Long = 0,
    val fullname: String = "",
    val shortname: String = "",
    val progress: Double? = null,
    val enddate: Long = 0,
    val hidden: Boolean = false,
    val isfavourite: Boolean = false
) {
    fun comoAsignatura(ahora: Long) = Asignatura(
        id = id,
        nombre = nombreDeCurso(fullname, shortname),
        nombreCorto = limpiarHtml(shortname),
        progreso = progress,
        archivada = hidden || (enddate in 1 until ahora),
        favorita = isfavourite
    )
}

/** core_course_get_contents: un tema del curso con todo lo que tiene. */
@Serializable
data class TemaDto(
    val id: Long = 0,
    val name: String = "",
    val summary: String = "",
    val section: Int = 0,
    val uservisible: Boolean = true,
    val availabilityinfo: String? = null,
    val modules: List<ModuloDto> = emptyList(),
    /** Desde Moodle 4.5, «mod_subsection» si no es un tema, sino una subsección de otro. */
    val component: String = "",
    /** De qué módulo es esa subsección: su «instance». */
    val itemid: Long = 0
) {
    fun comoTema(recursos: List<Recurso> = modules.map { it.comoRecurso() }) = Tema(
        id = id,
        numero = section,
        nombre = limpiarHtml(name),
        resumen = htmlGuardable(summary),
        disponible = uservisible,
        motivo = parrafos(availabilityinfo, 300),
        recursos = recursos
    )
}

/**
 * Los temas como se ven en Moodle. Las subsecciones llegan como temas sueltos, al final, y en su
 * sitio solo hay un módulo que las señala: se ponen ahí, con su nombre de rótulo y lo suyo un
 * paso más adentro.
 */
fun List<TemaDto>.comoTemas(): List<Tema> {
    val subsecciones = filter { it.component == SUBSECCION }.associateBy { it.itemid }
    val colocadas = mutableSetOf<Long>()
    val temas = filter { it.component != SUBSECCION }.map { tema ->
        tema.comoTema(
            recursos = tema.modules.flatMap { modulo ->
                val dentro = subsecciones[modulo.instance]?.takeIf { modulo.modname == "subsection" }
                if (dentro == null) {
                    listOf(modulo.comoRecurso())
                } else {
                    colocadas += dentro.itemid
                    dentro.comoSubseccion(modulo.id)
                }
            }
        )
    }
    // Una sin sitio conocido no se pierde: sale como un tema más.
    return temas + subsecciones.values.filter { it.itemid !in colocadas }.map { it.comoTema() }
}

private fun TemaDto.comoSubseccion(idModulo: Long): List<Recurso> {
    val rotulo = Recurso(
        id = idModulo,
        nombre = limpiarHtml(name),
        tipo = TipoRecurso.TEXTO,
        descripcion = "<h4>${escaparHtml(limpiarHtml(name))}</h4>" + htmlGuardable(summary) +
            if (uservisible) "" else "<p><i>${escaparHtml(parrafos(availabilityinfo, 300))}</i></p>",
        disponible = uservisible
    )
    return listOf(rotulo) + modules.map { modulo ->
        modulo.comoRecurso().let { it.copy(sangria = (it.sangria + 1).coerceAtMost(3)) }
    }
}

private fun escaparHtml(texto: String): String =
    texto.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

private const val SUBSECCION = "mod_subsection"

@Serializable
data class ModuloDto(
    val id: Long = 0,
    val instance: Long = 0,
    val name: String = "",
    val modname: String = "",
    val url: String? = null,
    val description: String? = null,
    val uservisible: Boolean = true,
    val availabilityinfo: String? = null,
    val indent: Int = 0,
    /** 0 no se sigue, 1 lo marca el alumno, 2 lo marca Moodle. */
    val completion: Int = 0,
    // PHP manda «[]» en vez de «{}» cuando no hay datos: se mira a mano para que un curso
    // entero no deje de leerse por eso.
    val completiondata: JsonElement? = null,
    val contents: List<ContenidoModuloDto> = emptyList()
) {
    fun comoRecurso(): Recurso {
        val tipo = TipoRecurso.de(modname)
        val estado = (completiondata as? JsonObject)?.get("state")
            ?.let { runCatching { it.jsonPrimitive.intOrNull }.getOrNull() }
        return Recurso(
            id = id,
            nombre = limpiarHtml(name).ifBlank { tipo.etiqueta },
            tipo = tipo,
            url = url,
            descripcion = htmlGuardable(description),
            // El «index.html» de una página es la propia página, no un documento.
            ficheros = if (tipo == TipoRecurso.ARCHIVO || tipo == TipoRecurso.CARPETA) {
                contents.filter { it.type == "file" && it.filename.isNotBlank() && !it.fileurl.isNullOrBlank() }
                    .map {
                        FicheroCurso(it.filename, it.fileurl.orEmpty(), it.filesize, it.mimetype.orEmpty(), it.timemodified)
                    }
            } else {
                emptyList()
            },
            enlace = if (tipo == TipoRecurso.ENLACE) {
                contents.firstOrNull { it.type == "url" }?.fileurl?.takeIf { it.trim().toHttpUrlOrNull() != null }
            } else {
                null
            },
            disponible = uservisible,
            motivo = parrafos(availabilityinfo, 300),
            hecho = if (completion == 0 || estado == null) null else estado == 1 || estado == 2,
            sangria = indent.coerceIn(0, 3)
        )
    }
}

@Serializable
data class ContenidoModuloDto(
    val type: String = "",
    val filename: String = "",
    val filesize: Long = 0,
    val fileurl: String? = null,
    val timemodified: Long = 0,
    val mimetype: String? = null
)

/** mod_forum_get_forums_by_courses. El de tipo «news» es el de avisos: solo escribe el profesorado. */
@Serializable
data class ForoDto(
    val id: Long = 0,
    val course: Long = 0,
    val type: String = "",
    val name: String = "",
    val cmid: Long = 0
)

@Serializable
data class DebatesDto(val discussions: List<DebateDto> = emptyList())

@Serializable
data class DebateDto(
    /** El identificador del debate; «id» es el de su primer mensaje. */
    val discussion: Long = 0,
    val name: String = "",
    val subject: String = "",
    val message: String = "",
    val userfullname: String = "",
    val created: Long = 0,
    val timemodified: Long = 0,
    val timestart: Long = 0,
    val numreplies: Int = 0,
    val pinned: Boolean = false,
    val attachments: List<ArchivoDto> = emptyList()
) {
    fun comoAnuncio(foro: ForoDto, curso: String, urlSitio: String) = Anuncio(
        id = discussion,
        idCurso = foro.course,
        curso = curso,
        titulo = limpiarHtml(name.ifBlank { subject }).ifBlank { "Anuncio" },
        autor = limpiarHtml(userfullname),
        mensaje = htmlGuardable(message),
        // Uno programado cuenta desde que se ve, no desde que se escribió.
        fecha = maxOf(created, timestart),
        url = "${urlSitio}mod/forum/discuss.php?d=$discussion",
        adjuntos = attachments
            .filter { it.filename.isNotBlank() && it.fileurl.isNotBlank() }
            .map { Adjunto(it.filename, it.fileurl, it.filesize, it.mimetype) },
        respuestas = numreplies,
        fijado = pinned,
        idForo = foro.id
    )
}

/**
 * El HTML del profesorado, listo para guardar: sin las imágenes incrustadas —una captura
 * pegada en un texto son megas de base64— ni guiones o estilos, y con un tope de tamaño.
 */
fun htmlGuardable(html: String?, maximo: Int = 12_000): String {
    if (html.isNullOrBlank()) return ""
    val limpio = html
        // Un vídeo incrustado no se puede pintar aquí, pero sí enlazar.
        .replace(Regex("(?is)<iframe\\b[^>]*?\\bsrc=[\"'](https?://[^\"']+)[\"'][^>]*>.*?</iframe>"), "<p><a href=\"$1\">Ver el vídeo o la página incrustada</a></p>")
        .replace(Regex("(?is)<(script|style|iframe|object|video|audio)\\b.*?</\\1>"), "")
        .replace(Regex("(?i)<img\\b[^>]*>"), "")
        .trim()
    if (limpiarHtml(limpio).isBlank()) return ""
    return if (limpio.length <= maximo) limpio else limpio.take(maximo).substringBeforeLast('<') + "…"
}
