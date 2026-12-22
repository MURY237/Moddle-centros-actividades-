package com.asir.moodleactividades.domain

import kotlinx.serialization.Serializable
import java.text.Normalizer
import java.util.Locale

@Serializable
data class Asignatura(
    val id: Long,
    val nombre: String,
    val nombreCorto: String = "",
    /** Cuánto lleva hecho según Moodle, de 0 a 100; null si el curso no lo sigue. */
    val progreso: Double? = null,
    /** El alumno la ha escondido en su Moodle, o el curso ya ha terminado. */
    val archivada: Boolean = false,
    val favorita: Boolean = false
)

/** Qué es cada cosa que hay en un tema. Moodle lo dice con el nombre del módulo. */
enum class TipoRecurso(val etiqueta: String, private val modulos: Set<String>) {
    ARCHIVO("Archivo", setOf("resource")),
    CARPETA("Carpeta", setOf("folder")),
    ENLACE("Enlace", setOf("url")),
    PAGINA("Página", setOf("page")),
    LIBRO("Libro", setOf("book", "imscp")),
    TAREA("Tarea", setOf("assign")),
    CUESTIONARIO("Cuestionario", setOf("quiz")),
    FORO("Foro", setOf("forum", "hsuforum")),

    /** Un texto suelto dentro del tema, sin página propia. */
    TEXTO("Texto", setOf("label")),
    INTERACTIVO("Interactivo", setOf("h5pactivity", "hvp", "scorm", "lti", "lesson", "geogebra")),
    VIDEOCONFERENCIA("Videoconferencia", setOf("bigbluebuttonbn", "webexactivity", "googlemeet", "zoom", "msteams")),
    ENCUESTA("Encuesta", setOf("choice", "feedback", "survey", "questionnaire")),
    COMPARTIDO("Trabajo en común", setOf("wiki", "glossary", "data", "workshop")),
    OTRO("Actividad", emptySet());

    /** Lo que se estudia o se consulta. Tareas y cuestionarios ya tienen sus propios avisos. */
    val esMaterial: Boolean
        get() = this !in setOf(TAREA, CUESTIONARIO, TEXTO, FORO)

    companion object {
        fun de(modulo: String): TipoRecurso = entries.firstOrNull { modulo.lowercase() in it.modulos } ?: OTRO
    }
}

@Serializable
data class FicheroCurso(
    val nombre: String,
    val url: String,
    val tamano: Long = 0,
    val tipo: String = "",
    val modificado: Long = 0
) {
    fun comoAdjunto() = Adjunto(nombre = nombre, url = url, tamano = tamano, tipo = tipo)
}

@Serializable
data class Recurso(
    /** El identificador de la actividad en el curso (cmid): único en todo el Moodle. */
    val id: Long,
    val nombre: String,
    val tipo: TipoRecurso,
    val url: String? = null,
    /** HTML, tal como lo escribe el profesorado. */
    val descripcion: String = "",
    val ficheros: List<FicheroCurso> = emptyList(),
    /** Adónde lleva un recurso de tipo enlace. */
    val enlace: String? = null,
    /** False si está puesto pero todavía no se puede abrir (fecha, nota mínima…). */
    val disponible: Boolean = true,
    val motivo: String = "",
    /** Null si el curso no sigue si está hecho. */
    val hecho: Boolean? = null,
    val sangria: Int = 0,
    /**
     * Cuándo lo vio la app aparecer o cambiar; 0 si ya estaba en la primera lectura. Moodle no
     * dice desde cuándo está puesto un enlace o una página, y la fecha de un fichero es la de
     * cuando se subió, que puede ser de otro curso.
     */
    val novedad: Long = 0
) {
    val modificado: Long get() = ficheros.maxOfOrNull { it.modificado } ?: 0L
    val tamano: Long get() = ficheros.sumOf { it.tamano }
}

@Serializable
data class Tema(
    val id: Long,
    val numero: Int,
    val nombre: String,
    /** HTML. */
    val resumen: String = "",
    val recursos: List<Recurso> = emptyList(),
    val disponible: Boolean = true,
    val motivo: String = ""
)

@Serializable
data class ContenidoCurso(
    val idCurso: Long,
    val curso: String,
    val temas: List<Tema>,
    val momento: Long
) {
    val recursos: List<Recurso> get() = temas.flatMap { it.recursos }
    val materiales: List<Recurso> get() = recursos.filter { it.tipo.esMaterial }
}

