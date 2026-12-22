package com.asir.moodleactividades.data.net

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.Collections
import kotlin.concurrent.thread

/** Contra un servidor de verdad en este mismo equipo, que contesta como lo hace Moodle. */
class LotesTest {

    private lateinit var servidor: ServidorDePrueba
    private val peticiones: MutableList<Map<String, String>> = Collections.synchronizedList(mutableListOf())

    /** Qué contesta a cada petición; null, un 403 como el de un cortafuegos. */
    private var contestar: (Map<String, String>) -> String? = { "{}" }

    @Before
    fun arrancar() {
        servidor = ServidorDePrueba { campos ->
            peticiones += campos
            contestar(campos)
        }
    }

    @After
    fun parar() = servidor.parar()

    private fun cliente() = MoodleClient("http://127.0.0.1:${servidor.puerto}/", "token")

    private fun llamadas(cuantas: Int) = (1..cuantas).map { Llamada.de("mod_assign_get_submission_status", "assignid" to it) }

    /** Contesta un lote como Moodle: en orden y cortando en la primera que falla. */
    private fun comoMoodle(falla: (Int) -> Boolean): (Map<String, String>) -> String? = { campos ->
        if (campos["wsfunction"] == MoodleClient.FUNCION_LOTES) {
            val respuestas = mutableListOf<JsonObject>()
            var indice = 0
            while (campos.containsKey("requests[$indice][function]")) {
                val id = Json.parseToJsonElement(campos.getValue("requests[$indice][arguments]"))
                    .jsonObject.getValue("assignid").jsonPrimitive.content.toInt()
                if (falla(id)) {
                    respuestas += buildJsonObject {
                        put("error", true)
                        put("exception", """{"errorcode":"nopermission","message":"No puedes ver la $id"}""")
                    }
                    break
                }
                respuestas += buildJsonObject {
                    put("error", false)
                    put("data", """{"id":$id}""")
                }
                indice++
            }
            buildJsonObject { put("responses", buildJsonArray { respuestas.forEach { add(it) } }) }.toString()
        } else {
            val id = campos.getValue("assignid").toInt()
            if (falla(id)) """{"exception":"x","errorcode":"nopermission","message":"No puedes ver la $id"}""" else """{"id":$id}"""
        }
    }

    private fun ids(resultados: List<Result<String>>) = resultados.map { resultado ->
        resultado.getOrNull()?.let { Json.parseToJsonElement(it).jsonObject["id"]?.jsonPrimitive?.contentOrNull?.toInt() }
    }

    @Test
    fun `veinticinco llamadas van en tres peticiones y salen en orden`() = runBlocking {
        contestar = comoMoodle { false }

        val resultados = cliente().invocarVarias(llamadas(25))

        assertEquals((1..25).toList(), ids(resultados))
        assertEquals(3, peticiones.size)
        assertTrue(peticiones.all { it["wsfunction"] == MoodleClient.FUNCION_LOTES && it["wstoken"] == "token" })
    }

    @Test
    fun `lo que Moodle deja sin hacer tras un fallo se vuelve a pedir`() = runBlocking {
        contestar = comoMoodle { it == 4 }

        val resultados = cliente().invocarVarias(llamadas(10))

        assertEquals(listOf(1, 2, 3, null, 5, 6, 7, 8, 9, 10), ids(resultados))
        assertEquals("nopermission", (resultados[3].exceptionOrNull() as MoodleException).codigo)
        assertEquals(2, peticiones.size)
    }

    @Test
    fun `si fallan muchas se termina de una en una`() = runBlocking {
        contestar = comoMoodle { it % 2 == 0 }

        val resultados = cliente().invocarVarias(llamadas(10))

        assertEquals(listOf(1, null, 3, null, 5, null, 7, null, 9, null), ids(resultados))
        // Tres cortes agrupando y las cuatro que quedaban, sueltas.
        assertEquals(3 + 4, peticiones.size)
    }

