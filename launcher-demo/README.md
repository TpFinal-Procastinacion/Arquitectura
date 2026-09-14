# Launcher Demo — Android Hola Mundo

Base para el desarrollo del Launcher. Esta es la versión mínima funcional:
una app que Android reconoce como Launcher y muestra "Hola Mundo" al tocar Home.

## Estructura del proyecto

```
launcher-demo/
├── app/
│   ├── build.gradle
│   └── src/main/
│       ├── AndroidManifest.xml          ← contiene el intent HOME que lo hace launcher
│       ├── java/com/ipm/launcherdemo/
│       │   └── MainActivity.java        ← pantalla principal
│       └── res/
│           ├── layout/activity_main.xml ← diseño de la pantalla
│           └── values/
│               ├── strings.xml
│               ├── colors.xml
│               └── themes.xml
├── build.gradle
├── settings.gradle
└── gradle.properties
```

## Cómo abrir en Android Studio

1. Abrí Android Studio
2. **File → Open**
3. Seleccioná la carpeta `launcher-demo/` (esta carpeta, no el repo entero)
4. Esperá que Gradle sincronice (barra de progreso abajo)
5. Conectá un dispositivo Android físico o iniciá un emulador (AVD)

## Cómo probar que funciona como Launcher

### En dispositivo físico (recomendado):
1. Instalá la app: **Run → Run 'app'** o triángulo verde
2. Abrí **Ajustes → Apps → Apps predeterminadas → App de inicio**
3. Seleccioná **Launcher Demo**
4. Presioná el botón Home físico del teléfono → aparece esta app

### En emulador:
1. Instalá la app igual que arriba
2. La primera vez que presiones Home, el emulador pregunta qué launcher usar
3. Elegí **Launcher Demo** → **Siempre**

## Qué tiene esta versión

- ✅ Intent filter HOME → Android lo reconoce como launcher
- ✅ Pantalla con fondo oscuro + texto "Hola Mundo Launcher"
- ✅ Botón de prueba con Toast
- ✅ Back deshabilitado (el launcher no se cierra)
- ✅ Pantalla completa (sin barra de título)

## Próximos módulos a agregar (en orden sugerido)

1. **Reloj en pantalla principal** — `TextView` que actualiza cada segundo con `Handler`
2. **Lista de apps instaladas** — `PackageManager.getInstalledApplications()` + `RecyclerView`
3. **Abrir apps desde el launcher** — `Intent` con `getLaunchIntentForPackage()`
4. **Módulo de uso de apps** — `UsageStatsManager` (requiere permiso manual del usuario)
5. **Motor de bloqueo básico** — `AccessibilityService` en segundo plano
6. **Overlay de bloqueo** — `WindowManager` + `SYSTEM_ALERT_WINDOW`

## Tecnologías usadas

| Componente | Tecnología |
|---|---|
| Lenguaje | Java |
| IDE | Android Studio |
| Mínimo Android | API 26 (Android 8.0) |
| UI | XML layouts + AppCompat |
| Base de datos local | (próximo: Room/SQLite) |
