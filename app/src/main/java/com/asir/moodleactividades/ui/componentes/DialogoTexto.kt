package com.asir.moodleactividades.ui.componentes

import android.content.Intent
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString

/** Un texto técnico para mandarlo a quien pueda ayudar: se selecciona, se copia o se comparte. */
@Composable
fun DialogoTexto(titulo: String, texto: String, alCerrar: () -> Unit) {
    val portapapeles = LocalClipboardManager.current
    val contexto = LocalContext.current
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text(titulo) },
        text = {
            SelectionContainer {
                Text(
                    text = texto,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = {
                    val envio = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto)
                    runCatching { contexto.startActivity(Intent.createChooser(envio, titulo)) }
                }) { Text("Compartir") }
                TextButton(onClick = { portapapeles.setText(AnnotatedString(texto)) }) { Text("Copiar") }
            }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cerrar") } }
    )
}
