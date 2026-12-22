package com.asir.moodleactividades.ui.ajustes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asir.moodleactividades.BuildConfig
import com.asir.moodleactividades.data.Conectividad
import com.asir.moodleactividades.data.InformadorMoodle
import com.asir.moodleactividades.ui.mensajeDeError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class InformeUiState(val generando: Boolean = false, val texto: String? = null)

/** El informe de cómo está montado el Moodle del centro, para poder mejorar la app con él. */
class InformeViewModel(
    private val informador: InformadorMoodle,
    private val conectividad: Conectividad
) : ViewModel() {

    private val _estado = MutableStateFlow(InformeUiState())
    val estado: StateFlow<InformeUiState> = _estado.asStateFlow()

    fun generar() {
        if (_estado.value.generando) return
        _estado.value = InformeUiState(generando = true)
        viewModelScope.launch {
            val texto = runCatching { informador.generar(BuildConfig.VERSION_NAME) }
                .getOrElse { "No se pudo generar. " + mensajeDeError(it, conectividad, "el informe") }
            _estado.value = InformeUiState(texto = texto)
        }
    }

    fun cerrar() {
        _estado.value = InformeUiState()
    }
}
