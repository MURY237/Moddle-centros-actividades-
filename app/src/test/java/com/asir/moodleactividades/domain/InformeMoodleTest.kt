package com.asir.moodleactividades.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InformeMoodleTest {

    private fun lista(texto: String) = Json.parseToJsonElement(texto).jsonArray
    private fun objeto(texto: String) = Json.parseToJsonElement(texto).jsonObject

    @Test
    fun `de un curso se cuentan los tipos y no se dice ningun nombre`() {
        val informe = InformeMoodle.deContenido(
            1,
            lista(
                """
                [{"id":1,"name":"Tema de Lucía","summary":"<p>Hola</p>","uservisible":true,"modules":[
                   {"id":1,"name":"Examen de Lucía Pérez","modname":"quiz","completion":2,"uservisible":false},
                   {"id":2,"name":"Apuntes","modname":"resource","contents":[{"type":"file","filename":"lucia_perez.PDF"}]},
                   {"id":3,"name":"Red","modname":"resource","contents":[{"type":"file","filename":"red.pkt"},{"type":"file","filename":"sin punto"}]}]},
                 {"id":2,"name":"Vacío","summary":"","modules":[]}]
                """
            )
        )

        assertEquals(
            """
            Asignatura 1: 2 temas, 3 elementos
              tipos: resource 2, quiz 1
              ficheros: pdf 1, pkt 1, sin extensión 1
              con candado: 1
              con seguimiento: 1
              temas con texto: 1
            """.trimIndent(),
            informe
        )
        assertFalse(informe.contains("luc", ignoreCase = true))
    }

    @Test
    fun `del libro salen las cuentas y no las notas`() {
        val informe = InformeMoodle.deLibro(
            2,
            objeto(
                """
                {"usergrades":[{"courseid":3,"userfullname":"Lucía Pérez","gradeitems":[
                  {"itemname":"Práctica","itemtype":"mod","itemmodule":"assign","gradeformatted":"8,75","percentageformatted":"87,50 %","grademax":10,"weightformatted":"50,00 %","feedback":"Muy bien"},
                  {"itemname":"Oral","itemtype":"manual","itemmodule":null,"gradeformatted":"-","grademax":10,"gradeishidden":true},
                  {"itemname":null,"itemtype":"course","gradeformatted":"8,75","grademax":10}]}]}
                """
            )
        )

        assertTrue("tipos: course 1, manual 1, mod/assign 1" in informe)
        assertTrue("con nota: 2" in informe && "ocultas: 1" in informe && "con comentario: 1" in informe)
        assertFalse("8,75" in informe)
        assertFalse("Muy bien" in informe || "Luc" in informe)
    }

    @Test
    fun `se dice que funciones faltan`() {
        val lineas = InformeMoodle.deFunciones(setOf("core_course_get_contents", "otra_cualquiera"))
        assertEquals("Funciones abiertas: 2", lineas[0])
        assertEquals("  Sí: core_course_get_contents", lineas[1])
        assertTrue("mod_assign_get_assignments" in lineas[2])
    }

    @Test
    fun `una respuesta con otra forma no rompe el informe`() {
        assertEquals("Tareas: 0", InformeMoodle.deTareas(objeto("""{"courses":null}""")))
        assertEquals("Cuestionarios: 0", InformeMoodle.deCuestionarios(objeto("{}")))
        assertEquals("Foros: 1\n  tipos: news 1", InformeMoodle.deForos(lista("""[{"type":"news"}]""")))
    }
}
