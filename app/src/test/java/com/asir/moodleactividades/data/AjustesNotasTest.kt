package com.asir.moodleactividades.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AjustesNotasTest {

    @Test
    fun `lo corregido hasta la 2_11 se encuentra aunque la asignatura ya no lleve entidades`() {
        assertEquals("Redes & Sistemas|Práctica 1", claveAlDia("Redes &amp; Sistemas|Práctica 1"))
        assertEquals("Redes|Práctica 1", claveAlDia("Redes|Práctica 1"))
        assertEquals("solo se toca la asignatura", "Redes|A &amp; B | C", claveAlDia("Redes|A &amp; B | C"))
        val enlace = "https://m.es/mod/assign/view.php?id=1"
        assertEquals(enlace, claveAlDia(enlace))
    }
}
