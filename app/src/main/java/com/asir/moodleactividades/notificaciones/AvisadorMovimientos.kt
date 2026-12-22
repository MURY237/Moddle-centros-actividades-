package com.asir.moodleactividades.notificaciones

import android.content.Context
import com.asir.moodleactividades.data.AjustesNotas
import com.asir.moodleactividades.data.Instantanea
import com.asir.moodleactividades.data.InstantaneaNotas
import com.asir.moodleactividades.data.OyenteContenidos
import com.asir.moodleactividades.data.OyenteMovimientos
import com.asir.moodleactividades.data.PreferenciasAvisos
import com.asir.moodleactividades.data.RegistroMovimientos
import com.asir.moodleactividades.data.SesionStore
import com.asir.moodleactividades.data.net.parrafos
import com.asir.moodleactividades.domain.Aprobado
import com.asir.moodleactividades.domain.ContenidoCurso
import com.asir.moodleactividades.domain.CopiaAnuncios
import com.asir.moodleactividades.domain.DetectorContenidos
import com.asir.moodleactividades.domain.DetectorMovimientos
import com.asir.moodleactividades.domain.Movimiento
import com.asir.moodleactividades.domain.NotasDeCurso
import com.asir.moodleactividades.domain.de

/**
 * Lo que pasa con cada consulta a Moodle, la haga la pantalla o el trabajo de fondo: se
 * detecta qué ha cambiado, se apunta en Movimientos y se avisa de lo que el alumno quiera.
 *
 * Antes solo detectaba el trabajo de fondo, comparando con la copia guardada; si el alumno
 * abría la app y refrescaba antes, la copia ya estaba al día y la nota no se avisaba nunca.
 */
class AvisadorMovimientos(contexto: Context) : OyenteMovimientos, OyenteContenidos {

    private val app = contexto.applicationContext

    override fun actividades(antes: Instantanea?, ahora: Instantanea) {
        registrarYAvisar(
            DetectorMovimientos.deActividades(
                antes = antes?.actividades,
                ahora = ahora.actividades,
                cuestionariosAntes = antes?.cuestionarios == true,
                cuestionariosAhora = ahora.cuestionarios,
                momento = ahora.momento
            )
        )
    }

    override fun notas(antes: InstantaneaNotas?, ahora: List<NotasDeCurso>, momento: Long) {
        // El aprobado, con lo que el alumno haya corregido a mano: un 1,80 sobre 2 aprueba.
        val ajustes = AjustesNotas(app).leer()
        registrarYAvisar(
            DetectorMovimientos.deNotas(
                antes = antes?.cursos,
                ahora = ahora,
                momento = momento,
                legado = antes?.legado ?: false
            ) { Aprobado.evaluar(it, ajustes.de(it)).aprobada }
        )
    }

    override fun contenidos(antes: Map<Long, ContenidoCurso>, ahora: List<ContenidoCurso>, momento: Long) =
        registrarYAvisar(DetectorContenidos.deContenidos(antes, ahora, momento))

    override fun anuncios(antes: CopiaAnuncios?, ahora: CopiaAnuncios) = registrarYAvisar(
        DetectorContenidos.deAnuncios(
            antes = antes,
            ahora = ahora,
            texto = { parrafos(it, MAX_ANUNCIO) },
            yo = SesionStore(app).leer()?.nombreCompleto.orEmpty()
        )
    )

    private companion object {
        /** El detector ya lo recorta para el aviso; esto evita limpiar un texto larguísimo. */
        const val MAX_ANUNCIO = 1_000
    }

    private fun registrarYAvisar(movimientos: List<Movimiento>) {
        if (movimientos.isEmpty()) return
        // Solo lo que no se había apuntado ya: dos cargas a la vez detectan lo mismo.
        val nuevos = RegistroMovimientos(app).anadir(movimientos)
        Recordatorios.avisarDeMovimientos(app, nuevos, PreferenciasAvisos(app).leer())
    }
}
