package cl.yiyo0o.appmicasa.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cl.yiyo0o.appmicasa.dispositivos.EstadoAire
import cl.yiyo0o.appmicasa.dispositivos.EstadoCasa

/** Tarjetas del aire y las luces, que se pueden tocar además de usar la voz. */
@Composable
fun PanelCasa(
    casa: EstadoCasa,
    alAlternarAire: () -> Unit,
    alCambiarTemperatura: (Int) -> Unit,
    alCambiarModo: () -> Unit,
    alAlternarLuz: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TarjetaAire(casa.aire, alAlternarAire, alCambiarTemperatura, alCambiarModo)
        if (casa.luces.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                casa.luces.forEach { luz ->
                    FilterChip(
                        selected = luz.encendida,
                        onClick = { alAlternarLuz(luz.id) },
                        label = {
                            Text(
                                text = "Luz ${luz.pieza}" + if (luz.encendida && luz.brillo < 100) " ${luz.brillo}%" else "",
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TarjetaAire(
    aire: EstadoAire,
    alAlternarAire: () -> Unit,
    alCambiarTemperatura: (Int) -> Unit,
    alCambiarModo: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Aire",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (aire.encendido) "Encendido" else "Apagado",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(8.dp))
                Switch(checked = aire.encendido, onCheckedChange = { alAlternarAire() })
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(
                    onClick = { alCambiarTemperatura(-1) },
                    enabled = aire.temperatura > EstadoAire.TEMP_MIN,
                ) { Text("−", style = MaterialTheme.typography.titleLarge) }
                Text(
                    text = "${aire.temperatura}°",
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (aire.encendido) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .widthIn(min = 96.dp),
                )
                FilledTonalButton(
                    onClick = { alCambiarTemperatura(1) },
                    enabled = aire.temperatura < EstadoAire.TEMP_MAX,
                ) { Text("+", style = MaterialTheme.typography.titleLarge) }
                Spacer(Modifier.weight(1f))
                AssistChip(
                    onClick = alCambiarModo,
                    label = { Text("Modo ${aire.modo.nombre}") },
                )
            }
        }
    }
}
