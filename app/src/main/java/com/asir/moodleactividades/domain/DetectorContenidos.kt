package com.asir.moodleactividades.domain

import kotlinx.serialization.Serializable

/** Los anuncios de la última lectura y de qué foros eran. */
@Serializable
data class CopiaAnuncios(
    val anuncios: List<Anuncio>,
    /** Los foros que respondieron: el que falló una vez no trae «anuncios nuevos» a la siguiente. */
    val foros: Set<Long>,
    val momento: Long
)

/**
 * Qué hay de nuevo en las asignaturas entre dos lecturas: materiales que aparecen, ficheros
 * que se cambian por otros y anuncios. Como en [DetectorMovimientos], sin una lectura
 * anterior con la que comparar no hay novedades.
 */
object DetectorContenidos {

    /** Un anuncio más viejo que esto ya no es noticia, aunque la app no lo hubiera visto. */
    const val VIDA_ANUNCIO = 7L * 24 * 3600

    /** El anuncio entero se lee en la app: en el aviso, lo justo para saber de qué va. */
    private const val MAX_RESUMEN = 400

    fun deContenidos(
        antes: Map<Long, ContenidoCurso>,
        ahora: List<ContenidoCurso>,
        momento: Long
    ): List<Movimiento> = ahora.flatMap { curso ->
        antes[curso.idCurso]?.let { deCurso(it, curso, momento) }.orEmpty()
    }

    private fun deCurso(antes: ContenidoCurso, ahora: ContenidoCurso, momento: Long): List<Movimiento> {
        // Un curso siempre tiene temas; una copia sin ninguno es una respuesta en blanco.
        if (antes.temas.isEmpty()) return emptyList()
        val previos = antes.recursos.associateBy { it.id }

        val nuevos = mutableListOf<Movimiento>()
        val cambiados = mutableListOf<Movimiento>()
        ahora.temas.forEach { tema ->
            tema.recursos.filter { it.tipo.esMaterial && it.disponible && tema.disponible }.forEach { recurso ->
                val previo = previos[recurso.id]
                when {
                    // Lo que estaba puesto con candado y ya se puede abrir también es nuevo.
                    previo == null || !previo.disponible ->
                        nuevos += de(recurso, tema, ahora, TipoMovimiento.MATERIAL_NUEVO, momento)

                    else -> {
                        val tocados = ficherosCambiados(previo, recurso)
                        if (tocados.isNotEmpty()) {
                            cambiados += de(recurso, tema, ahora, TipoMovimiento.MATERIAL_ACTUALIZADO, momento)
                                .copy(
                                    // De un archivo suelto ya lo dice el título; de una carpeta, cuáles.
                                    incluidas = if (recurso.tipo == TipoRecurso.CARPETA) tocados.map { it.nombre } else emptyList(),
                                    fechaDespues = tocados.maxOf { it.modificado }
                                )
                        }
                    }
                }
            }
        }
        return agrupar(nuevos) + agrupar(cambiados)
    }

    /**
     * El contenido con la marca de cuándo apareció o cambió cada cosa, que se arrastra de una
     * lectura a la siguiente. La pantalla enseña con ella qué hay de nuevo.
     */
    fun conNovedades(antes: ContenidoCurso?, ahora: ContenidoCurso): ContenidoCurso {
        if (antes == null || antes.temas.isEmpty()) return ahora
        val previos = antes.recursos.associateBy { it.id }
        return ahora.copy(
            temas = ahora.temas.map { tema ->
                tema.copy(
                    recursos = tema.recursos.map { recurso ->
                        val previo = previos[recurso.id]
                        val esNuevo = previo == null || (!previo.disponible && recurso.disponible) ||
                            ficherosCambiados(previo, recurso).isNotEmpty()
                        recurso.copy(novedad = if (esNuevo) ahora.momento else previo?.novedad ?: 0)
                    }
                )
            }
        )
    }

