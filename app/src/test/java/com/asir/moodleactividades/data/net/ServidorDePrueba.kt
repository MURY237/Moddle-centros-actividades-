package com.asir.moodleactividades.data.net

import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import kotlin.concurrent.thread

/** Un servidor HTTP mínimo: el que trae Java no está en el classpath de Android. */
internal class ServidorDePrueba(private val contestar: (Map<String, String>) -> String?) {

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