/** Lo que el profesorado publica en el foro de avisos de una asignatura. */
@Serializable
data class Anuncio(
    /** El identificador del debate. */
    val id: Long,
    val idCurso: Long,
    val curso: String,
    val titulo: String,
    val autor: String = "",
    /** HTML. */
    val mensaje: String = "",
    val fecha: Long,
    val url: String? = null,
    val adjuntos: List<Adjunto> = emptyList(),
    val respuestas: Int = 0,
    val fijado: Boolean = false,
    val idForo: Long = 0
)

/** Una coincidencia del buscador: dónde está y qué es. */
data class Hallazgo(val asignatura: Asignatura, val tema: Tema?, val recurso: Recurso?)

object Contenidos {

    private val VACIAS = setOf("de", "del", "la", "las", "el", "los", "y", "e", "o", "en", "a", "al", "con", "para", "por", "un", "una", "i", "ii")

    /**
     * Como las llama todo el mundo: «Administración de sistemas gestores de bases de datos» es
     * ASGBD. Si el nombre ya trae las siglas entre paréntesis, esas.
     */
    fun siglas(nombre: String): String {
        Regex("\\(([A-ZÁÉÍÓÚÑ]{2,6})\\)").find(nombre)?.let { return it.groupValues[1] }
        val palabras = nombre.replace(Regex("\\([^)]*\\)"), " ")
            .split(Regex("[^\\p{L}\\p{N}]+"))
            // «2º», «0377» o «1ASIR» son el curso o un código, no el nombre.
            .filter { palabra -> palabra.isNotBlank() && palabra.none { it.isDigit() } && palabra.lowercase() !in VACIAS }
        return when {
            palabras.isEmpty() -> nombre.trim().take(2)
            palabras.size == 1 -> palabras.first().take(3)
            else -> palabras.take(5).joinToString("") { it.take(1) }
        }.uppercase(Locale.ROOT)
    }

    /** Lo que ha aparecido o cambiado después de la última vez que se abrió la asignatura. */
    fun nuevos(contenido: ContenidoCurso?, visto: Long?): List<Recurso> =
        if (contenido == null || visto == null) emptyList()
        else contenido.materiales.filter { it.novedad > visto && it.disponible }

    /** Sin tildes ni mayúsculas: buscar «enrutamiento» o «practica» encuentra lo mismo. */
    fun normalizar(texto: String): String =
        Normalizer.normalize(texto.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(TILDES, "")
            .trim()

    /**
     * Busca en los nombres de asignaturas, temas, recursos y ficheros. Todas las palabras
     * tienen que estar, en cualquier orden y repartidas entre el recurso y su tema: «vlan
     * tema 3» encuentra «Práctica VLAN» dentro de «Tema 3».
     */
    fun buscar(
        consulta: String,
        asignaturas: List<Asignatura>,
        contenidos: Map<Long, ContenidoCurso>,
        maximo: Int = 60
    ): List<Hallazgo> {
        val palabras = normalizar(consulta).split(' ').filter { it.isNotBlank() }
        if (palabras.isEmpty() || palabras.sumOf { it.length } < 2) return emptyList()

        return asignaturas.asSequence().flatMap { asignatura ->
            val propias = sequenceOf(Hallazgo(asignatura, null, null))
                .filter { contiene(palabras, asignatura.nombre) }
            val dentro = contenidos[asignatura.id]?.temas.orEmpty().asSequence().flatMap { tema ->
                tema.recursos.asSequence()
                    .filter { it.tipo != TipoRecurso.TEXTO }
                    .filter { recurso ->
                        val suyo = recurso.nombre + " " + recurso.ficheros.joinToString(" ") { it.nombre }
                        // Al menos una palabra en el propio recurso: si no, saldría el tema entero.
                        contiene(palabras, "$suyo ${tema.nombre}") && palabras.any { it in normalizar(suyo) }
                    }
                    .map { Hallazgo(asignatura, tema, it) }
            }
            propias + dentro
        }.take(maximo).toList()
    }

    private fun contiene(palabras: List<String>, texto: String): Boolean {
        val donde = normalizar(texto)
        return palabras.all { it in donde }
    }

    /** Lo último que ha cambiado, para «Reciente»: por fecha de sus ficheros. */
    fun recientes(contenido: ContenidoCurso, desde: Long, maximo: Int = 5): List<Recurso> =
        contenido.materiales
            .filter { it.disponible && it.modificado >= desde }
            .sortedByDescending { it.modificado }
            .take(maximo)

    /** Los temas que tienen algo: Moodle devuelve también los vacíos, a menudo diez o doce. */
    fun conContenido(temas: List<Tema>): List<Tema> =
        temas.filter { it.recursos.isNotEmpty() || it.resumen.isNotBlank() }

    private val TILDES = Regex("\\p{M}+")
}
