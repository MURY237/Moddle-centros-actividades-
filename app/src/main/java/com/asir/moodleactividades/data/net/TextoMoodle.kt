package com.asir.moodleactividades.data.net

private val ENTIDADES = mapOf(
    "&nbsp;" to " ",
    "&amp;" to "&",
    "&lt;" to "<",
    "&gt;" to ">",
    "&quot;" to "\"",
    "&#39;" to "'",
    "&apos;" to "'"
)

/**
 * Moodle formatea las notas para la web, así que llegan con etiquetas y entidades HTML:
 * sin limpiarlas, un «100,00&nbsp;/&nbsp;100,00» se lee en pantalla como «100,00 &».
 */
fun limpiarHtml(texto: String): String {
    var limpio = texto.replace(Regex("<[^>]*>"), " ")
    ENTIDADES.forEach { (entidad, caracter) -> limpio = limpio.replace(entidad, caracter) }
    return limpio
        .replace(Regex("&[a-zA-Z]{2,10};|&#[0-9]{1,5};"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}

/** De «8,00 / 10,00» interesa solo el «8,00»: el máximo se muestra aparte. */
fun notaVisible(bruta: String): String = limpiarHtml(bruta).substringBefore('/').trim()

/**
 * Un texto largo de Moodle (el comentario de una corrección) en texto plano, conservando los
 * párrafos: [limpiarHtml] lo juntaría todo en una línea. Se recorta a [maximo] caracteres,
 * porque se guarda en la copia de las notas y en el registro de movimientos.
 */
fun parrafos(html: String?, maximo: Int = 600): String {
    if (html.isNullOrBlank()) return ""
    // Los saltos de línea del propio HTML son espacios: los párrafos los marcan las etiquetas.
    // Las de bloque separan; las de dentro del texto (negrita, enlaces…) se quitan sin dejar
    // hueco, o «<b>trabajo</b>.» se leería «trabajo .».
    val texto = html
        .replace(Regex("\\s+"), " ")
        .replace(Regex("(?i)<br\\s*/?>|</p>|</div>|</li>|</h[1-6]>"), "\n")
        .replace(Regex("(?i)</?(p|div|li|ul|ol|table|tr|td|th|h[1-6])(\\s[^>]*)?/?>"), " ")
        .replace(Regex("<[^>]*>"), "")
        .split('\n')
        .map(::limpiarHtml)
        .filter { it.isNotBlank() }
        .joinToString("\n")
    return if (texto.length <= maximo) texto else texto.take(maximo - 1).trimEnd() + "…"
}
