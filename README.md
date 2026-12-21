# GifFrame

Reproductor de presentaciones de GIFs locales inspirado en "Fotoo - Photo Frame Slideshow",
diseñado exclusivamente para archivos `.gif` del dispositivo.

## Características

- **Cuadrícula 2×2 en pantalla completa**: 4 GIFs simultáneos, uno por cuadrante.
- **Carpetas locales**: selección con SAF (`OpenDocumentTree`) o todo el dispositivo vía `MediaStore`
  (permiso `READ_MEDIA_IMAGES` en Android 13+, `READ_EXTERNAL_STORAGE` en versiones anteriores).
- **Tiempo de reproducción**:
  - *Tiempo fijo*: slider de 2 a 120 segundos.
  - *Rango aleatorio*: mínimo y máximo; cada cuadrante cambia de GIF de forma independiente.
- **Inmersivo**: pantalla siempre encendida durante la presentación; un toque muestra un
  botón flotante discreto para volver a la configuración.

## Stack

Kotlin · Jetpack Compose (Material 3) · Glide (landscapist-glide) · Gradle Kotlin DSL

## Compilar sin Android Studio

1. Sube esta carpeta a un repositorio de GitHub.
2. La acción `.github/workflows/build-apk.yml` compila el APK automáticamente (JDK 17 + Gradle 8.9).
3. Descarga el artefacto `GifFrame-debug-apk` desde la pestaña *Actions*.

## Compilación local (opcional)

```bash
./gradlew assembleDebug
# APK en app/build/outputs/apk/debug/app-debug.apk
```
