<div align="center">

<img src="docs/logo.png" width="120" alt="Logo de MambaMusic" />

# MambaMusic 🐍🎵

**Tu música, con instinto salvaje.**

Reproductor de música para Android con todo el catálogo de YouTube Music: sin anuncios, sin cuenta y **compatible con Android Auto**.

</div>

## Qué tiene

- 🌴 **Selva** — inicio con tus huellas recientes y las manadas.
- 🎵 **Géneros** con su logo: 🎤 Reggaetón, 🎺 Salsa boricua, 💎 Trap latino, 🎸 Rock, 🤘 Metal, ⭐ Pop, 🎧 Hip-hop, 🎙️ R&B, 🪗 Regional mexicano, 💃 Bachata, 🥁 Dembow, 🎛️ Electrónica, 🌊 Chill, 📻 Lo-fi, 🤠 Country, 💿 Clásicos.
- ✝️ **Música cristiana**: Lo más escuchado, 🙌 Adoración, 🎶 Alabanzas, 🕊️ Urbano cristiano, 🎺 Salsa cristiana, 📖 Coros e himnos y 🎹 Worship en inglés.
- 🔎 **Cazar** — busca cualquier canción o artista en YouTube Music.
- 🐍 **Guarida** — tus favoritos (❤) y tus huellas (lo último que escuchaste).
- 🎧 Sigue sonando con la pantalla apagada, con controles en la notificación, la pantalla de bloqueo y los audífonos.
- 🔀 Al azar, repetir, "tocar después" y lista completa.
- 🎨 **Estilo Spotify** con tema oscuro o claro y el color de acento que quieras (8 colores o el tuyo).
- ⚙️ **Ajustes**: idioma (español / inglés), **volumen parejo** (baja las canciones que YouTube mide más altas), **saltar las partes sin música** (intros habladas, marcadas por SponsorBlock).
- 🔄 **Actualizaciones** desde la app: busca la versión nueva en los Releases de este repo, la baja y la instala. También avisa al abrir.
- 🎤 **Letras sincronizadas** (LRCLIB): la línea que suena se ilumina y puedes tocar una línea para brincar ahí.
- 📻 **Radio automática**: cuando se acaba la cola sigue con canciones parecidas de YouTube Music.
- 🎨 **Colores de la carátula** en el reproductor, 🎚️ **ecualizador**, 🌙 **temporizador para dormir**, 🐾 **cola** y **sugerencias** mientras buscas.
- 💾 Lo que escuchas se guarda (hasta 1 GB) para que vuelva a sonar al instante y sin internet.
- 🚗 **Android Auto**: navega Selva, Guarida, Huellas, Géneros y Música cristiana desde la pantalla del carro, busca con el teclado o con la voz ("Ok Google, pon Bad Bunny en MambaMusic") y guarda canciones con el botón ❤.

## Descargar

Cada cambio en `main` compila el APK solo con GitHub Actions. Bájalo de la sección **[Releases](../../releases/latest)** (`MambaMusic.apk`).

## Activar MambaMusic en Android Auto

Como la app no viene de la Play Store, Android Auto la esconde hasta que lo permitas (una sola vez):

1. En el teléfono abre **Ajustes → Android Auto** (o la app Android Auto).
2. Baja hasta **Versión** y tócala **10 veces** hasta que diga que los ajustes de desarrollador están activos.
3. Menú de los tres puntos **⋮ → Ajustes de desarrollador**.
4. Activa **Fuentes desconocidas** (Unknown sources).
5. Vuelve a **Ajustes → Personalizar el menú de aplicaciones** y asegúrate de que **MambaMusic** esté marcada.
6. Conecta el carro: MambaMusic aparece con las demás apps de música.

## Cómo está hecha

- Kotlin + Jetpack Compose (pantalla).
- **Media3 / ExoPlayer** con un `MediaLibraryService` (lo que usa Android Auto).
- **De dónde sale la música:** YouTube Music por **InnerTube** con el cliente `ANDROID_VR` (la misma técnica que usa [VIVI Music](https://github.com/vivizzz007/vivi-music): direcciones directas, carga rápida y trae el volumen medido). Si falla, **NewPipeExtractor** entra de respaldo. Todo desde el teléfono, sin servidor.
- El audio se baja por pedazos de 1 MB (como NewPipe) para que no se trabe.

```
app/src/main/java/com/mambamusic/app/
├─ data/       MusicRepo (búsqueda, audio, guarida), Manadas, Song
├─ playback/   PlaybackService (Android Auto + notificación), YtDataSource
└─ ui/         MainActivity, pantallas, tema y conexión con el reproductor
```

Para compilar en tu PC: JDK 17 + Android SDK, y `./gradlew assembleRelease`.

Inspirada en [Musike](https://github.com/Ernani1234/musike).
