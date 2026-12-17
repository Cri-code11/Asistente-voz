package cl.yiyo0o.appmicasa.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cl.yiyo0o.appmicasa.EstadoEscucha
import cl.yiyo0o.appmicasa.voz.Exigencia
import cl.yiyo0o.appmicasa.voz.PalabraActivacion

/** Interruptor de la escucha siempre activa, con su estado. */
@Composable
fun TarjetaEscucha(
    escucha: EstadoEscucha,
    alCambiar: (Boolean) -> Unit,
    exigencia: Exigencia,
    alCambiarExigencia: (Exigencia) -> Unit,
    modifier: Modifier = Modifier,
) {
    val encendida = escucha is EstadoEscucha.Activa || escucha is EstadoEscucha.Preparando
    val detalle = when (escucha) {
        EstadoEscucha.Desactivada -> "Desactivada. Usa el botón del micrófono."
        is EstadoEscucha.Preparando -> escucha.progreso?.let { "Descargando el modelo de voz: $it%" }
            ?: "Preparando…"
        EstadoEscucha.Activa -> "Di \"${PalabraActivacion.FRASE}\" para hablarme, aunque la pantalla esté apagada."
        is EstadoEscucha.Error -> escucha.mensaje
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Escucha siempre activa",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = detalle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (escucha is EstadoEscucha.Error) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = encendida, onCheckedChange = alCambiar)
        }
        if (encendida) {
            Text(
                text = "Exigencia con \"${PalabraActivacion.FRASE}\" (súbela si se activa sola)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Exigencia.entries.forEach { nivel ->
                    FilterChip(
                        selected = nivel == exigencia,
                        onClick = { alCambiarExigencia(nivel) },
                        label = { Text(nivel.etiqueta) },
                    )
                }
            }
        }
        }
    }
}
