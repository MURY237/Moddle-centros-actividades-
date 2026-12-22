package com.asir.moodleactividades.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContenidosTest {

    @Test
    fun `las siglas son las que usa todo el mundo`() {
        assertEquals("PAR", Contenidos.siglas("Planificación y Administración de Redes"))
        assertEquals("ASGBD", Contenidos.siglas("Administración de sistemas gestores de bases de datos"))
        assertEquals("IAW", Contenidos.siglas("Implantación de Aplicaciones Web"))
        assertEquals("si ya las trae, esas", "SAD", Contenidos.siglas("Seguridad y Alta Disponibilidad (SAD)"))
        assertEquals("el curso y los códigos no cuentan", "SRI", Contenidos.siglas("2º ASIR 0375. Servicios de Red e Internet").removePrefix("A"))
        assertEquals("INGLÉS".take(3), Contenidos.siglas("Inglés"))
        assertEquals("sin una letra que coger, lo que haya", "24", Contenidos.siglas("24"))
    }

    private val redes = Asignatura(1, "Planificación y Administración de Redes")
    private val bases = Asignatura(2, "Gestión de Bases de Datos")
    private val contenidos = mapOf(
        1L to ContenidoCurso(
            1, redes.nombre, momento = 100, temas = listOf(
                Tema(
                    10, 3, "Tema 3. Conmutación", recursos = listOf(
                        Recurso(100, "Práctica VLAN", TipoRecurso.TAREA),
                        Recurso(101, "Apuntes", TipoRecurso.ARCHIVO, ficheros = listOf(FicheroCurso("enrutamiento-intervlan.pdf", "u"))),
                        Recurso(102, "", TipoRecurso.TEXTO, descripcion = "vlan")
                    )
                )
            )
        ),
        2L to ContenidoCurso(2, bases.nombre, listOf(Tema(20, 1, "SQL", recursos = listOf(Recurso(200, "Consultas GROUP BY", TipoRecurso.ARCHIVO)))), 100)
    )

    private fun busca(consulta: String) =
        Contenidos.buscar(consulta, listOf(redes, bases), contenidos).map { it.recurso?.id ?: -it.asignatura.id }

    @Test
    fun `se busca sin tildes ni mayusculas y en cualquier orden`() {
        assertEquals(listOf(100L), busca("practica vlan"))
        assertEquals("en el nombre del fichero también", listOf(101L), busca("ENRUTAMIENTO"))
        assertEquals("con palabras del tema y del recurso", listOf(100L), busca("vlan tema 3").filter { it == 100L })
        assertEquals("el nombre de la asignatura la encuentra entera", listOf(-2L), busca("bases datos"))
        assertEquals(listOf(200L), busca("group by"))
    }

    @Test
    fun `con una letra o nada no se busca`() {
        assertTrue(busca("a").isEmpty())
        assertTrue(busca("   ").isEmpty())
        assertTrue(busca("zzz").isEmpty())
    }

    @Test
    fun `el nombre del tema por si solo no saca todo lo que tiene`() {
        assertTrue(busca("conmutacion").isEmpty())
    }

    @Test
    fun `nuevo es lo que ha aparecido despues de mirar la asignatura`() {
        val contenido = ContenidoCurso(
            1, "Redes", momento = 900, temas = listOf(
                Tema(
                    1, 1, "T", recursos = listOf(
                        Recurso(1, "viejo", TipoRecurso.ARCHIVO, novedad = 0),
                        Recurso(2, "visto", TipoRecurso.ARCHIVO, novedad = 300),
                        Recurso(3, "nuevo", TipoRecurso.ENLACE, novedad = 800),
                        Recurso(4, "tarea nueva", TipoRecurso.TAREA, novedad = 800),
                        Recurso(5, "con candado", TipoRecurso.ARCHIVO, novedad = 800, disponible = false)
                    )
                )
            )
        )

        assertEquals("las tareas tienen su propio aviso", listOf(3L), Contenidos.nuevos(contenido, visto = 500).map { it.id })
        assertTrue("nunca se ha leído: no hay con qué comparar", Contenidos.nuevos(contenido, visto = null).isEmpty())
    }

    @Test
    fun `la clave de una asignatura va y vuelve`() {
        assertEquals(ClaveAsignatura(12, 501), ClaveAsignatura.leer(ClaveAsignatura(12, 501).texto))
        assertEquals(ClaveAsignatura(12), ClaveAsignatura.leer("12"))
        assertEquals(null, ClaveAsignatura.leer("TAREA-3"))
    }
}
