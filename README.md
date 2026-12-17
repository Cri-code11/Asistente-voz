# Asistente Casa

App Android que funciona como asistente por voz en español para controlar el aire acondicionado Hisense (ConnectLife) y una ampolleta Xiaomi, y responder consultas con datos de internet (hora, fecha, clima, dólar y UF).

Está pensada para un celular fijo en la casa, siempre enchufado, usado como panel de control.

## Estado

**Etapa 7: IA gratuita.** El aire Hisense se maneja por la nube de ConnectLife y la ampolleta Mi Essential por el Wi-Fi de la casa. La app escucha "oye casa" en segundo plano (Vosk, sin internet). Con una clave gratis de Gemini, una IA entiende lo que dices, maneja el aire y la luz, responde preguntas y recuerda tus gustos. Sin clave o sin internet, responde el intérprete por reglas (aire, luz, hora, fecha, clima, dólar y UF).

| Etapa | Qué agrega | Estado |
| --- | --- | --- |
| 1 | Esqueleto, reconocimiento de voz `es-CL` y respuesta hablada | Lista |
| 2 | Intérprete de comandos con aire y luces simulados | Lista |
| 3 | Consultas: hora, fecha, clima (Open-Meteo), dólar y UF (mindicador.cl) | Lista |
| 4 | Escucha siempre activa con "oye casa" (Vosk, sin internet) | Lista |
| 5 | Aire Hisense (ConnectLife) y ampolleta Xiaomi reales | Lista |
| 6 | Pulido: modo panel, historial, ajustes | En pausa |
| 7 | IA gratuita (Gemini) que maneja todo y recuerda gustos | En curso |

## Cómo abrirlo

1. Clona el repo y ábrelo en Android Studio (rama `master` una vez hecho el merge).
2. Deja que Gradle sincronice. Si Android Studio sugiere actualizar versiones, se puede aceptar.
3. Conecta el celular con depuración USB activada y presiona Run.
4. La primera vez, al tocar el micrófono, acepta el permiso de grabar audio.

### Conectar el aire y la luz

Los datos privados van en `local.properties`, en la raíz del proyecto. Ese archivo no se sube a GitHub.

```
connectlife.correo=tu_correo
connectlife.clave=tu_contraseña
xiaomi.ip=192.168.x.x
xiaomi.token=token_de_32_caracteres
```

- **Aire:** la cuenta de ConnectLife debe tener contraseña (el inicio con Google no sirve aquí). La conexión usa el protocolo no oficial documentado en [oyvindwe/connectlife](https://github.com/oyvindwe/connectlife).
- **Ampolleta:** la IP y el token se obtienen una vez con [Xiaomi-cloud-tokens-extractor](https://github.com/PiotrMachowski/Xiaomi-cloud-tokens-extractor). Conviene reservar esa IP en el router para que no cambie.
- Si falta alguno de estos datos, ese equipo queda simulado en la pantalla.
- Después de cambiar `local.properties`, vuelve a compilar con Run.

### Conectar la IA (gratis)

1. Entra a [Google AI Studio](https://aistudio.google.com/apikey) con tu cuenta de Google y toca **Create API key**. No pide tarjeta.
2. Agrega la clave a `local.properties`:

```
gemini.clave=tu_clave
# Opcional: otro modelo con plan gratis, por ejemplo gemini-3.8-flash
gemini.modelo=gemini-3.5-flash-lite
```

- Sin `gemini.clave` la app funciona como antes, solo con reglas.
- Si la IA falla (sin internet o sin cupo gratis del día), responde el intérprete por reglas y la pantalla muestra el motivo.
- La IA aprende con memoria: cuando dices "acuérdate que me gusta el aire a 23" lo guarda en el teléfono (`memoria_ia.txt`) y lo usa después. Para borrar algo, dile "olvida lo del aire".
- En el plan gratis Google puede usar las preguntas para mejorar sus modelos. No le digas datos que no quieras compartir.

Requisitos: Android 10 o superior, y la app de Google instalada (es la que provee el reconocimiento de voz). Para que funcione sin internet, descarga el paquete de voz en español en Ajustes > Google > Voz.

## Estructura

```
app/src/main/java/cl/yiyo0o/appmicasa/
├── MainActivity.kt          Permisos y arranque de la pantalla
├── Asistente.kt            Lógica del asistente, compartida por la pantalla y el servicio
├── AsistenteViewModel.kt    Puente entre la pantalla y el asistente
├── comandos/
│   ├── Interprete.kt        Frase en español a comandos (reglas, sin internet)
│   └── Ejecutor.kt          Aplica los comandos y arma la respuesta hablada
├── consultas/
│   ├── InterpreteConsultas.kt  Reconoce preguntas de hora, fecha, clima, dólar y UF
│   ├── DatosInternet.kt     Pide los datos a Open-Meteo y mindicador.cl
│   └── Respuestas.kt        Arma las frases habladas
├── ia/
│   ├── CerebroIA.kt         La IA: conversa con Gemini y usa las herramientas
│   ├── ClienteGemini.kt     Llamadas a la API de Gemini
│   ├── Herramientas.kt      Aire, luz, datos y memoria que la IA puede usar
│   └── Memoria.kt           Lo aprendido, guardado en el teléfono
├── dispositivos/
│   ├── ControlCasa.kt       Interfaz común para aire y luces
│   ├── CasaReal.kt          Aire y luz reales (o simulados si falta configuración)
│   ├── CasaSimulada.kt      Equipos de prueba
│   ├── connectlife/         Cliente de la nube ConnectLife para el aire Hisense
│   └── xiaomi/              Protocolo local miIO para la ampolleta
├── servicio/
│   └── ServicioEscucha.kt   Servicio en primer plano que escucha "oye casa"
├── voz/
│   ├── ReconocedorVoz.kt    Reconocimiento de voz (SpeechRecognizer)
│   ├── Hablante.kt          Respuesta en voz (TextToSpeech)
│   ├── DetectorPalabra.kt   Palabra de activación con Vosk
│   └── ModeloVosk.kt        Descarga del modelo de español de Vosk
└── ui/
    ├── PantallaPrincipal.kt Pantalla con conversación y botón de micrófono
    ├── PanelCasa.kt         Tarjetas del aire y las luces
    └── theme/Theme.kt       Tema oscuro para modo panel
```

Las pruebas de los intérpretes y las respuestas están en `app/src/test` y se corren con `./gradlew testDebugUnitTest`. Cada push corre las pruebas y compila el APK en GitHub Actions; se puede descargar desde la pestaña Actions.
