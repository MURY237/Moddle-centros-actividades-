package com.asir.moodleactividades.data.net

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapeoEntregasTest {

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    private fun detalle(texto: String) = json.decodeFromString<EstadoEntregaDto>(texto).comoDetalle()

    private fun fichero(nombre: String) =
        """{"filename":"$nombre","filepath":"/","filesize":10,"fileurl":"https://m.es/$nombre","timemodified":5,"mimetype":"application/pdf"}"""

    @Test
    fun `se ve lo entregado y lo que ha devuelto el profesor`() {
        val detalle = detalle(
            """
            {"lastattempt":{"submission":{"id":1,"userid":2,"attemptnumber":1,"timecreated":50,"timemodified":60,"status":"submitted","groupid":0,
                "plugins":[
                  {"type":"onlinetext","name":"Texto","fileareas":[{"area":"submissions_onlinetext","files":[]}],
                   "editorfields":[{"name":"onlinetext","description":"Texto","text":"<p>Mi respuesta</p>","format":1}]},
                  {"type":"file","name":"Archivos","fileareas":[{"area":"submission_files","files":[${fichero("memoria.pdf")}]}]},
                  {"type":"comments","name":"Comentarios"}]},
              "submissionsenabled":true,"locked":false,"graded":true,"canedit":false,"cansubmit":false,"extensionduedate":null},
             "feedback":{"grade":{"id":3,"grade":"6.75000"},"gradefordisplay":"6,75","gradeddate":90,
                "plugins":[
                  {"type":"comments","name":"Comentarios","editorfields":[{"name":"comments","description":"","text":"<p>Bien</p>","format":1}]},
                  {"type":"editpdf","name":"Anotar PDF","fileareas":[
                     {"area":"download","files":[${fichero("anotado.pdf")}]},{"area":"readonlypages","files":[${fichero("pagina0.png")}]}]},
                  {"type":"file","name":"Archivos","fileareas":[{"area":"feedback_files","files":[${fichero("rubrica.pdf")}]}]}]}}
            """
        )

        assertEquals(60L, detalle.momento)
        assertEquals("los intentos de Moodle empiezan en cero", 2, detalle.intento)
        assertEquals(listOf("memoria.pdf"), detalle.ficheros.map { it.nombre })
        assertEquals("<p>Mi respuesta</p>", detalle.texto)
        assertEquals("<p>Bien</p>", detalle.comentario)
        assertEquals("sin las páginas sueltas del PDF anotado", listOf("rubrica.pdf", "anotado.pdf"), detalle.devueltos.map { it.nombre })
        assertEquals(90L, detalle.corregida)
        assertFalse(detalle.borrador)
    }

    @Test
    fun `sin entregar no se inventa una fecha`() {
        val detalle = detalle(
            """{"lastattempt":{"submission":{"attemptnumber":0,"timemodified":60,"status":"new","plugins":[]},"graded":false}}"""
        )

        assertNull(detalle.momento)
        assertTrue(detalle.vacio)
    }

    @Test
    fun `un borrador se distingue de una entrega`() {
        val detalle = detalle("""{"lastattempt":{"submission":{"timemodified":60,"status":"draft"}}}""")

        assertTrue(detalle.borrador)
        assertEquals(60L, detalle.momento)
    }

    @Test
    fun `en una tarea de grupo manda la entrega del grupo`() {
        val detalle = detalle(
            """
            {"lastattempt":{"submission":{"timemodified":10,"status":"new"},
              "teamsubmission":{"timemodified":70,"status":"submitted",
                "plugins":[{"type":"file","fileareas":[{"area":"submission_files","files":[${fichero("grupo.zip")}]}]}]}}}
            """
        )

        assertEquals(70L, detalle.momento)
        assertEquals("grupo.zip", detalle.ficheros.single().nombre)
    }

    @Test
    fun `los intentos de un cuestionario, con lo que se tardo`() {
        val intentos = json.decodeFromString<IntentosCuestionarioDto>(
            """
            {"attempts":[
              {"id":2,"quiz":1,"attempt":2,"state":"inprogress","timestart":5000,"timefinish":0,"sumgrades":null},
              {"id":1,"quiz":1,"attempt":1,"state":"finished","timestart":1000,"timefinish":2500,"sumgrades":7.5}],"warnings":[]}
            """
        ).comoIntentos()

        assertEquals(listOf(1, 2), intentos.map { it.numero })
        assertEquals(1500L, intentos[0].tardanza)
        assertTrue(intentos[0].terminado)
        assertFalse(intentos[1].terminado)
        assertNull(intentos[1].tardanza)
    }
}
