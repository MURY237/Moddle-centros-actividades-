package com.asir.moodleactividades.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectorContenidosTest {

    private val ahora = 1_800_000_000L
    private val dia = 86_400L

    private fun fichero(nombre: String, tamano: Long = 10, modificado: Long = 100, url: String = "https://m.es/1/$nombre") =
        FicheroCurso(nombre, url, tamano, "", modificado)

    private fun apuntes(id: Long, vararg ficheros: FicheroCurso, nombre: String = "Apuntes $id", disponible: Boolean = true) =
        Recurso(id, nombre, TipoRecurso.ARCHIVO, ficheros = ficheros.toList(), disponible = disponible)

    private fun curso(vararg recursos: Recurso, id: Long = 7) =
        ContenidoCurso(id, "Redes", listOf(Tema(1, 1, "UD1", recursos = recursos.toList())), ahora)

    private fun detectar(antes: ContenidoCurso?, despues: ContenidoCurso) =
        DetectorContenidos.deContenidos(antes?.let { mapOf(it.idCurso to it) }.orEmpty(), listOf(despues), ahora)

    @Test
    fun `la primera lectura no trae novedades`() {
        assertTrue(detectar(null, curso(apuntes(1), apuntes(2))).isEmpty())
        assertTrue("una copia en blanco tampoco sirve para comparar", detectar(ContenidoCurso(7, "Redes", emptyList(), 0), curso(apuntes(1))).isEmpty())
    }

    @Test
    fun `lo que aparece es material nuevo y sabe donde abrirse`() {
        val movimiento = detectar(curso(apuntes(1)), curso(apuntes(1), apuntes(2, fichero("acl.pdf"), nombre = "ACL"))).single()

        assertEquals(TipoMovimiento.MATERIAL_NUEVO, movimiento.tipo)
        assertEquals("ACL", movimiento.nombre)
        assertEquals("UD1", movimiento.contexto)
        assertEquals("7", movimiento.claveDestino)
        assertEquals(LugarMovimiento.ASIGNATURAS, movimiento.lugar)
    }

    @Test
    fun `un documento cambiado por otra version se avisa`() {
        val movimiento = detectar(
            curso(apuntes(1, fichero("acl.pdf", tamano = 10, modificado = 100))),
            curso(apuntes(1, fichero("acl.pdf", tamano = 12, modificado = 200)))
        ).single()
        assertEquals(TipoMovimiento.MATERIAL_ACTUALIZADO, movimiento.tipo)
        assertEquals(200L, movimiento.fechaDespues)
    }

    @Test
    fun `que cambie el enlace del mismo documento no es nada nuevo`() {
        // Moodle le cambia el número de revisión con solo retocar la descripción.
        val movimientos = detectar(
            curso(apuntes(1, fichero("acl.pdf", url = "https://m.es/content/3/acl.pdf"))),
            curso(apuntes(1, fichero("acl.pdf", url = "https://m.es/content/4/acl.pdf")))
        )
        assertTrue(movimientos.isEmpty())
    }

    @Test
    fun `de una carpeta se dice que ficheros son`() {
        val antes = Recurso(1, "Prácticas", TipoRecurso.CARPETA, ficheros = listOf(fichero("a.pkt")))
        val movimiento = detectar(curso(antes), curso(antes.copy(ficheros = listOf(fichero("a.pkt"), fichero("b.pkt"))))).single()

        assertEquals(listOf("b.pkt"), movimiento.incluidas)
    }

    @Test
    fun `quitar el candado cuenta como ponerlo`() {
        val conCandado = curso(apuntes(1), apuntes(2, disponible = false))
        assertTrue("mientras no se puede abrir no se avisa", detectar(curso(apuntes(1)), conCandado).isEmpty())
        assertEquals(TipoMovimiento.MATERIAL_NUEVO, detectar(conCandado, curso(apuntes(1), apuntes(2))).single().tipo)
    }

    @Test
    fun `tareas, textos y foros no son material`() {
        val despues = curso(
            apuntes(1), Recurso(2, "Entrega", TipoRecurso.TAREA), Recurso(3, "", TipoRecurso.TEXTO), Recurso(4, "Foro", TipoRecurso.FORO)
        )
        assertTrue(detectar(curso(apuntes(1)), despues).isEmpty())
    }

    @Test
    fun `una tanda grande se cuenta en un solo movimiento`() {
        val nuevos = (2L..9L).map { apuntes(it) }.toTypedArray()
        val movimiento = detectar(curso(apuntes(1)), curso(apuntes(1), *nuevos)).single()

        assertEquals(8, movimiento.cantidad)
        assertEquals("8 materiales nuevos", TextosMovimiento.titulo(movimiento))
    }

    @Test
    fun `la marca de novedad se conserva de una lectura a otra`() {
        val primera = curso(apuntes(1))
        val segunda = DetectorContenidos.conNovedades(primera, curso(apuntes(1), apuntes(2)))
        val tercera = DetectorContenidos.conNovedades(segunda, curso(apuntes(1), apuntes(2)).copy(momento = ahora + dia))

        assertEquals(listOf(0L, ahora), segunda.recursos.map { it.novedad })
        assertEquals("sigue siendo de cuando apareció", listOf(0L, ahora), tercera.recursos.map { it.novedad })
        assertEquals("en la primera lectura nada es nuevo", listOf(0L), DetectorContenidos.conNovedades(null, primera).recursos.map { it.novedad })
    }

    // ---------------------------------------------------------------------- anuncios

    private fun anuncio(id: Long, foro: Long = 1, fecha: Long = ahora - dia, autor: String = "Marta") =
        Anuncio(id = id, idCurso = 7, curso = "Redes", titulo = "Anuncio $id", autor = autor, mensaje = "<p>Hola</p>", fecha = fecha, idForo = foro)

    private fun copia(vararg anuncios: Anuncio, foros: Set<Long> = setOf(1)) = CopiaAnuncios(anuncios.toList(), foros, ahora)

    private fun deAnuncios(antes: CopiaAnuncios?, despues: CopiaAnuncios, yo: String = "") =
        DetectorContenidos.deAnuncios(antes, despues, texto = { "Hola" }, yo = yo).map { it.idAnuncio }

    @Test
    fun `solo se avisa de los anuncios que no estaban`() {
        assertTrue("primera lectura", deAnuncios(null, copia(anuncio(1))).isEmpty())
        assertEquals(listOf(2L), deAnuncios(copia(anuncio(1)), copia(anuncio(1), anuncio(2))))
    }

    @Test
    fun `un foro que fallo la vez anterior no trae anuncios nuevos`() {
        val antes = copia(anuncio(1), foros = setOf(1))
        val despues = copia(anuncio(1), anuncio(2, foro = 2), foros = setOf(1, 2))
        assertTrue(deAnuncios(antes, despues).isEmpty())
    }

    @Test
    fun `ni los viejos ni los propios son noticia`() {
        val antes = copia()
        assertTrue(deAnuncios(antes, copia(anuncio(1, fecha = ahora - 8 * dia))).isEmpty())
        assertTrue(deAnuncios(antes, copia(anuncio(1, autor = "LUCÍA PÉREZ")), yo = "Lucía Pérez").isEmpty())
    }

    @Test
    fun `el anuncio lleva a su ficha`() {
        val movimiento = DetectorContenidos.deAnuncios(copia(), copia(anuncio(9)), texto = { "Hola" }).single()
        assertEquals("7/9", movimiento.claveDestino)
        assertEquals(ClaseAviso.ANUNCIOS, movimiento.tipo.aviso)
        assertEquals("Hola", movimiento.comentario)
    }

    @Test
    fun `si un foro no contesta se conservan sus anuncios`() {
        val antes = copia(anuncio(1), anuncio(2, foro = 2), anuncio(3, foro = 3), foros = setOf(1, 2, 3))
        val ahoraLeido = copia(anuncio(4), foros = setOf(1))
        val guardada = DetectorContenidos.copiaDeAnuncios(antes, ahoraLeido, forosVigentes = setOf(1, 2))

        assertEquals("el del foro 3 ya no existe", setOf(4L, 2L), guardada.anuncios.map { it.id }.toSet())
        assertEquals(setOf(1L, 2L), guardada.foros)
    }
}
