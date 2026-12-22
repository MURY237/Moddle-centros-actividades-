package com.asir.moodleactividades.ui.componentes

import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.text.style.BulletSpan
import android.text.style.ClickableSpan
import android.text.style.URLSpan
import android.view.View
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.text.HtmlCompat
import com.asir.moodleactividades.domain.Adjunto
import com.asir.moodleactividades.ui.esEnlaceWeb
import java.net.URLDecoder

/**
 * Un texto escrito en Moodle, con sus listas, negritas y enlaces. Lo pinta un TextView, que es
 * más fiel que reconstruirlo a mano.
 *
 * Los enlaces a ficheros del propio Moodle van a [alAbrirFichero]: en el navegador piden una
 * sesión que no tiene y daban error. Y solo se dejan los que llevan a una página o a un
 * correo: con otro esquema, un texto podría lanzar cualquier cosa del móvil.
 */
@Composable
fun TextoHtml(
    html: String,
    modifier: Modifier = Modifier,
    tamano: Float = 15f,
    alAbrirFichero: ((Adjunto) -> Unit)? = null
) {
    val colorTexto = MaterialTheme.colorScheme.onSurface.toArgb()
    val colorEnlace = MaterialTheme.colorScheme.primary.toArgb()
    val abrir by rememberUpdatedState(alAbrirFichero)

    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { contexto ->
            TextView(contexto).apply {
                textSize = tamano
                setLineSpacing(0f, 1.15f)
                movementMethod = LinkMovementMethod.getInstance()
            }
        },
        update = { vista ->
            vista.setTextColor(colorTexto)
            vista.setLinkTextColor(colorEnlace)
            vista.text = conEnlacesSeguros(html) { adjunto -> abrir?.invoke(adjunto) }
                .conVinetas(vista.resources.displayMetrics.density, colorTexto)
        }
    )
}

/** Las viñetas de Android van pegadas al texto: dos píxeles de hueco. */
private fun SpannableStringBuilder.conVinetas(densidad: Float, color: Int): Spanned {
    getSpans(0, length, BulletSpan::class.java).forEach { vineta ->
        val inicio = getSpanStart(vineta)
        val fin = getSpanEnd(vineta)
        val como = getSpanFlags(vineta)
        removeSpan(vineta)
        setSpan(BulletSpan((10 * densidad).toInt(), color, (2.5f * densidad).toInt()), inicio, fin, como)
    }
    return this
}

private fun conEnlacesSeguros(html: String, alAbrirFichero: (Adjunto) -> Unit): SpannableStringBuilder {
    val texto = SpannableStringBuilder(HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT))
    // fromHtml deja los saltos del último párrafo: un hueco vacío debajo del texto.
    while (texto.isNotEmpty() && texto.last().isWhitespace()) texto.delete(texto.length - 1, texto.length)

    texto.getSpans(0, texto.length, URLSpan::class.java).forEach { enlace ->
        val inicio = texto.getSpanStart(enlace)
        val fin = texto.getSpanEnd(enlace)
        val fichero = ficheroDe(enlace.url)
        when {
            fichero != null -> {
                texto.removeSpan(enlace)
                texto.setSpan(
                    object : ClickableSpan() {
                        override fun onClick(vista: View) = alAbrirFichero(fichero)
                    },
                    inicio, fin, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
            !esEnlaceWeb(enlace.url) && !enlace.url.startsWith("mailto:", ignoreCase = true) -> texto.removeSpan(enlace)
        }
    }
    return texto
}

/** Un fichero servido por Moodle, que pide el token de la app; null si es otro enlace. */
internal fun ficheroDe(url: String): Adjunto? {
    if (!esEnlaceWeb(url) || "/webservice/pluginfile.php/" !in url) return null
    val nombre = url.substringBefore('?').substringAfterLast('/')
        .let { runCatching { URLDecoder.decode(it.replace("+", "%2B"), "UTF-8") }.getOrDefault(it) }
    return Adjunto(nombre = nombre.ifBlank { "fichero" }, url = url)
}
