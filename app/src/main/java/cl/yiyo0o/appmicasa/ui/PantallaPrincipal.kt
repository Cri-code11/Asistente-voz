package cl.yiyo0o.appmicasa.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import cl.yiyo0o.appmicasa.EstadoAsistente
import cl.yiyo0o.appmicasa.R
import cl.yiyo0o.appmicasa.Mensaje
import cl.yiyo0o.appmicasa.UiAsistente
import cl.yiyo0o.appmicasa.dispositivos.EstadoCasa
import cl.yiyo0o.appmicasa.dispositivos.Luz
import cl.yiyo0o.appmicasa.ui.theme.AppMiCasaTheme
import cl.yiyo0o.appmicasa.voz.Exigencia

@Composable
fun PantallaPrincipal(
    ui: UiAsistente,
    casa: EstadoCasa,
    tienePermiso: Boolean,
    alTocarMicrofono: () -> Unit,
    alAlternarAire: () -> Unit,
    alCambiarTemperatura: (Int) -> Unit,
    alCambiarModo: () -> Unit,
    alAlternarLuz: (String) -> Unit,
    alCambiarEscucha: (Boolean) -> Unit,
    exigencia: Exigencia = Exigencia.PREDETERMINADA,
    alCambiarExigencia: (Exigencia) -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(16.dp),
    ) {
        Text(
            text = "Asistente Casa",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (ui.diagnostico.isNotBlank()) {
            Text(
                text = ui.diagnostico,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = textoEstado(ui.estado),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(16.dp))

        TarjetaEscucha(
            escucha = ui.escucha,
            alCambiar = alCambiarEscucha,
            exigencia = exigencia,
            alCambiarExigencia = alCambiarExigencia,
        )
        Spacer(Modifier.height(12.dp))
        PanelCasa(
            casa = casa,
            alAlternarAire = alAlternarAire,
            alCambiarTemperatura = alCambiarTemperatura,
            alCambiarModo = alCambiarModo,
            alAlternarLuz = alAlternarLuz,
        )
        Spacer(Modifier.height(16.dp))

        Conversacion(
            mensajes = ui.mensajes,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )

        if (ui.textoParcial.isNotBlank()) {
            Text(
                text = ui.textoParcial,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        ui.error?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        if (!tienePermiso) {
            Text(
                text = "Toca el micrófono para dar permiso de grabar audio.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val escuchando = ui.estado == EstadoAsistente.ESCUCHANDO
            FilledIconButton(
                onClick = alTocarMicrofono,
                modifier = Modifier.size(96.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (escuchando) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.primary,
                ),
            ) {
                Icon(
                    painter = painterResource(if (escuchando) R.drawable.ic_stop else R.drawable.ic_mic),
                    contentDescription = if (escuchando) "Dejar de escuchar" else "Hablar",
                    modifier = Modifier.size(48.dp),
                )
            }
        }
    }
}

@Composable
private fun Conversacion(mensajes: List<Mensaje>, modifier: Modifier = Modifier) {
    val estadoLista = rememberLazyListState()
    LaunchedEffect(mensajes.size) {
        if (mensajes.isNotEmpty()) estadoLista.animateScrollToItem(mensajes.lastIndex)
    }
    if (mensajes.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(
                text = "Toca el micrófono y di algo como\n\"prende el aire en frío a 22\"\n\"apaga la luz\" o \"¿cómo está el clima?\".",
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    LazyColumn(
        state = estadoLista,
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(mensajes) { mensaje -> Burbuja(mensaje) }
    }
}

@Composable
private fun Burbuja(mensaje: Mensaje) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (mensaje.deUsuario) Arrangement.End else Arrangement.Start,
    ) {
        Text(
            text = mensaje.texto,
            style = MaterialTheme.typography.bodyLarge,
            color = if (mensaje.deUsuario) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .background(
                    color = if (mensaje.deUsuario) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

private fun textoEstado(estado: EstadoAsistente) = when (estado) {
    EstadoAsistente.EN_ESPERA -> "En espera"
    EstadoAsistente.ESCUCHANDO -> "Escuchando…"
    EstadoAsistente.PENSANDO -> "Pensando…"
    EstadoAsistente.HABLANDO -> "Hablando…"
}

@Preview
@Composable
private fun VistaPrevia() {
    AppMiCasaTheme {
        PantallaPrincipal(
            ui = UiAsistente(
                mensajes = listOf(
                    Mensaje(true, "prende el aire"),
                    Mensaje(false, "Listo, prendí el aire."),
                ),
            ),
            casa = EstadoCasa(luces = listOf(Luz("pieza", "pieza", encendida = true))),
            tienePermiso = true,
            alTocarMicrofono = {},
            alAlternarAire = {},
            alCambiarTemperatura = {},
            alCambiarModo = {},
            alAlternarLuz = {},
            alCambiarEscucha = {},
        )
    }
}
