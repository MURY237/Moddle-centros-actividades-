package com.asir.moodleactividades.ui.ajustes

import android.content.Context
import androidx.lifecycle.ViewModel
import com.asir.moodleactividades.data.AjustesAvisos
import com.asir.moodleactividades.data.PreferenciasAvisos
import com.asir.moodleactividades.notificaciones.RecordatoriosWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AjustesViewModel(private val preferencias: PreferenciasAvisos) : ViewModel() {

    private val _estado = MutableStateFlow(preferencias.leer())
    val estado: StateFlow<AjustesAvisos> = _estado.asStateFlow()

    fun cambiar(nuevos: AjustesAvisos, contexto: Context) {
        preferencias.guardar(nuevos)
        _estado.value = nuevos
        // El trabajo en segundo plano lleva dentro el periodo y la hora, así que cada cambio
        // obliga a reprogramarlo.
        RecordatoriosWorker.programar(contexto, nuevos, reprogramar = true)
    }
}
