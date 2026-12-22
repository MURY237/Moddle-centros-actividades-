package com.asir.moodleactividades.integracion

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.asir.moodleactividades.AppActividades
import com.asir.moodleactividades.MainActivity
import com.asir.moodleactividades.data.AlmacenContenidos
import com.asir.moodleactividades.data.RegistroMovimientos
import com.asir.moodleactividades.data.Sesion
import com.asir.moodleactividades.data.SesionStore
import com.asir.moodleactividades.domain.EstadoActividad
import com.asir.moodleactividades.domain.TipoMovimiento
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * La app entera contra un Moodle de mentira: se abre, carga, se navega por ella y se comprueba
 * lo que enseña y lo que avisa. Como las capturas, solo se ejecuta con `-Pcapturas=true`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class AppIntegracionTest {

    @get:Rule val compose = createEmptyComposeRule()

    private val ahora = System.currentTimeMillis() / 1000
    private val app: AppActividades = ApplicationProvider.getApplicationContext()
    private lateinit var moodle: MoodleDeMentira

    @Before
    fun entrar() {
        Assume.assumeTrue(System.getProperty("capturas") == "true")
        moodle = MoodleDeMentira(ahora)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        // En el móvil lo arranca androidx.startup; aquí no pasa.
        if (!WorkManager.isInitialized()) WorkManager.initialize(app, Configuration.Builder().build())
        SesionStore(app).guardar(Sesion(moodle.url, "token", "lucia", "LUCÍA FERNÁNDEZ GARCÍA", "IES de Prueba", idUsuario = 5))
    }

    @After
    fun parar() {
        if (::moodle.isInitialized) moodle.parar()
    }

    // ---------------------------------------------------------------------- datos

    @Test
    fun `las tareas llegan con su estado, su plazo de verdad y en pocas peticiones`() = runBlocking {
        val actividades = app.dependencias.repositorio.cargarActividades().associateBy { it.nombre }

        val vlan = actividades.getValue("Práctica 3: VLAN")
        assertEquals(EstadoActividad.PENDIENTE, vlan.estado)
        assertEquals("el plazo es el de la prórroga", ahora + 5 * 86_400, vlan.fechaLimite)
        assertEquals(104L, vlan.cmid)
        val acl = actividades.getValue("Práctica 4: ACL")
        assertEquals(EstadoActividad.NO_ENTREGADA, acl.estado)
        assertEquals("aún se admite con retraso", ahora + 4 * 86_400, acl.cierre)
        val consultas = actividades.getValue("Consultas GROUP BY")
        assertEquals("8,50", consultas.nota)
        assertEquals("Gestión de Bases de Datos & SQL", consultas.curso)
        assertEquals(1800L, actividades.getValue("Cuestionario de repaso").duracion)
        assertTrue("agrupadas: ${moodle.peticiones}", moodle.peticiones.size < moodle.pedidas.size)

        val entrega = app.dependencias.repositorio.detalleDeEntrega(303)
        assertEquals("consultas.sql", entrega.ficheros.single().nombre)
        assertTrue("subconsultas" in entrega.comentario)
    }

    @Test
    fun `lo que cambia en una asignatura se apunta y se avisa una sola vez`() = runBlocking {
        val contenidos = app.dependencias.contenidos
        contenidos.cargar(ahora - 3600)
        val primera = contenidos.guardado()
        assertEquals(3, primera.asignaturas.size)
        assertEquals("la terminada no se lee", setOf(11L, 12L), primera.contenidos.keys)
        assertTrue("la primera lectura no trae novedades", RegistroMovimientos(app).leer().isEmpty())

        moodle.materialNuevo = true
        moodle.anuncioNuevo = true
        contenidos.cargar(ahora)
        contenidos.cargar(ahora + 60)

        val movimientos = RegistroMovimientos(app).leer()
        assertEquals(setOf(TipoMovimiento.MATERIAL_NUEVO, TipoMovimiento.ANUNCIO), movimientos.map { it.tipo }.toSet())
        assertEquals(2, movimientos.size)
        val canales = shadowOf(app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .allNotifications.map { it.channelId }.toSet()
        assertTrue("avisos en $canales", canales.containsAll(setOf("anuncios", "material")))
        assertEquals(ahora, AlmacenContenidos(app).contenido(11)!!.recursos.first { it.id == 106L }.novedad)
    }

    @Test
    fun `si el centro no agrupa peticiones sale todo igual`() = runBlocking {
        moodle.sinLotes = true
        app.dependencias.contenidos.cargar(ahora)

        assertEquals(setOf(11L, 12L), app.dependencias.contenidos.guardado().contenidos.keys)
        assertEquals("Bienvenida", app.dependencias.contenidos.guardado().anuncios!!.anuncios.single().titulo)
    }

    // ---------------------------------------------------------------------- pantallas

    private fun esperar(texto: String) = try {
        compose.waitUntil(15_000) {
            compose.onAllNodesWithText(texto, substring = true, ignoreCase = true).fetchSemanticsNodes().isNotEmpty()
        }
    } catch (e: ComposeTimeoutException) {
        foto("fallo")
        throw AssertionError("No sale «$texto». En pantalla: " + textosEnPantalla(), e)
    }

    private fun textosEnPantalla() = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text))
        .fetchSemanticsNodes().flatMap { it.config[SemanticsProperties.Text] }.joinToString(" | ") { it.text }

    private fun pestana(nombre: String) {
        compose.onNode(hasText(nombre) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)).performClick()
        compose.waitForIdle()
    }

    private fun foto(nombre: String) = captureScreenRoboImage("build/capturas/integracion-$nombre.png")

    @Test
    fun `se recorre la app entera sin que nada se caiga`() {
        // Una lectura de ayer, para que lo de hoy salga como nuevo.
        runBlocking { app.dependencias.contenidos.cargar(ahora - 86_400) }
        moodle.materialNuevo = true
        moodle.anuncioNuevo = true
        ActivityScenario.launch(MainActivity::class.java).use {
            esperar("Lucía")
            esperar("Cuestionario de repaso")
            esperar("Fuera de plazo")
            foto("1-inicio")

            pestana("Tareas")
            esperar("Práctica 4: ACL")
            compose.onNodeWithText("Práctica 3: VLAN").performClick()
            esperar("Entregar en Moodle")
            foto("2-ficha")
            compose.onNodeWithText("Marcar como entregada").performScrollTo().performClick()
            esperar("Quitar marca")
            atras(it)

            pestana("Asignaturas")
            esperar("Tablón de anuncios")
            foto("3-asignaturas")
            compose.onNodeWithText("Planificación y Administración de Redes").performClick()
            esperar("UD3. VLAN")
            esperar("Apuntes de ACL")
            foto("4-asignatura")
            compose.onNodeWithText("Examen de la UD3").performClick()
            esperar("Disponible desde enero")
            atras(it)
            atras(it)
            esperar("Tus asignaturas")

            pestana("Notas")
            esperar("Examen oral")
            compose.onAllNodesWithText("Gestión de Bases de Datos & SQL").onFirst().performScrollTo().performClick()
            esperar("Total en Moodle")
            foto("5-notas")
            compose.onNodeWithText("Para terminar con un").performScrollTo()
            compose.onNodeWithText("9").performClick()
            esperar("No llega")
            atras(it)

            pestana("Más")
            compose.onNodeWithText("Ajustes").performClick()
            esperar("Colores del móvil")
            compose.onNodeWithText("Oscuro").performClick()
            compose.waitForIdle()
            foto("6-ajustes-oscuro")
            atras(it)
            esperar("Cerrar sesión")
            compose.onNodeWithText("Avisos y movimientos").performClick()
            esperar("Movimientos")
            foto("7-avisos")
        }
    }

    @Test
    fun `tocar el aviso de un anuncio lo abre`() {
        moodle.anuncioNuevo = true
        val intent = Intent(app, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_SECCION, "ASIGNATURAS")
            .putExtra(MainActivity.EXTRA_CLAVE, "11/501")
        ActivityScenario.launch<MainActivity>(intent).use {
            esperar("Abrir en Moodle")
            compose.onAllNodesWithText("Cambio de fecha del examen").onFirst()
            foto("8-anuncio")
        }
    }

    @Test
    fun `el informe del Moodle no dice nombres`() = runBlocking {
        val informe = com.asir.moodleactividades.data.InformadorMoodle(SesionStore(app)).generar("3.0")

        assertTrue(informe, "Asignatura 1: 2 temas, 4 elementos" in informe)
        assertTrue(informe, "Libro 2: 3 filas" in informe)
        listOf("Luc", "Marta", "VLAN", "Redes", "8,50", "127.0.0.1").forEach { assertTrue("«$it» en:\n$informe", it !in informe) }
    }

    private fun atras(escenario: ActivityScenario<MainActivity>) {
        // Con una hoja abierta, el «atrás» es de su propia ventana.
        val hoja = compose.onAllNodes(hasContentDescription("Drag handle") or hasContentDescription("Controlador de arrastre"))
        if (hoja.fetchSemanticsNodes().isNotEmpty()) {
            androidx.test.espresso.Espresso.pressBack()
        } else {
            escenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        }
        compose.waitForIdle()
    }
}
