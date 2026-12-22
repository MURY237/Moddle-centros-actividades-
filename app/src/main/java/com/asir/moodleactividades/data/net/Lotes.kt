package com.asir.moodleactividades.data.net

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Una llamada a un servicio de Moodle. Los argumentos van como JSON porque es lo que pide la
 * llamada agrupada; [comoRest] los aplana a la forma «opciones[0][name]» de las sueltas.
 */
data class Llamada(val funcion: String, val argumentos: JsonObject) {

    fun comoRest(): Map<String, String> = buildMap {
        argumentos.forEach { (clave, valor) -> aplanar(clave, valor, this) }
    }

    private fun aplanar(clave: String, valor: JsonElement, salida: MutableMap<String, String>) {
        when (valor) {
            is JsonNull -> Unit
            is JsonPrimitive -> salida[clave] = when (valor.content) {
                // Los booleanos de PHP: «false» como texto sería verdadero.
                "true" -> if (valor.isString) valor.content else "1"
                "false" -> if (valor.isString) valor.content else "0"
                else -> valor.content
            }
            is JsonArray -> valor.forEachIndexed { indice, elemento -> aplanar("$clave[$indice]", elemento, salida) }
            is JsonObject -> valor.forEach { (interna, elemento) -> aplanar("$clave[$interna]", elemento, salida) }
        }
    }

    companion object {
        fun de(funcion: String, vararg argumentos: Pair<String, Any?>) = Llamada(
            funcion,
            JsonObject(argumentos.associate { (clave, valor) -> clave to aJson(valor) })
        )

        private fun aJson(valor: Any?): JsonElement = when (valor) {
            null -> JsonNull
            is Number -> JsonPrimitive(valor)
            is Boolean -> JsonPrimitive(valor)
            is List<*> -> JsonArray(valor.map(::aJson))
            is Map<*, *> -> JsonObject(valor.entries.associate { (clave, v) -> clave.toString() to aJson(v) })
            else -> JsonPrimitive(valor.toString())
        }
    }
}

/** Lo que devuelve tool_mobile_call_external_functions. */
@Serializable
internal data class RespuestaLoteDto(val responses: List<RespuestaDeLoteDto> = emptyList())

@Serializable
internal data class RespuestaDeLoteDto(
    val error: Boolean = false,
    /** El resultado, como texto JSON dentro del JSON. */
    val data: String? = null,
    val exception: String? = null
)

@Serializable
internal data class ExcepcionLoteDto(
    @SerialName("errorcode") val codigo: String? = null,
    val message: String? = null
)
