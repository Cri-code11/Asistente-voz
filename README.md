# Asistente Casa

App Android que funciona como asistente por voz en español para controlar el aire acondicionado Hisense (ConnectLife) y ampolletas Wi-Fi, y responder preguntas con IA.

Está pensada para un celular fijo en la casa, siempre enchufado, usado como panel de control.

## Estado

**Etapa 2: comandos con equipos simulados.** Tocas el micrófono y dices, por ejemplo, "prende el aire en frío a 22", "baja dos grados" o "apaga la luz del living". La app entiende la orden sin internet, cambia el aire y las luces simulados en el panel y responde en voz alta. Las tarjetas del panel también se pueden tocar.

| Etapa | Qué agrega | Estado |
| --- | --- | --- |
| 1 | Esqueleto, reconocimiento de voz `es-CL` y respuesta hablada | Lista |
| 2 | Intérprete de comandos con aire y luces simulados | En curso |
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
├── comandos/
│   ├── Interprete.kt        Frase en español a comandos (reglas, sin internet)
│   └── Ejecutor.kt          Aplica los comandos y arma la respuesta hablada
├── dispositivos/
│   ├── ControlCasa.kt       Interfaz común para aire y luces
│   └── CasaSimulada.kt      Equipos de prueba mientras llega la etapa 5
├── voz/
│   ├── ReconocedorVoz.kt    Reconocimiento de voz (SpeechRecognizer)
│   └── Hablante.kt          Respuesta en voz (TextToSpeech)
└── ui/
    ├── PantallaPrincipal.kt Pantalla con conversación y botón de micrófono
    ├── PanelCasa.kt         Tarjetas del aire y las luces
    └── theme/Theme.kt       Tema oscuro para modo panel
```

Las pruebas del intérprete están en `app/src/test` y se corren con `./gradlew testDebugUnitTest`. Cada push corre las pruebas y compila el APK en GitHub Actions; se puede descargar desde la pestaña Actions.