    @Test
    fun `un centro que no agrupa recibe las llamadas sueltas y no se le vuelve a insistir`() = runBlocking {
        val normal = comoMoodle { false }
        contestar = { campos ->
            if (campos["wsfunction"] == MoodleClient.FUNCION_LOTES) {
                """{"exception":"x","errorcode":"accessexception","message":"Función no disponible"}"""
            } else {
                normal(campos)
            }
        }

        assertEquals((1..5).toList(), ids(cliente().invocarVarias(llamadas(5))))
        assertEquals((1..5).toList(), ids(cliente().invocarVarias(llamadas(5))))
        assertEquals(1, peticiones.count { it["wsfunction"] == MoodleClient.FUNCION_LOTES })
    }

    @Test
    fun `un cortafuegos que rechaza el lote no deja sin datos`() = runBlocking {
        val normal = comoMoodle { false }
        contestar = { campos -> if (campos["wsfunction"] == MoodleClient.FUNCION_LOTES) null else normal(campos) }

        assertEquals((1..3).toList(), ids(cliente().invocarVarias(llamadas(3))))
    }

    @Test
    fun `con la sesion caducada no se repite cada llamada`() = runBlocking {
        contestar = { """{"exception":"x","errorcode":"invalidtoken","message":"Token no válido"}""" }

        val resultados = cliente().invocarVarias(llamadas(8))

        assertTrue(resultados.all { (it.exceptionOrNull() as MoodleException).esTokenInvalido })
        assertEquals(1, peticiones.size)
    }

    @Test
    fun `los argumentos anidados se aplanan como los pide REST`() {
        val llamada = Llamada.de(
            "core_course_get_contents",
            "courseid" to 7,
            "options" to listOf(mapOf("name" to "excludecontents", "value" to false)),
            "sin" to null
        )

        assertEquals(
            mapOf("courseid" to "7", "options[0][name]" to "excludecontents", "options[0][value]" to "0"),
            llamada.comoRest()
        )
        assertEquals(JsonPrimitive(7), llamada.argumentos["courseid"])
    }
}

/** Un servidor HTTP mínimo: el que trae Java no está en el classpath de Android. */
private class ServidorDePrueba(private val contestar: (Map<String, String>) -> String?) {

    private val zocalo = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    val puerto: Int get() = zocalo.localPort

    init {
        thread(isDaemon = true) {
            while (true) {
                val conexion = try {
                    zocalo.accept()
                } catch (_: IOException) {
                    break
                }
                thread(isDaemon = true) { conexion.use(::atender) }
            }
        }
    }

    fun parar() = zocalo.close()

    private fun atender(conexion: Socket) {
        val entrada = conexion.getInputStream().buffered()
        fun linea() = buildString {
            while (true) {
                val letra = entrada.read()
                if (letra < 0 || letra == '\n'.code) break
                if (letra != '\r'.code) append(letra.toChar())
            }
        }
        linea()
        var largo = 0
        while (true) {
            val cabecera = linea()
            if (cabecera.isEmpty()) break
            if (cabecera.startsWith("Content-Length:", ignoreCase = true)) largo = cabecera.substringAfter(':').trim().toInt()
        }
        val campos = String(ByteArray(largo) { entrada.read().toByte() }).split('&').associate {
            URLDecoder.decode(it.substringBefore('='), "UTF-8") to URLDecoder.decode(it.substringAfter('='), "UTF-8")
        }
        val cuerpo = contestar(campos)?.toByteArray() ?: ByteArray(0)
        val estado = if (cuerpo.isEmpty()) "403 Forbidden" else "200 OK"
        conexion.getOutputStream().apply {
            write("HTTP/1.1 $estado\r\nContent-Length: ${cuerpo.size}\r\nConnection: close\r\n\r\n".toByteArray())
            write(cuerpo)
            flush()
        }
    }
}
