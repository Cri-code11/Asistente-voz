# Asistente Casa

App Android que funciona como asistente por voz en español para controlar el aire acondicionado Hisense (ConnectLife) y ampolletas Wi-Fi, y responder preguntas con IA.

Está pensada para un celular fijo en la casa, siempre enchufado, usado como panel de control.

## Estado

**Etapa 1: voz con la app abierta.** Tocas el micrófono, la app reconoce lo que dices en español de Chile, lo muestra en pantalla y lo repite en voz alta.

| Etapa | Qué agrega | Estado |
| --- | --- | --- |
| 1 | Esqueleto, reconocimiento de voz `es-CL` y respuesta hablada | En curso |
| 2 | Intérprete de comandos con aire y luces simulados | Pendiente |
| 3 | Preguntas a la IA (API de Claude) | Pendiente |
| 4 | Servicio en primer plano y palabra de activación | Pendiente |
| 5 | Aire Hisense (ConnectLife) y ampolletas reales | Pendiente |
| 6 | Pulido: modo panel, historial, ajustes | Pendiente |

## Cómo abrirlo

1. Clona el repo y ábrelo en Android Studio (rama `master` una vez hecho el merge).
2. Deja que Gradle sincronice. Si Android Studio sugiere actualizar versiones, se puede aceptar.
3. Conecta el celular con depuración USB activada y presiona Run.
4. La primera vez, al tocar el micrófono, acepta el permiso de grabar audio.

Requisitos: Android 10 o superior, y la app de Google instalada (es la que provee el reconocimiento de voz). Para que funcione sin internet, descarga el paquete de voz en español en Ajustes > Google > Voz.

## Estructura

```
app/src/main/java/cl/yiyo0o/appmicasa/
├── MainActivity.kt          Permisos y arranque de la pantalla
├── AsistenteViewModel.kt    Estado de la conversación
├── voz/
│   ├── ReconocedorVoz.kt    Reconocimiento de voz (SpeechRecognizer)
│   └── Hablante.kt          Respuesta en voz (TextToSpeech)
└── ui/
    ├── PantallaPrincipal.kt Pantalla con conversación y botón de micrófono
    └── theme/Theme.kt       Tema oscuro para modo panel
```

Cada push compila el APK en GitHub Actions; se puede descargar desde la pestaña Actions.
