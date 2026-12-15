package com.asir.moodleactividades.data.net

import org.junit.Assert.assertEquals
import org.junit.Test

class TextoMoodleTest {

    @Test
    fun `el espacio duro de Moodle no se cuela como un ampersand`() {
        assertEquals("100,00", notaVisible("100,00&nbsp;/&nbsp;100,00"))
    }

    @Test
    fun `quita las etiquetas con las que Moodle envuelve la nota`() {
        assertEquals("8,50", notaVisible("<span class=\"grade\">8,50 / 10,00</span>"))
    }

    @Test
    fun `conserva la nota cuando viene sin adornos`() {
        assertEquals("7", notaVisible("7"))
        assertEquals("Aprobado", notaVisible("Aprobado"))
    }

    @Test
    fun `descarta cualquier entidad html que no conozca`() {
        assertEquals("9,25", notaVisible("9,25&thinsp;&#8201;/ 10"))
    }

    @Test
    fun `restaura el ampersand escrito como entidad`() {
        assertEquals("Apto & Mención", limpiarHtml("Apto &amp; Mención"))
    }

    @Test
    fun `colapsa los espacios que deja la limpieza`() {
        assertEquals("Bien hecho", limpiarHtml("<b>Bien</b>&nbsp;&nbsp;<i>hecho</i>"))
    }

    @Test
    fun `el comentario de una corrección conserva sus párrafos`() {
        assertEquals(
            "Buen trabajo.\nRevisa el apartado 3 & la memoria.",
            parrafos("<p>Buen <b>trabajo</b>.</p><p>Revisa el apartado 3 &amp; la memoria.</p>")
        )
        assertEquals("Una\nDos", parrafos("Una<br/>Dos<br>"))
        assertEquals("Una frase partida", parrafos("<p>Una frase\npartida</p>"))
    }

    @Test
    fun `un comentario vacío o muy largo se queda en lo justo`() {
        assertEquals("", parrafos(null))
        assertEquals("", parrafos("<p>&nbsp;</p>"))
        assertEquals("abcd…", parrafos("abcdefghij", maximo = 5))
    }
}
