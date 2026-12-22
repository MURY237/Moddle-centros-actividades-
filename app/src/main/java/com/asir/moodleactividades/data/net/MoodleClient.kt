package com.asir.moodleactividades.data.net

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.scalars.ScalarsConverterFactory
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class MoodleClient(
    val urlSitio: String,
    private val token: String? = null
) {

    private val servicio: MoodleService = Retrofit.Builder()
        .baseUrl(urlSitio)
        .client(httpCompartido)
        .addConverterFactory(ScalarsConverterFactory.create())
        .build()
        .create(MoodleService::class.java)

    suspend fun pedirToken(usuario: String, contrasena: String): String {
        val crudo = servicio.obtenerToken(
            mapOf(
                "username" to usuario,
                "password" to contrasena,
                "service" to SERVICIO_MOVIL
            )
        )
        val objeto = json.parseToJsonElement(crudo) as? JsonObject
            ?: throw MoodleException(null, "Respuesta inesperada del servidor Moodle.")

        objeto.texto("token")?.let { return it }

        throw MoodleException(
            objeto.texto("errorcode"),
            objeto.texto("error") ?: objeto.texto("message") ?: "No se pudo iniciar sesión."
        )
    }

    suspend fun invocar(funcion: String, parametros: Map<String, String> = emptyMap()): String {
        val autenticacion = token ?: throw MoodleException(null, "Sesión no iniciada.")
        val crudo = servicio.llamar(
            buildMap {
                put("wstoken", autenticacion)
                put("wsfunction", funcion)
                put("moodlewsrestformat", "json")
                putAll(parametros)
            }
        )
        comprobarError(json.parseToJsonElement(crudo))
        return crudo
    }

    suspend fun invocar(llamada: Llamada): String = invocar(llamada.funcion, llamada.comoRest())

    /**
     * Muchas llamadas en pocas peticiones, como hace la app oficial: preguntar por la entrega
     * de cien tareas son diez peticiones y no cien. Cada una sale con su resultado o su fallo,
     * en el mismo orden, y nunca lanza por el fallo de una sola.
     *
     * Si el centro no abre la llamada agrupada, o su cortafuegos la rechaza, se hacen de una
     * en una y ese sitio no se vuelve a intentar agrupar hasta el próximo arranque.
     */
    suspend fun invocarVarias(
        llamadas: List<Llamada>,
        porLote: Int = LLAMADAS_POR_LOTE,
        aLaVez: Int = PETICIONES_A_LA_VEZ
    ): List<Result<String>> = coroutineScope {
        val limitador = Semaphore(aLaVez)
        if (llamadas.size < 2 || urlSitio in sitiosSinLotes) {
            return@coroutineScope sueltas(llamadas, limitador)
        }
        llamadas.chunked(porLote.coerceAtLeast(1))
            .map { lote -> async { enLote(lote, limitador) } }
            .awaitAll()
            .flatten()
    }

    private suspend fun enLote(lote: List<Llamada>, limitador: Semaphore): List<Result<String>> {
        val resultados = mutableListOf<Result<String>>()
        var fallos = 0
        while (resultados.size < lote.size) {
            val resto = lote.drop(resultados.size)
            // Moodle corta el lote en la primera llamada que falla y no hace las siguientes: si
            // fallan muchas, volver a agrupar en cada corte saldría más caro que ir sueltas.
            if (resto.size == 1 || fallos >= CORTES_POR_LOTE || urlSitio in sitiosSinLotes) {
                resultados += sueltas(resto, limitador)
                break
            }
            val intento = runCatching { limitador.withPermit { pedirLote(resto) } }
            val respuestas = intento.getOrElse { fallo ->
                if (fallo is CancellationException) throw fallo
                // Sin red o con el token anulado, de una en una fallaría igual y tardaría más.
                // «accessexception» no cuenta: Moodle dice lo mismo de una función no abierta.
                if (fallo is IOException || (fallo is MoodleException && fallo.codigo == "invalidtoken")) {
                    return resultados + resto.map { Result.failure(fallo) }
                }
                sitiosSinLotes += urlSitio
                emptyList()
            }
            resultados += respuestas.take(resto.size)
            if (respuestas.lastOrNull()?.isFailure == true) fallos++
            // Un lote que no contesta nada no avanza: el resto, suelto.
            if (respuestas.isEmpty()) {
                resultados += sueltas(resto, limitador)
                break
            }
        }
        return resultados
    }

    private suspend fun sueltas(llamadas: List<Llamada>, limitador: Semaphore): List<Result<String>> = coroutineScope {
        llamadas.map { llamada ->
            async {
                limitador.withPermit { runCatching { invocar(llamada) } }
                    .onFailure { if (it is CancellationException) throw it }
            }
        }.awaitAll()
    }

    private suspend fun pedirLote(lote: List<Llamada>): List<Result<String>> {
        val crudo = invocar(
            FUNCION_LOTES,
            buildMap {
                lote.forEachIndexed { indice, llamada ->
                    put("requests[$indice][function]", llamada.funcion)
                    put("requests[$indice][arguments]", llamada.argumentos.toString())
                }
            }
        )
        return decodificar<RespuestaLoteDto>(crudo).responses.map { respuesta ->
            if (!respuesta.error) {
                Result.success(respuesta.data ?: "null")
            } else {
                val detalle = respuesta.exception?.let { texto ->
                    runCatching { json.decodeFromString<ExcepcionLoteDto>(texto) }.getOrNull()
                }
                Result.failure(MoodleException(detalle?.codigo, detalle?.message ?: "Error de Moodle."))
            }
        }
    }

    private fun comprobarError(elemento: JsonElement) {
        val objeto = elemento as? JsonObject ?: return
        val codigo = objeto.texto("errorcode") ?: return
        throw MoodleException(
            codigo,
            objeto.texto("message") ?: objeto.texto("error") ?: "Error de Moodle ($codigo)."
        )
    }

    companion object {
        const val SERVICIO_MOVIL = "moodle_mobile_app"
        const val FUNCION_LOTES = "tool_mobile_call_external_functions"

        /** Las mismas que agrupa la app oficial. */
        const val LLAMADAS_POR_LOTE = 10
        private const val PETICIONES_A_LA_VEZ = 3
        private const val CORTES_POR_LOTE = 3

        /** Los que han rechazado la llamada agrupada desde que arrancó la app. */
        private val sitiosSinLotes: MutableSet<String> = ConcurrentHashMap.newKeySet()
        const val USER_AGENT = "MoodleActividades (Android)"

        /** Descarga una página cualquiera del sitio; null si no se pudo leer. */
        fun descargarTexto(url: String): String? = runCatching {
            val peticion = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .build()
            httpCompartido.newCall(peticion).execute().use { it.body?.string() }
        }.getOrNull()

        /**
         * Baja un archivo de `pluginfile.php` a [destino]. Devuelve false y no deja restos si
         * el servidor no lo sirvió, para que un archivo a medias no se quede en la caché.
         *
         * Se escribe primero en un «.parte» y se renombra al terminar: si la app moría a mitad
         * de la descarga, el archivo cortado se quedaba y luego se abría como si estuviera bien.
         */
        fun descargarArchivo(url: String, destino: File): Boolean {
            val parte = File(destino.path + ".parte")
            val correcto = runCatching {
                val peticion = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .build()
                httpCompartido.newCall(peticion).execute().use { respuesta ->
                    val cuerpo = respuesta.body
                    if (!respuesta.isSuccessful || cuerpo == null) return@use false
                    // Un token caducado no da un 403: pluginfile.php responde 200 con un JSON
                    // de error que, sin mirar el tipo, se guardaría como si fuera el documento.
                    if (cuerpo.contentType()?.subtype.equals("json", ignoreCase = true)) {
                        return@use false
                    }
                    destino.parentFile?.mkdirs()
                    cuerpo.byteStream().use { entrada ->
                        parte.outputStream().use { salida -> entrada.copyTo(salida) }
                    }
                    destino.delete()
                    parte.renameTo(destino)
                }
            }.getOrDefault(false)
            if (!correcto) runCatching { parte.delete(); destino.delete() }
            return correcto
        }

        /**
         * Uno solo para toda la app: se crea un cliente por carga y por sitio, y con uno nuevo
         * cada vez se acumulan hilos y cada petición rehace el saludo TLS.
         */
        private val httpCompartido: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            // Sin User-Agent propio OkHttp manda el suyo, que los cortafuegos de centro filtran.
            .addInterceptor { cadena ->
                cadena.proceed(
                    cadena.request().newBuilder()
                        .header("User-Agent", USER_AGENT)
                        .build()
                )
            }
            .build()

        val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            isLenient = true
        }

        fun JsonObject.texto(clave: String): String? =
            this[clave]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

        /**
         * La URL se copia normalmente desde la barra del navegador, sin esquema y con la ruta
         * de la página en la que estaba el usuario colgando del final.
         *
         * Siempre sale en HTTPS, también si se escribió «http://»: la app no deja pasar tráfico
         * en claro, y por ahí irían la contraseña y el token.
         */
        fun normalizarUrl(entrada: String): String {
            var url = entrada.trim()
            if (url.isEmpty()) return ""
            if (url.startsWith("http://", ignoreCase = true)) {
                url = "https://" + url.substring("http://".length)
            } else if (!url.startsWith("https://", ignoreCase = true)) {
                url = "https://$url"
            }
            url = url.substringBefore('?').substringBefore('#')
            for (ruta in RUTAS_CONOCIDAS) {
                val indice = url.indexOf(ruta)
                if (indice > 0) {
                    url = url.substring(0, indice)
                    break
                }
            }
            return url.trimEnd('/') + "/"
        }

        private val RUTAS_CONOCIDAS = listOf(
            "/login/index.php",
            "/login/token.php",
            "/webservice/",
            "/my/",
            "/course/",
            "/user/",
            "/calendar/",
            "/mod/"
        )
    }
}

inline fun <reified T> MoodleClient.decodificar(crudo: String): T =
    MoodleClient.json.decodeFromString(crudo)
