# Lumen TV para Android TV

Envuelve `app/src/main/assets/index.html` (tu Lumen TV) en un WebView con soporte de control remoto.

## Compilar el APK (sin instalar nada)
1. Subí esta carpeta a un repositorio nuevo de GitHub.
2. En la pestaña **Actions** ejecutá **Compilar APK** (Run workflow). También corre solo en cada push.
3. Cuando termine, descargá `Lumen-TV-apk` desde el resumen de la ejecución: adentro está `Lumen-TV.apk`.

## Instalar en el TV
Con un pendrive, o con adb: `adb connect IP_DEL_TV` y `adb install Lumen-TV.apk`.

## Compilar en tu PC
Android Studio > Open > esta carpeta > Build > Build APK(s).

## Cambiar logo
Reemplazá `app/src/main/res/drawable-xhdpi/banner.png` (320x180) y `app/src/main/res/mipmap-xxxhdpi/ic_launcher.png` (192x192).
