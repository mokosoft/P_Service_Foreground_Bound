# Práctica 6 · Services en Android: cronómetro regresivo con Foreground Service, Material Design 3 y Material You (Java)

> **Asignatura:** Diseño y Desarrollo de Interfaces Móviles · **Carrera:** Ingeniería en Sistemas Computacionales  
> **Institución:** TESOEM (TecNM) · **Autor:** M en S.C.D. Gustavo Moisés Romero González · **Versión:** 1.1 (25 de noviembre de 2026)

Este README se genera a partir del manual de práctica (`scripts/build_readme.js`): el código que muestra se lee del proyecto y las salidas de terminal son las registradas al ejecutar los comandos. Los bloques de código largos están plegados; el código completo está en el repositorio.

## Contenido

1. [Objetivo general](#objetivo-general)
2. [Objetivos específicos](#objetivos-específicos)
3. [Esquema de arquitectura](#esquema-de-arquitectura)
4. [Resumen de comandos](#resumen-de-comandos)
5. [1. Entorno y punto de partida](#1-entorno-y-punto-de-partida)
6. [2. Activar Material Design 3](#2-activar-material-design-3)
7. [3. Activar Material You (color dinámico)](#3-activar-material-you-color-dinámico)
8. [4. Cómo se aplica Material 3 a las vistas y componentes](#4-cómo-se-aplica-material-3-a-las-vistas-y-componentes)
9. [5. Declarar el Service y sus permisos en el manifiesto](#5-declarar-el-service-y-sus-permisos-en-el-manifiesto)
10. [6. El Service: CountDownService.java](#6-el-service-countdownservicejava)
11. [7. Estructura de la pantalla (activity_main.xml)](#7-estructura-de-la-pantalla-activitymainxml)
12. [8. ENCABEZADO](#8-encabezado)
13. [9. VALOR INICIAL (TEXTNUMBER)](#9-valor-inicial-textnumber)
14. [10. CRONÓMETRO EN PANTALLA](#10-cronómetro-en-pantalla)
15. [11. BOTONES DE CONTROL](#11-botones-de-control)
16. [12. La Activity: MainActivity.java](#12-la-activity-mainactivityjava)
17. [13. Recursos y clases de la práctica](#13-recursos-y-clases-de-la-práctica)
18. [14. Prueba del Service en el emulador](#14-prueba-del-service-en-el-emulador)
19. [15. Compilación con Gradle](#15-compilación-con-gradle)
20. [16. Prueba en el emulador](#16-prueba-en-el-emulador)
21. [Conclusiones](#conclusiones)
22. [Preguntas de reflexión](#preguntas-de-reflexión)
23. [Retos de mejora](#retos-de-mejora)

---

## Objetivo general

Comprender qué es un Service de Android, sus tipos, ciclo de vida y casos de aplicación, e implementar en Java un cronómetro de cuenta regresiva que se ejecuta en un servicio en primer plano (iniciado y vinculado a la vez), con interfaz Material Design 3 y color dinámico de Material You, que avisa con una notificación y un Snackbar o Toast al terminar.

---

## Objetivos específicos

- Explicar qué es un `Service`, sus tipos (primer plano, segundo plano y vinculado), en qué hilo se ejecuta y cuándo conviene WorkManager u otro mecanismo.
- Declarar un servicio en primer plano de tipo `specialUse` con sus permisos `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` y `POST_NOTIFICATIONS`.
- Implementar un servicio iniciado con `startForegroundService()` y vinculado con `bindService()` y un `Binder` local que comunique el tiempo restante a la Activity.
- Validar en un TextNumber que el valor inicial sea un entero positivo, controlar el conteo con Iniciar/Pausar y Reiniciar, y avisar el fin con una notificación y un Snackbar o Toast.
- Activar Material Design 3 (dependencia, tema `Theme.Material3.*` y `AppCompatActivity`) y explicar cómo el tema sustituye las vistas clásicas por sus versiones Material.
- Activar Material You con `DynamicColors` y comprobar en el emulador que la interfaz cambia de paleta.
- Aplicar Material 3 a vistas y componentes mediante roles de color (`?attr/…`), estilos por defecto, `style`, `textAppearance` y `shapeAppearance`.
- Compilar con Gradle, instalar con `adb` y documentar la aplicación con capturas reales del emulador.

---

## Esquema de arquitectura

La Activity no cuenta el tiempo: solo lee el valor inicial, envía órdenes al servicio y muestra lo que este publica. El servicio lleva el conteo, mantiene su notificación y avisa al terminar, aunque la Activity ya no exista.

<p align="center">
  <img src="docs/img/arquitectura.png" width="300" alt="Figura 1. Arquitectura de la práctica: Activity, Service y NotificationManager.">
  <br><em>Figura 1. Arquitectura de la práctica: Activity, Service y NotificationManager.</em>
</p>

---

## Resumen de comandos

| Comando | Descripción |
|---|---|
| `./gradlew --version` | Versión de Gradle y de la JVM. |
| `./gradlew assembleDebug` | Compila la variante debug y genera el APK. |
| `./gradlew :app:dependencies --configuration debugRuntimeClasspath` | Árbol de dependencias; confirma la versión de Material Components empaquetada. |
| `adb devices` | Dispositivos conectados y su estado. |
| `adb shell getprop <propiedad>` | Propiedad del sistema (arranque, versión, nivel de API). |
| `adb install -r app/build/outputs/apk/debug/app-debug.apk` | Instala el APK conservando los datos. |
| `adb shell am start -W -n <paquete>/.MainActivity` | Inicia la Activity y espera a que abra. |
| `adb shell am force-stop <paquete>` | Detiene la app para un inicio en frío. |
| `adb logcat -d -b crash` | Búfer de fallos; vacío = sin cierres inesperados. |
| `adb exec-out screencap -p > captura.png` | Captura PNG de la pantalla. |
| `adb shell cmd uimode night yes\|no` | Activa o desactiva el modo oscuro. |
| `adb shell settings put secure theme_customization_overlay_packages "'$PALETA'"` | Fuerza una paleta del sistema para probar Material You. |
| `adb shell settings delete secure theme_customization_overlay_packages` | Regresa a la paleta del fondo de pantalla. |
| `adb shell dumpsys activity services <paquete>` | Estado del Service: iniciado, en primer plano, tipo y notificación. |
| `adb shell dumpsys notification \| grep <paquete>` | Notificaciones publicadas por la app. |
| `adb shell dumpsys package <paquete> \| grep -E 'FOREGROUND_SERVICE\|POST_NOTIFICATIONS'` | Permisos solicitados y concedidos. |
| `adb shell settings put system user_rotation 1` | Gira la pantalla (con la rotación automática desactivada). |

---

## 1. Entorno y punto de partida

#### ¿Qué es un Service?

Según la guía oficial «Services overview», un **Service** es un componente de aplicación que puede realizar operaciones de larga duración en segundo plano y **no ofrece interfaz de usuario**. Otro componente (normalmente una Activity) lo inicia y el servicio puede seguir ejecutándose aunque el usuario cambie de aplicación. Un componente también puede vincularse (bind) al servicio para interactuar con él e incluso para comunicación entre procesos (IPC).

> **Concepto clave: el Service no es un hilo.** Un servicio **se ejecuta en el hilo principal** del proceso que lo aloja: no crea su propio hilo ni corre en otro proceso salvo que se indique. Todo trabajo bloqueante (red, archivos, cálculos largos) debe ir en otro hilo para evitar errores ANR («Application Not Responding»). En esta práctica el servicio no bloquea: programa una tarea cada segundo con un `Handler`, que regresa de inmediato.

#### Características

- **Sin interfaz**: informa con notificaciones o a través de una Activity conectada.
- **Se declara en el manifiesto** con `<service>`; se recomienda `android:exported="false"` e intents explícitos.
- **Ciclo de vida propio** (`onCreate()`, `onStartCommand()`, `onBind()`, `onUnbind()`, `onDestroy()`), independiente del de la Activity: por eso el conteo sobrevive a la rotación.
- **Se detiene explícitamente**: un servicio iniciado sigue hasta `stopSelf()` o `stopService()`; uno solo vinculado se destruye cuando todos sus clientes se desvinculan.
- **Restringido por el sistema**: desde Android 8 (API 26) se limitan los servicios en segundo plano cuando la app no está en primer plano.

#### Tipos de servicio

| Tipo | Cómo se usa | Ejemplo |
|---|---|---|
| Primer plano (foreground) | Tarea visible para el usuario; **debe mostrar una notificación** mientras se ejecuta. Se inicia con `startForegroundService()` y el servicio llama a `startForeground()`. | Reproductor de música, navegación, **este cronómetro**. |
| Segundo plano (background) | Tarea que el usuario no percibe directamente. Desde API 26 está restringido; la guía recomienda WorkManager. | Compactar el almacenamiento de la app. |
| Vinculado (bound) | Un componente llama a `bindService()` y obtiene una interfaz (`IBinder`) para llamar métodos del servicio. Vive mientras haya clientes vinculados. | La Activity de esta práctica consulta y controla el conteo. |

Un mismo servicio puede ser **iniciado y vinculado a la vez**, que es el diseño de esta práctica. En ese caso la guía aclara que, al desvincularse todos los clientes, el sistema **no** destruye el servicio: debe detenerse explícitamente con `stopSelf()` o `stopService()`.

<p align="center">
  <img src="docs/img/ciclo_vida_service.png" width="600" alt="Figura 2. Ciclo de vida de un servicio iniciado y de uno vinculado (según «Services overview»).">
  <br><em>Figura 2. Ciclo de vida de un servicio iniciado y de uno vinculado (según «Services overview»).</em>
</p>

#### Valores de retorno de onStartCommand()

| Constante (valor) | Si el sistema destruye el servicio… |
|---|---|
| `START_NOT_STICKY` (2) | No lo recrea, salvo que haya intents pendientes de entregar. **Lo usa esta práctica**: un conteo interrumpido no tiene sentido reanudarlo sin la Activity. |
| `START_STICKY` (1) | Lo recrea y llama a `onStartCommand()` con intent nulo; no reenvía el último intent (útil en reproductores). |
| `START_REDELIVER_INTENT` (3) | Lo recrea y llama a `onStartCommand()` con el último intent entregado (útil para descargas que deben reanudarse). |

#### Restricciones por versión de Android

| Versión | Regla oficial | Cómo la cumple la práctica |
|---|---|---|
| Android 8 (API 26) | Toda notificación pertenece a un canal; se limitan los servicios en segundo plano. | Crea `canal_conteo` y `canal_fin`; usa un servicio en primer plano. |
| Android 9 (API 28) | Permiso `FOREGROUND_SERVICE`; sin él, `SecurityException`. | `<uses-permission>` en el manifiesto. |
| Android 12 (API 31) | No se puede iniciar un servicio en primer plano desde segundo plano (`ForegroundServiceStartNotAllowedException`), salvo excepciones. | Se inicia al tocar el botón, con la Activity visible. |
| Android 13 (API 33) | Permiso en tiempo de ejecución `POST_NOTIFICATIONS`; sin él, la notificación del servicio no aparece en el cajón, solo en el Administrador de tareas. | Se solicita con `ActivityResultContracts.RequestPermission`. |
| Android 14 (API 34) | Cada servicio en primer plano declara su tipo y el permiso `FOREGROUND_SERVICE_<TIPO>`; sin tipo, `MissingForegroundServiceTypeException`. | Tipo `specialUse` + `FOREGROUND_SERVICE_SPECIAL_USE`. |

#### Casos de aplicación y alternativas

La guía «Background tasks» indica que en la mayoría de los casos la mejor opción para trabajo en segundo plano es **WorkManager**, y que un servicio en primer plano conviene cuando la tarea la inicia el usuario, es perceptible para él y no debe interrumpirse. La tabla relaciona casos típicos con la herramienta adecuada:

| Caso | Herramienta | Por qué |
|---|---|---|
| Reproducir música con la pantalla apagada | Foreground service `mediaPlayback` | El usuario la inició y la percibe; no debe detenerse. |
| Navegación paso a paso con GPS | Foreground service `location` | Uso continuo y visible de la ubicación. |
| Cronómetro o temporizador iniciado por el usuario | Foreground service (`specialUse` en esta práctica) | Debe seguir contando y avisar aunque la app se cierre. |
| Sincronizar datos cada cierto tiempo | WorkManager | Trabajo diferible que debe completarse aunque la app se cierre. |
| Que una Activity consulte o controle una tarea en curso | Servicio vinculado (`bindService`) | Interfaz directa de métodos mediante `IBinder`. |

> **¿Por qué specialUse?.** El tipo `shortService` limita el servicio a unos 3 minutos, por lo que no sirve para un conteo de duración arbitraria. Ninguno de los tipos específicos (cámara, ubicación, multimedia, datos…) describe un cronómetro; la documentación indica que `specialUse` cubre los casos válidos que no encajan en otro tipo y que su justificación (`PROPERTY_SPECIAL_USE_FGS_SUBTYPE`) se revisa al publicar en Google Play.

La práctica parte de un proyecto **Empty Views Activity** creado en Android Studio con lenguaje Java. Los valores siguientes se leyeron de los archivos del proyecto al generar este manual.

| Elemento | Valor | Dónde se define |
|---|---|---|
| Paquete | `mx.edu.tesoem.g7s12.p_servicecountdown` | `app/build.gradle.kts` |
| minSdk / targetSdk / compileSdk | 31 / 37 / 37 | `app/build.gradle.kts` |
| Versión de Java del código | 11 | `app/build.gradle.kts` |
| Android Gradle Plugin | 9.5.3 | `gradle/libs.versions.toml` |
| Material Components | 1.14.0 | `gradle/libs.versions.toml` |
| Gradle | 9.6.0 | `gradle/wrapper/gradle-wrapper.properties` |
| Tema base | `Theme.Material3.DayNight.NoActionBar` | `res/values/themes.xml` |

```bash
$ ./gradlew --version

------------------------------------------------------------
Gradle 9.6.0
------------------------------------------------------------

Build time:    2026-06-18 23:19:03 UTC
Revision:      3f750f03d77e42327c5f9fcb9992110088330a32

Kotlin:        2.3.21
Groovy:        4.0.32
Ant:           Apache Ant(TM) version 1.10.17 compiled on April 6 2026
Launcher JVM:  25.0.4 (JetBrains s.r.o. 25.0.4+-16339643-b508.27)
Daemon JVM:    Compatible with Java 25, any vendor, nativeImageCapable=false (from gradle/gradle-daemon-jvm.properties)
OS:            Linux 7.3.3-300.fc45.x86_64 amd64
```

| Comando / parámetro | Significado |
|---|---|
| `./gradlew` | Gradle Wrapper: descarga y usa la versión exacta de Gradle declarada en `gradle/wrapper/gradle-wrapper.properties`, la misma en todos los equipos. |
| `--version` | Imprime la versión de Gradle y de la JVM con que se ejecuta. |

#### Archivos que crea o modifica la práctica

La tabla se obtuvo comparando las fechas de los archivos con las de la plantilla (`scripts/archivos_modificados.sh`). Cada archivo se muestra **completo, con números de línea**, en el paso donde se explica; los archivos largos se presentan en tramos consecutivos que juntos forman el archivo íntegro.

| Archivo | Estado | Propósito |
|---|---|---|
| `app/src/main/AndroidManifest.xml` | MODIFICADO | Permisos, clase Application y declaración del Service specialUse |
| `app/src/main/java/mx/edu/tesoem/g7s12/p_servicecountdown/CountDownApp.java` | CREADO | Clase Application que activa Material You (DynamicColors) |
| `app/src/main/java/mx/edu/tesoem/g7s12/p_servicecountdown/CountDownService.java` | CREADO | Foreground service iniciado y vinculado: conteo, notificaciones y avisos |
| `app/src/main/java/mx/edu/tesoem/g7s12/p_servicecountdown/MainActivity.java` | MODIFICADO | Activity: valida el TextNumber, controla y muestra el conteo |
| `app/src/main/res/drawable/ic_pause.xml` | CREADO | Icono vectorial pause |
| `app/src/main/res/drawable/ic_play_arrow.xml` | CREADO | Icono vectorial play_arrow |
| `app/src/main/res/drawable/ic_replay.xml` | CREADO | Icono vectorial replay |
| `app/src/main/res/drawable/ic_timer.xml` | CREADO | Icono del campo y de las notificaciones |
| `app/src/main/res/layout/activity_main.xml` | MODIFICADO | Layout de la pantalla |
| `app/src/main/res/values-night/themes.xml` | MODIFICADO | Tema Material 3 para modo oscuro |
| `app/src/main/res/values/strings.xml` | MODIFICADO | Textos de la interfaz |
| `app/src/main/res/values/themes.xml` | MODIFICADO | Tema Material 3 con barra de estado clara |
| `gradle/libs.versions.toml` | MODIFICADO | Versiones; Material Components 1.10.0 → 1.14.0 |

> **Código verificable.** El código de este manual no se copia a mano: el generador lee cada archivo del proyecto al crear el documento y verifica que ninguna línea de los archivos de la tabla quede fuera.

---

## 2. Activar Material Design 3

**Material Design 3** (M3) es el sistema de diseño de Google: roles de color, escala tipográfica, formas, movimiento y especificación de cada componente. En vistas XML se implementa con la biblioteca **Material Components for Android** (`com.google.android.material:material`); según su guía «Getting started», los temas `Material3` existen desde la versión 1.5.0.

Activarlo requiere tres piezas: la **dependencia**, un **tema** que herede de `Theme.Material3.*` y una Activity que herede de **`AppCompatActivity`**.

`gradle/libs.versions.toml` · MODIFICADO · líneas 7–7 de 22

```toml
material = "1.14.0"
```

`gradle/libs.versions.toml` · MODIFICADO · líneas 16–16 de 22

```toml
material = { group = "com.google.android.material", name = "material", version.ref = "material" }
```

`app/build.gradle.kts` · PLANTILLA · líneas 35–43 de 43

```kotlin
dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
```

```bash
$ ./gradlew :app:dependencies --configuration debugRuntimeClasspath | grep "com.google.android.material"
\--- com.google.android.material:material:1.14.0
```

#### El tema

Un **tema** es un conjunto de atributos que se aplica a toda la app, a una Activity o a una jerarquía de vistas; un **estilo** se aplica a una sola vista (guía «Styles and themes» de Android). El tema se declara en `res/values/themes.xml` y se asigna con `android:theme` en el manifiesto.

`app/src/main/res/values/themes.xml` · MODIFICADO · completo, 10 líneas

```xml
<resources xmlns:tools="http://schemas.android.com/tools">
    <!-- Base application theme. -->
    <style name="Base.Theme.P_ServiceCountDown" parent="Theme.Material3.DayNight.NoActionBar">
        <!-- Iconos oscuros en la barra de estado: el fondo (colorSurface) es claro -->
        <item name="android:windowLightStatusBar">true</item>
        <item name="android:windowLightNavigationBar">true</item>
    </style>

    <style name="Theme.P_ServiceCountDown" parent="Base.Theme.P_ServiceCountDown" />
</resources>
```

`app/src/main/res/values-night/themes.xml` · MODIFICADO · completo, 8 líneas

```xml
<resources xmlns:tools="http://schemas.android.com/tools">
    <!-- Base application theme. -->
    <style name="Base.Theme.P_ServiceCountDown" parent="Theme.Material3.DayNight.NoActionBar">
        <!-- Iconos claros en la barra de estado: el fondo (colorSurface) es oscuro -->
        <item name="android:windowLightStatusBar">false</item>
        <item name="android:windowLightNavigationBar">false</item>
    </style>
</resources>
```

| Parte del nombre | Significado |
|---|---|
| `Theme.Material3` | Familia de temas M3. Desciende de `Base.V14.Theme.Material3.Light`, que declara `isMaterial3Theme=true`, los roles de color, la tipografía, las formas y el estilo por defecto de cada componente. |
| `DayNight` | En `values/` equivale a `Theme.Material3.Light` y en `values-night/` (recurso de la biblioteca) a `Theme.Material3.Dark`. |
| `NoActionBar` | Sin barra de acción del sistema; la pantalla dibuja su propia barra si la necesita. |

> **ThemeEnforcement.** Si el tema de la app no es Material, al inflar un componente Material la biblioteca lanza `IllegalArgumentException: The style on this component requires your app theme to be Theme.MaterialComponents (or a descendant)` (clase `ThemeEnforcement`).

#### AppCompatActivity y el inflador Material

El tema M3 declara `viewInflaterClass = com.google.android.material.theme.MaterialComponentsViewInflater`. `AppCompatActivity` usa esa clase al inflar el XML, y la clase **sustituye las etiquetas clásicas por su versión Material**:

| Etiqueta en el XML | Objeto que realmente se crea | Método del inflador |
|---|---|---|
| `<Button>` | `com.google.android.material.button.MaterialButton` | `createButton()` |
| `<CheckBox>` | `com.google.android.material.checkbox.MaterialCheckBox` | `createCheckBox()` |
| `<RadioButton>` | `com.google.android.material.radiobutton.MaterialRadioButton` | `createRadioButton()` |
| `<TextView>` | `com.google.android.material.textview.MaterialTextView` | `createTextView()` |
| `<AutoCompleteTextView>` | `com.google.android.material.textfield.MaterialAutoCompleteTextView` | `createAutoCompleteTextView()` |

---

## 3. Activar Material You (color dinámico)

**Material You** es el nombre con que se conoce la personalización de Android 12 basada en el **color dinámico**: según la documentación de Android, el sistema detecta los colores principales del fondo de pantalla (o usa el color elegido por el usuario), extrae un color fuente y genera con él paletas tonales que las apps pueden adoptar.

Se activa con `DynamicColors` en `onCreate()` de una subclase de `Application`, que se instancia una sola vez y antes que cualquier Activity. En esta práctica es `CountDownApp`:

`app/src/main/java/mx/edu/tesoem/g7s12/p_servicecountdown/CountDownApp.java` · CREADO · completo, 20 líneas

```java
package mx.edu.tesoem.g7s12.p_servicecountdown;

import android.app.Application;

import com.google.android.material.color.DynamicColors;

/**
 * Clase Application: se crea una sola vez, antes que cualquier Activity o Service.
 * Se registra en el manifiesto con android:name=".CountDownApp".
 */
public class CountDownApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        // Material You: aplica a cada Activity la paleta generada desde el fondo de pantalla
        // (Android 12+ en dispositivos compatibles); si no está disponible, no hace nada
        DynamicColors.applyToActivitiesIfAvailable(this);
    }
}
```

La clase se registra en el manifiesto con `android:name=".CountDownApp"`; sin ese registro Android usaría la clase `Application` por defecto y el color dinámico nunca se activaría.

#### Qué hace DynamicColors internamente

1. **Comprueba la disponibilidad** con `DynamicColors.isDynamicColorAvailable()`: `false` si el nivel de API es menor que 31; `true` en API 33 o superior; en API 31–32 consulta una lista de fabricantes y marcas compatibles.
2. **Registra un callback de ciclo de vida** (`ActivityLifecycleCallbacks`) y, en `onActivityPreCreated()` de cada Activity (antes de inflar su layout), aplica el overlay del atributo `dynamicColorThemeOverlay`: `ThemeOverlay.Material3.DynamicColors.Light` o `.Dark`.
3. **Reasigna los roles**: por ejemplo `colorPrimary` pasa de `m3_sys_color_light_primary` (`#6750A4`) a `m3_sys_color_dynamic_light_primary`.
4. **Enlaza con el sistema**: ese color apunta a `@android:color/system_accent1_600` en API 31–33 y a `@android:color/system_primary_light` en API 34 o superior; Android los regenera cuando el usuario cambia el fondo o el color.

#### Prueba real: cambiar la paleta del sistema

La elección de «Fondo de pantalla y estilo» se guarda en la clave segura `theme_customization_overlay_packages`; escribirla con `adb` produce el mismo efecto. Se captura la app con la paleta original, se fuerza otra y se vuelve a capturar sin recompilar:

```bash
$ adb shell am force-stop mx.edu.tesoem.g7s12.p_servicecountdown
$ adb shell am start -W -n mx.edu.tesoem.g7s12.p_servicecountdown/.MainActivity
Starting: Intent { cmp=mx.edu.tesoem.g7s12.p_servicecountdown/.MainActivity }
Status: ok
LaunchState: COLD
Activity: mx.edu.tesoem.g7s12.p_servicecountdown/.MainActivity
TotalTime: 923
WaitTime: 931
Complete
$ adb exec-out screencap -p > manuales/capturas/material_you_base.png
$ PALETA='{"android.theme.customization.system_palette":"2E7D32","android.theme.customization.accent_color":"2E7D32","android.theme.customization.color_source":"preset","android.theme.customization.theme_style":"TONAL_SPOT"}'
$ adb shell settings put secure theme_customization_overlay_packages "'$PALETA'"
$ adb shell settings get secure theme_customization_overlay_packages
{"android.theme.customization.system_palette":"2E7D32","android.theme.customization.accent_color":"2E7D32","android.theme.customization.color_source":"preset","android.theme.customization.theme_style":"TONAL_SPOT"}
$ adb shell am force-stop mx.edu.tesoem.g7s12.p_servicecountdown
$ adb shell am start -W -n mx.edu.tesoem.g7s12.p_servicecountdown/.MainActivity
Starting: Intent { cmp=mx.edu.tesoem.g7s12.p_servicecountdown/.MainActivity }
Status: ok
LaunchState: COLD
Activity: mx.edu.tesoem.g7s12.p_servicecountdown/.MainActivity
TotalTime: 870
WaitTime: 872
Complete
$ adb exec-out screencap -p > manuales/capturas/material_you_2E7D32.png
$ adb shell settings delete secure theme_customization_overlay_packages
Deleted 1 rows
```

| Comando / parámetro | Significado |
|---|---|
| `PALETA='{…}'` | Variable con el JSON; las comillas simples protegen las comillas dobles internas. |
| `system_palette` / `accent_color` | Color fuente (hexadecimal sin `#`) del que se generan las paletas. |
| `color_source: preset` | Color elegido fijo, no extraído del fondo de pantalla. |
| `theme_style: TONAL_SPOT` | Estilo de generación de paletas (el predeterminado de Android). |
| `settings put\|get\|delete secure <clave>` | Escribe, lee o borra la clave; borrarla regresa a la paleta del fondo de pantalla. |
| `am force-stop` + `am start -W` | Reinicia la app en frío para que la Activity se cree con la nueva paleta. |
| `exec-out screencap -p > archivo.png` | Captura PNG de la pantalla guardada en el equipo anfitrión. |

<p align="center">
  <img src="docs/img/material_you_paletas.png" width="225" alt="Figura 3. Captura real, misma APK sin recompilar: izquierda, paleta del fondo del emulador; derecha, paleta generada desde #2E7D32.">
  <br><em>Figura 3. Captura real, misma APK sin recompilar: izquierda, paleta del fondo del emulador; derecha, paleta generada desde #2E7D32.</em>
</p>

---

## 4. Cómo se aplica Material 3 a las vistas y componentes

Un mismo atributo puede venir de varios lugares. La guía «Styles and themes» de Android fija esta precedencia, de mayor a menor: spans de texto, atributos asignados por código, atributos escritos en la vista, `style`, estilo por defecto del componente, tema y `android:textAppearance`.

| Mecanismo | Cómo se escribe | Efecto |
|---|---|---|
| Rol de color del tema | `?attr/colorPrimaryContainer` | Lee el valor del tema actual; cambia con modo oscuro y Material You. |
| Estilo por defecto | El tema define `materialButtonStyle`, `chipStyle`… | Se aplica cuando la etiqueta no trae `style`. |
| Estilo de la instancia | `style="@style/Widget.Material3.…"` | Solo esa vista; sus hijos no lo heredan. |
| Overlay del componente | `materialThemeOverlay` dentro del estilo | Redefine roles solo para ese componente (p. ej. `Widget.Material3.Button` → `ThemeOverlay.Material3.Button`). |
| Overlay de una vista | `android:theme="@style/ThemeOverlay…"` | Cambia el tema de la vista y de todos sus hijos (API 21+). |
| Escala tipográfica | `android:textAppearance="?attr/textAppearanceTitleMedium"` | 15 estilos: Display, Headline, Title, Body y Label en Large, Medium y Small. |
| Escala de formas | `app:shapeAppearanceOverlay` | Capa de forma sobre la forma por defecto del componente. |

#### Roles de color

Material 3 no asigna colores a los componentes sino **roles**; cada rol tiene su pareja **on** para el contenido que va encima, lo que garantiza contraste. `?attr/nombre` lee el valor del tema actual; `@color/nombre` es fijo y no cambia con el modo oscuro ni con Material You.

| Grupo | Atributos del tema | Uso típico |
|---|---|---|
| Primario | `colorPrimary`, `colorOnPrimary`, `colorPrimaryContainer`, `colorOnPrimaryContainer` | Acción principal y elementos activos. |
| Secundario | `colorSecondary`, `colorOnSecondary`, `colorSecondaryContainer`, `colorOnSecondaryContainer` | Elementos de menor énfasis. |
| Terciario | `colorTertiary`, `colorOnTertiary`, `colorTertiaryContainer`, `colorOnTertiaryContainer` | Acentos que contrastan. |
| Error | `colorError`, `colorOnError`, `colorErrorContainer`, `colorOnErrorContainer` | Estados de error. |
| Superficie | `colorSurface`, `colorOnSurface`, `colorSurfaceVariant`, `colorOnSurfaceVariant`, `colorSurfaceContainer` (Lowest, Low, High, Highest) | Fondos y texto normal. |
| Contorno y fondo | `colorOutline`, `colorOutlineVariant`, `android:colorBackground`, `colorOnBackground` | Bordes, divisores y fondo de ventana. |

#### Estilos por defecto del tema

Cada componente lee del tema un atributo de estilo por defecto. Para cambiar todas las instancias se sobrescribe ese atributo en el tema propio; para cambiar una sola se escribe `style` en la etiqueta.

---

## 5. Declarar el Service y sus permisos en el manifiesto

Un servicio que no está en el manifiesto no existe para el sistema. El manifiesto declara los permisos (sección 1), la clase `Application` que activa Material You (sección 2) y el componente `<service>` (sección 3). Manifiesto completo en el Anexo B.

`app/src/main/AndroidManifest.xml` · MODIFICADO · líneas 7–16 de 65

```xml
    <!-- =========================================================
         1. PERMISOS DEL SERVICIO EN PRIMER PLANO Y NOTIFICACIONES
         ========================================================= -->
    <!-- Necesario para llamar a startForeground() (Android 9+) -->
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <!-- Permiso del tipo specialUse, obligatorio desde Android 14 -->
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />
    <!-- Permiso en tiempo de ejecución (Android 13+) para mostrar notificaciones -->
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />

```

`app/src/main/AndroidManifest.xml` · MODIFICADO · líneas 47–62 de 65

```xml
        <!-- =========================================================
             3. DECLARACIÓN DEL SERVICE
             ========================================================= -->
        <!-- exported="false": solo esta app puede iniciarlo o vincularse.
             foregroundServiceType: tipo que también se pasa a startForeground()
             (Android 14+) -->
        <service
            android:name=".CountDownService"
            android:description="@string/servicio_descripcion"
            android:exported="false"
            android:foregroundServiceType="specialUse">
            <!-- Justificación del uso especial (texto libre que revisa Google Play) -->
            <property
                android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
                android:value="Cronómetro regresivo iniciado por el usuario" />
        </service>
```

| Elemento | Para qué sirve |
|---|---|
| `FOREGROUND_SERVICE` | Permiso normal (se concede al instalar) para llamar a `startForeground()` desde Android 9. |
| `FOREGROUND_SERVICE_SPECIAL_USE` | Permiso del tipo `specialUse`, obligatorio desde Android 14. |
| `POST_NOTIFICATIONS` | Permiso en tiempo de ejecución (Android 13+) para mostrar las notificaciones en el cajón. |
| `android:exported="false"` | Solo esta app puede iniciar o vincular el servicio. |
| `android:foregroundServiceType="specialUse"` | Tipo que se pasa también a `startForeground()`; si no coincide, `IllegalArgumentException`. |
| `<property PROPERTY_SPECIAL_USE_FGS_SUBTYPE>` | Texto libre que justifica el uso especial; Google Play lo revisa. |
| `android:launchMode="singleTop"` | Al tocar la notificación con la Activity ya arriba no se crea otra instancia. |

Con la app instalada, `dumpsys package` confirma los permisos solicitados y concedidos (salida real):

```bash
$ adb shell dumpsys package mx.edu.tesoem.g7s12.p_servicecountdown | grep -E 'FOREGROUND_SERVICE|POST_NOTIFICATIONS'
      android.permission.POST_NOTIFICATIONS
      android.permission.FOREGROUND_SERVICE
      android.permission.FOREGROUND_SERVICE_SPECIAL_USE
      android.permission.FOREGROUND_SERVICE: granted=true
      android.permission.FOREGROUND_SERVICE_SPECIAL_USE: granted=true
        android.permission.POST_NOTIFICATIONS: granted=true, flags=[ USER_SET|USER_SENSITIVE_WHEN_GRANTED|USER_SENSITIVE_WHEN_DENIED]
```

| Comando / parámetro | Significado |
|---|---|
| `adb shell dumpsys package <paquete>` | Vuelca la información del paquete instalado: componentes, permisos solicitados y su estado `granted`. |
| `grep -E 'A\|B'` | Filtra las líneas que contienen alguno de los patrones (expresión regular extendida). |

---

## 6. El Service: CountDownService.java

Cada parte del servicio se explica con la referencia exacta de sus líneas; la clase completa y comentada está en el Anexo A (y en la edición extendida de este manual). `NotificationCompat` proviene de `androidx.core`, que llega como dependencia de AppCompat.

#### Constantes, estado y contrato con la Activity

Las **acciones** son las órdenes que llegan por `Intent` a `onStartCommand()`. `Estado` es la máquina de estados del cronómetro y `Oyente` es la interfaz que implementa la Activity para recibir avisos sin que el servicio dependa de ella. Se guardan `totalMs`, `restanteMs` y `finEnMs` (instante de llegada a cero).

> **Código completo en el Anexo.** `CountDownService.java` líneas 31–72: acciones, canales, `enum Estado`, `interface Oyente` y campos (Anexo A).

<p align="center">
  <img src="docs/img/estados.png" width="340" alt="Figura 4. Máquina de estados del cronómetro (CountDownService.Estado).">
  <br><em>Figura 4. Máquina de estados del cronómetro (CountDownService.Estado).</em>
</p>

#### Ciclo de vida

`onCreate()` se ejecuta una sola vez: obtiene el `NotificationManager` y crea los canales. `onStartCommand()` atiende las acciones (desde la Activity o desde los botones de la notificación) y devuelve `START_NOT_STICKY`. `onBind()` entrega el `Binder` local y `onDestroy()` cancela la tarea pendiente para no dejar trabajo huérfano.

> **Código completo en el Anexo.** `CountDownService.java` líneas 73–110: `onCreate()`, `onStartCommand()`, `onBind()` y `onDestroy()` (Anexo A).

#### Comandos del cronómetro

`iniciar()` rechaza valores no positivos (defensa adicional a la validación de la Activity), pasa a primer plano y arranca el bucle. `pausar()` guarda el tiempo restante real; `reanudar()` calcula un nuevo instante final. `reiniciar()` quita la notificación con `stopForeground(STOP_FOREGROUND_REMOVE)` (constante de valor 1 en `android.app.Service`) y llama a `stopSelf()`: si la Activity sigue vinculada, el servicio vive hasta que ella se desvincule, pero ya no está «iniciado».

> **Código completo en el Anexo.** `CountDownService.java` líneas 111–163: `iniciar()`, `pausar()`, `reanudar()`, `alternar()` y `reiniciar()` (Anexo A).

#### Bucle de conteo con Handler

El `Runnable tic` se publica en el `Looper` principal. No suma «un segundo» en cada vuelta: calcula `finEnMs - SystemClock.elapsedRealtime()`, un reloj monotónico que no cambia si el usuario ajusta la hora, así los retrasos del `Handler` no se acumulan. El siguiente tic se programa justo para el próximo cambio de segundo. Al llegar a 0, `terminar()` publica la notificación de fin y avisa por `Oyente.alTerminar()` (Snackbar) o, si no hay Activity conectada, con un `Toast`.

> **Código completo en el Anexo.** `CountDownService.java` líneas 164–219: `Runnable tic`, `terminar()`, `publicar()` y `formatear()` (Anexo A).

#### Notificaciones y paso a primer plano

| Canal | Importancia (valor) | Comportamiento según la guía «Notification channels» |
|---|---|---|
| `canal_conteo` | `IMPORTANCE_LOW` (2) | Sin sonido: adecuado para una notificación que se actualiza cada segundo. |
| `canal_fin` | `IMPORTANCE_HIGH` (4) | Urgente: sonido y notificación emergente (heads-up). |

`entrarEnPrimerPlano()` llama a `startForeground()` con el tipo `FOREGROUND_SERVICE_TYPE_SPECIAL_USE` (valor `0x40000000`) en Android 14 o superior. La notificación de conteo es `setOngoing(true)`, `setOnlyAlertOnce(true)` y `setSilent(true)`, muestra una barra de progreso (`setProgress`) y dos acciones (`addAction`) que llegan como `PendingIntent.getService()` a `onStartCommand()`. Desde Android 12 cada `PendingIntent` debe declarar su mutabilidad; aquí se usa `FLAG_IMMUTABLE`.

> **Código completo en el Anexo.** `CountDownService.java` líneas 220–297: `crearCanales()`, constructores de notificaciones y `PendingIntent` (Anexo A).

`app/src/main/java/mx/edu/tesoem/g7s12/p_servicecountdown/CountDownService.java` · CREADO · líneas 235–245 de 313

```java
    /** Android 14 (API 34) o superior exige pasar el tipo declarado en el manifiesto. */
    private void entrarEnPrimerPlano() {
        Notification notificacion = construirNotificacionConteo();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(ID_NOTIFICACION_CONTEO, notificacion,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(ID_NOTIFICACION_CONTEO, notificacion);
        }
    }

```

#### Comunicación con la Activity: Binder local

La guía de servicios vinculados indica que, si el servicio solo lo usa la propia app y no cruza procesos, la opción preferida es **extender `Binder`**: `LocalBinder.getServicio()` devuelve la instancia y la Activity llama a sus métodos públicos directamente. `setOyente()` envía el estado actual al conectarse, por eso tras rotar la pantalla la Activity nueva muestra de inmediato el tiempo correcto.

> **Código completo en el Anexo.** `CountDownService.java` líneas 298–313: `LocalBinder` y `setOyente()` (Anexo A).

---

## 7. Estructura de la pantalla (activity_main.xml)

> **Código completo en el Anexo.** `activity_main.xml` completo en el Anexo B · `MainActivity.java` completo en el Anexo A.

La raíz es un `ScrollView` (la pantalla se puede desplazar en horizontal o con el teclado abierto) con fondo `?attr/colorSurface`; dentro, un `LinearLayout` vertical apila las cuatro secciones.

El inicio de `activity_main.xml` declara la raíz y los contenedores generales; cada sección marcada con un comentario `<!-- ===== -->` se explica en su propio paso.

---

## 8. ENCABEZADO

> **Código completo en el Anexo.** `activity_main.xml` líneas 23–47 (Anexo B).

Título y subtítulo con la escala tipográfica de Material 3 (`textAppearanceHeadlineSmall` y `textAppearanceBodyMedium`) y roles de color (`colorPrimary`, `colorOnSurfaceVariant`). No tiene código Java.

---

## 9. VALOR INICIAL (TEXTNUMBER)

> **Código completo en el Anexo.** `activity_main.xml` líneas 48–74 (Anexo B) · `MainActivity.java` líneas 72–107: `configurarValorInicial()` y `leerSegundos()` (Anexo A).

El control «Number» de la paleta de Android Studio (TextNumber) es un `EditText` con `android:inputType="number"`. Aquí se usa su versión Material: `TextInputEditText` dentro de un `TextInputLayout`, que aporta etiqueta flotante, icono, texto de ayuda, contador y mensaje de error. El estilo por defecto lo da el tema con `textInputStyle` → `Widget.Material3.TextInputLayout.OutlinedBox`.

| Atributo | Efecto en la validación |
|---|---|
| `android:inputType="number"` | Teclado numérico que **solo acepta dígitos**: sin signo ni punto decimal. Para admitir negativos haría falta `numberSigned`, que aquí no se usa. En la prueba, al escribir `-0` el campo guardó solo `0`. |
| `android:maxLength="5"` | Máximo 99 999 segundos (27 h 46 min 39 s): el valor cabe en `long` y en milisegundos en `int`. |
| `app:counterEnabled` / `counterMaxLength` | Contador «n/5» bajo el campo. |
| `app:helperText` | Ayuda permanente: «Número entero mayor que 0». |
| `setError()` en Java | Contorno, etiqueta e icono en `?attr/colorError` con el mensaje correspondiente. |

`leerSegundos()` aplica tres reglas: el campo no puede estar vacío, el texto debe cumplir la expresión regular `\d+` (solo dígitos: sin signo `-` ni punto) y el valor debe ser **mayor que 0** (0 no es positivo). El `TextWatcher` borra el error en cuanto el usuario vuelve a escribir.

<p align="center">
  <img src="docs/img/s02_valor_inicial.png" width="225" alt="Figura 5. Captura real: validación del TextNumber vacío (izquierda) y con 0 (derecha).">
  <br><em>Figura 5. Captura real: validación del TextNumber vacío (izquierda) y con 0 (derecha).</em>
</p>

---

## 10. CRONÓMETRO EN PANTALLA

Una `MaterialCardView` con `style="?attr/materialCardViewFilledStyle"` (en Material 1.14.0 el tema lo resuelve a `Widget.Material3.CardView.Filled`) agrupa un `CircularProgressIndicator` y el tiempo superpuestos en un `FrameLayout`. `android:fontFeatureSettings="tnum"` usa dígitos de ancho fijo para que el texto no «baile» al cambiar cada segundo.

> **Código completo en el Anexo.** `activity_main.xml` líneas 75–131 (Anexo B) · `MainActivity.java` líneas 108–135: `configurarCronometro()` y `mostrar()` (Anexo A).

`mostrar()` es el único método que pinta el estado: texto `MM:SS` (u `HH:MM:SS`), avance del anillo (0 a 1000, proporcional al tiempo restante), texto del estado y texto e icono del botón principal. El campo de entrada solo se habilita con el cronómetro detenido.

<p align="center">
  <img src="docs/img/s03_cronometro.png" width="225" alt="Figura 6. Captura real: conteo en curso (izquierda) y en pausa (derecha).">
  <br><em>Figura 6. Captura real: conteo en curso (izquierda) y en pausa (derecha).</em>
</p>

---

## 11. BOTONES DE CONTROL

> **Código completo en el Anexo.** `activity_main.xml` líneas 132–164 (Anexo B) · `MainActivity.java` líneas 136–174: listeners e `iniciarConteo()` (Anexo A).

El primer `Button` no declara `style`: el inflador Material lo convierte en `MaterialButton` con el estilo por defecto del tema (Filled). El segundo usa `Widget.Material3.Button.TonalButton`, cuyo `materialThemeOverlay` es `ThemeOverlay.Material3.Button.TonalButton` (verificado en 1.14.0).

| Estado del servicio | Botón Iniciar/Pausar hace… | Botón Reiniciar hace… |
|---|---|---|
| DETENIDO | Valida el TextNumber, pide permiso de notificaciones (API 33+) y llama a `startForegroundService()`. | `servicio.reiniciar()`, contador a 00:00 y TextNumber vacío. |
| CORRIENDO | `servicio.pausar()`; el botón cambia a «Reanudar». | Igual: detiene el servicio y limpia. |
| PAUSADO | `servicio.reanudar()`; el botón cambia a «Pausar». | Igual: detiene el servicio y limpia. |

<p align="center">
  <img src="docs/img/s04_botones.png" width="225" alt="Figura 7. Captura real: fin del conteo con notificación emergente y Snackbar (izquierda); después de Reiniciar (derecha).">
  <br><em>Figura 7. Captura real: fin del conteo con notificación emergente y Snackbar (izquierda); después de Reiniciar (derecha).</em>
</p>

---

## 12. La Activity: MainActivity.java

> **Código completo en el Anexo.** `MainActivity.java` líneas 175–199 · `MainActivity.java` líneas 200–235 · `MainActivity.java` líneas 236–250 (Anexo A).

`onCreate()` activa edge-to-edge, infla el layout y llama a `configurarValorInicial()`, `configurarBotones()`, `configurarCronometro()` y `configurarPermisoNotificaciones()`; los botones se buscan antes que el cronómetro porque `mostrar()` cambia su texto e icono. **Permiso de notificaciones**: `registerForActivityResult()` registra el contrato `RequestPermission`; con o sin permiso se inicia el conteo, porque un servicio en primer plano no necesita `POST_NOTIFICATIONS` para ejecutarse (solo para mostrar sus avisos en el cajón). **Conexión con el servicio**: `bindService()` en `onStart()` y `unbindService()` en `onStop()` mantienen la conexión solo mientras la pantalla es visible, como sugiere la guía de servicios vinculados; `onServiceDisconnected()` no se llama al desvincularse, solo si el proceso del servicio muere. **Avisos del servicio**: la Activity implementa `Oyente`; `alTerminar()` muestra el Snackbar anclado sobre los botones.

`AppCompatActivity` usa el inflador Material del tema. `onCreate()` infla el layout con `setContentView()` (el color dinámico ya se aplicó en `onActivityPreCreated`) y engancha los listeners de cada componente.

---

## 13. Recursos y clases de la práctica

Los iconos son Vector Assets de Android Studio: `android:tint="?attr/colorControlNormal"` toma el color del tema; dentro de un `MaterialButton` el color lo impone `iconTint` del estilo. Los temas fijan `android:windowLightStatusBar` para que los iconos de la barra de estado se lean sobre `colorSurface` en modo claro y oscuro (con edge-to-edge el contenido se dibuja detrás de las barras).

Archivos creados o modificados que completan la práctica. Los recursos de color usan roles del tema (`?attr/…`) para adaptarse al modo oscuro y a Material You.

`gradle/libs.versions.toml` · MODIFICADO · completo, 22 líneas

```toml
[versions]
agp = "9.5.3"
junit = "4.13.2"
junitVersion = "1.1.5"
espressoCore = "3.5.1"
appcompat = "1.6.1"
material = "1.14.0"
activityKtx = "1.13.0"
constraintlayout = "2.1.4"

[libraries]
junit = { group = "junit", name = "junit", version.ref = "junit" }
ext-junit = { group = "androidx.test.ext", name = "junit", version.ref = "junitVersion" }
espresso-core = { group = "androidx.test.espresso", name = "espresso-core", version.ref = "espressoCore" }
appcompat = { group = "androidx.appcompat", name = "appcompat", version.ref = "appcompat" }
material = { group = "com.google.android.material", name = "material", version.ref = "material" }
activity-ktx = { group = "androidx.activity", name = "activity-ktx", version.ref = "activityKtx" }
constraintlayout = { group = "androidx.constraintlayout", name = "constraintlayout", version.ref = "constraintlayout" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }

```

Archivos completos en el Anexo B: `values/strings.xml` (todos los textos; `notif_restante` usa el marcador `%1$s`), `values/themes.xml` y `values-night/themes.xml`, y los iconos `ic_play_arrow`, `ic_pause`, `ic_replay` e `ic_timer` (24 dp).

---

## 14. Prueba del Service en el emulador

Al pulsar Iniciar por primera vez en Android 13 o superior aparece el diálogo del sistema «Allow Cronómetro con Service to send you notifications?» con las opciones «Allow» y «Don’t allow» (textos leídos con `uiautomator` en el emulador en inglés). Con el conteo en marcha, la notificación muestra el tiempo restante con sus acciones; si la app pasa a segundo plano, el servicio sigue contando y al terminar avisa con notificación emergente y `Toast`.

<p align="center">
  <img src="docs/img/servicio_notificaciones.png" width="225" alt="Figura 8. Captura real: notificación del conteo en pausa con sus acciones (izquierda) y fin del conteo con la app en segundo plano: notificación emergente y Toast (derecha).">
  <br><em>Figura 8. Captura real: notificación del conteo en pausa con sus acciones (izquierda) y fin del conteo con la app en segundo plano: notificación emergente y Toast (derecha).</em>
</p>

#### Estado del Service con dumpsys

`dumpsys activity services` muestra cómo ve el sistema al servicio. Con la Activity abierta y el cronómetro detenido el servicio solo está **vinculado**: su registro no muestra `startRequested=true` ni `isForeground`. Tras pulsar Iniciar, el servicio está **iniciado** (`startRequested=true`) y **en primer plano** (`isForeground=true`) con el tipo `0x40000000` (`specialUse`) y la notificación del canal `canal_conteo`:

```bash
$ adb shell dumpsys activity services mx.edu.tesoem.g7s12.p_servicecountdown | grep -E 'ServiceRecord|isForeground|startRequested|createdFromFg'
  * ServiceRecord{f0d5b0f u0 mx.edu.tesoem.g7s12.p_servicecountdown/.CountDownService c:mx.edu.tesoem.g7s12.p_servicecountdown}
    isForeground=true foregroundId=1 types=0x40000000 foregroundNoti=Notification(channel=canal_conteo shortcut=null contentView=null vibrate=null sound=null defaults=0 flags=ONGOING_EVENT|ONLY_ALERT_ONCE|NO_CLEAR|FOREGROUND_SERVICE color=0x00000000 category=progress groupKey=silent actions=2 vis=PRIVATE)
    lastActivity=-1s537ms restartTime=-7s301ms createdFromFg=true
    startRequested=true delayedStop=false stopIfKilled=true callStart=true lastStartId=1
```

Al terminar, `stopSelf()` deja el servicio solo vinculado (`startRequested=false`); la notificación de fin (`id=2`, `importance=4`) queda publicada. Al detener la app, ya no queda ningún servicio:

```bash
$ adb shell dumpsys activity services mx.edu.tesoem.g7s12.p_servicecountdown | grep -E 'ServiceRecord|isForeground|startRequested'
  * ServiceRecord{3e9b410 u0 mx.edu.tesoem.g7s12.p_servicecountdown/.CountDownService c:mx.edu.tesoem.g7s12.p_servicecountdown}
    startRequested=false delayedStop=false stopIfKilled=true callStart=false lastStartId=1
$ adb shell dumpsys notification | grep -E 'NotificationRecord.*mx.edu.tesoem.g7s12.p_servicecountdown'
    NotificationRecord(0x06d9a0a1: pkg=mx.edu.tesoem.g7s12.p_servicecountdown user=UserHandle{0} id=2 tag=null importance=4 key=0|mx.edu.tesoem.g7s12.p_servicecountdown|2|null|10211: Notification(channel=canal_fin shortcut=null contentView=null vibrate=null sound=null defaults=0 flags=AUTO_CANCEL color=0x00000000 category=alarm vis=PRIVATE))
$ adb shell dumpsys activity services mx.edu.tesoem.g7s12.p_servicecountdown
ACTIVITY MANAGER SERVICES (dumpsys activity services)
  (nothing)
```

| Comando / campo | Significado |
|---|---|
| `adb shell dumpsys activity services <paquete>` | Estado de los servicios del paquete en el `ActivityManager`; `(nothing)` = ninguno en ejecución. |
| `adb shell dumpsys notification` | Notificaciones publicadas; se filtra por el paquete con `grep`. |
| `isForeground` / `foregroundId` / `types` | Si está en primer plano, id de su notificación y tipo declarado. |
| `startRequested` | `true` mientras el servicio está iniciado y no ha llamado a `stopSelf()`. |
| `createdFromFg` | El servicio se creó con la app en primer plano. |
| `stopIfKilled` | `true` porque `onStartCommand()` devolvió `START_NOT_STICKY`. |

> **El estado sobrevive a la Activity.** Prueba de rotación: con un conteo de 90 s en marcha se giró el emulador con `adb shell settings put system user_rotation 1`; la Activity se recreó y mostró 01:25 continuando el conteo, porque el estado vive en el servicio y no en la Activity.

---

## 15. Compilación con Gradle

La tarea `assembleDebug` compila el código Java, enlaza los recursos con AAPT2, convierte el bytecode a DEX y firma el APK con la llave de depuración.

```bash
$ ./gradlew assembleDebug --console=plain | tail -n 3
BUILD SUCCESSFUL in 1s
33 actionable tasks: 33 up-to-date
Configuration cache entry reused.
$ ls -la app/build/outputs/apk/debug/
total 15348
drwxr-xr-x. 1 moko moko       66 nov 25 14:10 .
drwxr-xr-x. 1 moko moko       10 nov 25 14:10 ..
-rw-r--r--. 1 moko moko 15708754 nov 25 15:28 app-debug.apk
-rw-r--r--. 1 moko moko      420 nov 25 15:28 output-metadata.json
```

| Comando / parámetro | Significado |
|---|---|
| `./gradlew assembleDebug` | Construye la variante debug; el APK queda en `app/build/outputs/apk/debug/app-debug.apk`. |
| `--console=plain \| tail -n 3` | Salida de texto sin animaciones; `tail -n 3` muestra solo las tres últimas líneas (resultado y número de tareas) en lugar de la lista completa de tareas. |
| `ls -la <carpeta>` | Lista en formato largo (`-l`) incluyendo ocultos (`-a`); confirma que el APK existe y su tamaño. |

---

## 16. Prueba en el emulador

**ADB** (Android Debug Bridge) comunica el equipo con el dispositivo. Se comprueba que el emulador terminó de arrancar, se instala el APK y se inicia la Activity en frío; el búfer de fallos vacío confirma que no hubo cierres inesperados.

```bash
$ adb devices
List of devices attached
emulator-5554    device
$ adb shell getprop sys.boot_completed
1
$ adb shell getprop ro.build.version.release
15
$ adb shell getprop ro.build.version.sdk
35
```

```bash
$ adb install -r app/build/outputs/apk/debug/app-debug.apk
Performing Streamed Install
Success
```

```bash
$ adb shell am force-stop mx.edu.tesoem.g7s12.p_servicecountdown
$ adb shell am start -W -n mx.edu.tesoem.g7s12.p_servicecountdown/.MainActivity
Starting: Intent { cmp=mx.edu.tesoem.g7s12.p_servicecountdown/.MainActivity }
Status: ok
LaunchState: COLD
Activity: mx.edu.tesoem.g7s12.p_servicecountdown/.MainActivity
TotalTime: 826
WaitTime: 828
Complete
$ adb logcat -d -b crash
```

| Comando / parámetro | Significado |
|---|---|
| `adb devices` | Lista dispositivos; el estado `device` indica que acepta comandos. |
| `adb shell getprop <propiedad>` | `sys.boot_completed` vale 1 al terminar el arranque; `ro.build.version.release` y `ro.build.version.sdk` dan la versión y el nivel de API. |
| `adb install -r` | Instala el APK; `-r` reemplaza la app conservando sus datos. |
| `am force-stop` / `am start -W -n paquete/.Clase` | Detiene el proceso e inicia la Activity esperando a que abra; `LaunchState: COLD` indica arranque en frío. |
| `adb logcat -d -b crash` | Vuelca el búfer de fallos; sin salida = sin cierres inesperados. |

#### Errores comunes y su solución

| Síntoma | Causa | Solución |
|---|---|---|
| `MissingForegroundServiceTypeException` al llamar a `startForeground()` | El `<service>` no declara `android:foregroundServiceType` (Android 14+). | Declarar `foregroundServiceType="specialUse"` y su `<property>`. |
| `SecurityException` al pasar a primer plano | Falta `FOREGROUND_SERVICE` o `FOREGROUND_SERVICE_SPECIAL_USE`. | Agregar ambos `<uses-permission>`. |
| `ForegroundServiceStartNotAllowedException` | Se intentó iniciar el servicio en primer plano con la app en segundo plano (Android 12+). | Iniciarlo desde una acción del usuario con la Activity visible. |
| El conteo corre pero no se ve ninguna notificación | Permiso `POST_NOTIFICATIONS` denegado (Android 13+) o canal no creado. | Conceder el permiso en Ajustes; crear los canales en `onCreate()`. |
| El servicio no se destruye al cerrar la Activity | Está iniciado: un servicio iniciado y vinculado no se destruye al desvincularse. | Llamar a `stopSelf()` al terminar o reiniciar. |
| Iconos blancos de la barra de estado sobre el fondo claro (visto en esta práctica) | Con edge-to-edge la app se dibuja detrás de la barra y el tema no indicaba que el fondo es claro. | `android:windowLightStatusBar` = `true` en `values/themes.xml` y `false` en `values-night`. |
| `IllegalArgumentException: The style on this component requires your app theme to be Theme.MaterialComponents (or a descendant)` | El tema de la app no es Material. | Heredar de `Theme.Material3.*`. |

---

## Conclusiones

Un Service es un componente sin interfaz con ciclo de vida propio que se ejecuta en el hilo principal; por eso el conteo se programó con un `Handler` que no bloquea, y el estado vive en el servicio y no en la Activity: sobrevive a la rotación y a que el usuario cambie de app.

Combinar servicio **iniciado** (`startForegroundService()` + `startForeground()`) y **vinculado** (`bindService()` + `Binder` local) permite que el trabajo continúe sin la Activity y, a la vez, que la Activity lo controle y muestre su avance; `dumpsys` confirmó cada estado (`startRequested`, `isForeground`, tipo `specialUse`).

Las reglas actuales de Android (canales, `POST_NOTIFICATIONS`, tipo y permiso de servicio en primer plano, inicio solo desde primer plano) se cumplen en el manifiesto y en el código; la validación del TextNumber con `inputType="number"` y la regla «mayor que 0» garantizan un valor inicial positivo.

Material Design 3 se activó con tres piezas (dependencia, tema `Theme.Material3.*` y `AppCompatActivity`) y Material You con `DynamicColors` en la clase `Application`. Al usar roles de color del tema en lugar de colores fijos, la misma interfaz se adapta al modo oscuro y a la paleta del sistema sin recompilar.

---

## Preguntas de reflexión

1. ¿Por qué un Service no es un hilo? ¿Qué pasaría si el bucle de conteo usara `Thread.sleep(1000)` dentro de `onStartCommand()`?
2. ¿Qué diferencia hay entre un servicio iniciado y uno vinculado? ¿Cuándo se destruye el servicio de esta práctica?
3. ¿Por qué el tiempo restante se calcula con `SystemClock.elapsedRealtime()` y no restando 1 en cada tic?
4. ¿Qué ocurre con la notificación del servicio si el usuario niega `POST_NOTIFICATIONS`? ¿Se detiene el conteo?

---

## Retos de mejora

1. Agrega un selector de minutos y segundos (dos TextNumber o un `MaterialTimePicker`) y conviértelo a segundos antes de iniciar el servicio.
2. Reproduce un sonido o vibración al terminar usando el canal `canal_fin` con `setSound()` o `setVibrationPattern()` y explica por qué deben configurarse antes de crear el canal.
3. Programa el aviso final con `AlarmManager.setExactAndAllowWhileIdle()` para que suene aunque el sistema detenga el proceso, y documenta el permiso `SCHEDULE_EXACT_ALARM`.