    /**
     * Los ficheros que no estaban o que se han vuelto a subir. Se reconocen por el nombre y no
     * por el enlace: Moodle lo cambia cada vez que el profesor toca algo del recurso, aunque
     * sea la descripción, y parecería que ha subido otra vez el mismo documento.
     */
    private fun ficherosCambiados(antes: Recurso, ahora: Recurso): List<FicheroCurso> {
        // Si antes no venía ninguno, es que no se pudieron leer: no se puede saber.
        if (antes.ficheros.isEmpty()) return emptyList()
        val previos = antes.ficheros.groupBy { it.nombre }
        return ahora.ficheros.filter { fichero ->
            previos[fichero.nombre].orEmpty().none { it.tamano == fichero.tamano && it.modificado >= fichero.modificado }
        }
    }

    private fun agrupar(movimientos: List<Movimiento>): List<Movimiento> {
        if (movimientos.size <= DetectorMovimientos.MAX_SUELTAS) return movimientos
        val primero = movimientos.first()
        return listOf(
            primero.copy(
                nombre = "${movimientos.size} materiales",
                cantidad = movimientos.size,
                incluidas = movimientos.map { it.nombre },
                fechaDespues = movimientos.mapNotNull { it.fechaDespues }.maxOrNull(),
                contexto = null,
                url = null
            )
        )
    }

    private fun de(recurso: Recurso, tema: Tema, curso: ContenidoCurso, tipo: TipoMovimiento, momento: Long) = Movimiento(
        momento = momento,
        tipo = tipo,
        curso = curso.curso,
        nombre = recurso.nombre,
        fechaDespues = recurso.modificado.takeIf { it > 0 },
        url = recurso.url,
        idCurso = curso.idCurso,
        contexto = tema.nombre.takeIf { it.isNotBlank() }
    )

    /** [yo] es el nombre del alumno: lo que escriba él no se le avisa. */
    fun deAnuncios(antes: CopiaAnuncios?, ahora: CopiaAnuncios, texto: (String) -> String, yo: String = ""): List<Movimiento> {
        if (antes == null) return emptyList()
        val conocidos = antes.anuncios.mapTo(mutableSetOf()) { it.id }
        return ahora.anuncios
            .filter { it.id !in conocidos && it.idForo in antes.foros }
            .filter { it.fecha >= ahora.momento - VIDA_ANUNCIO }
            .filterNot { yo.isNotBlank() && it.autor.equals(yo, ignoreCase = true) }
            .sortedByDescending { it.fecha }
            .map { anuncio ->
                Movimiento(
                    momento = ahora.momento,
                    tipo = TipoMovimiento.ANUNCIO,
                    curso = anuncio.curso,
                    nombre = anuncio.titulo,
                    comentario = texto(anuncio.mensaje).let {
                        if (it.length <= MAX_RESUMEN) it else it.take(MAX_RESUMEN).trimEnd() + "…"
                    }.takeIf { it.isNotBlank() },
                    fechaDespues = anuncio.fecha,
                    url = anuncio.url,
                    idCurso = anuncio.idCurso,
                    idAnuncio = anuncio.id,
                    contexto = anuncio.autor.takeIf { it.isNotBlank() }
                )
            }
    }

    /**
     * Lo que se guarda de los anuncios: los foros que han respondido, con lo de ahora; los que
     * no, con lo que ya se tenía, para no perderlos de la lista por un fallo de red.
     */
    fun copiaDeAnuncios(antes: CopiaAnuncios?, ahora: CopiaAnuncios, forosVigentes: Set<Long>): CopiaAnuncios {
        val pendientes = forosVigentes - ahora.foros
        val anteriores = antes?.anuncios.orEmpty().filter { it.idForo in pendientes }
        return CopiaAnuncios(
            anuncios = (ahora.anuncios + anteriores).sortedByDescending { it.fecha },
            foros = ahora.foros + (antes?.foros.orEmpty() intersect pendientes),
            momento = ahora.momento
        )
    }
}
