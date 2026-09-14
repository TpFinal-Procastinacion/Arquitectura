# Documento de Arquitectura — App Anti-Procrastinación

> **Última actualización:** 6 de agosto de 2026
> **Equipo:** App Anti-Procrastinación — 8 integrantes
> **Institución:** Instituto Politécnico Modelo

> 📌 **Para qué sirve este documento:**
> Es la referencia técnica del proyecto. Si en algún momento alguien del equipo no recuerda
> por qué tomaron cierta decisión, cómo funciona una parte del sistema, o qué tecnología
> usar para algo, la respuesta debería estar acá.

---

## Índice

1. [¿Qué estamos construyendo?](#1-qué-estamos-construyendo)
2. [Cómo está dividido el sistema](#2-cómo-está-dividido-el-sistema)
3. [La APP — lo que corre en el celular](#3-la-app--lo-que-corre-en-el-celular)
4. [Firebase — qué es y para qué lo usamos](#4-firebase--qué-es-y-para-qué-lo-usamos)
5. [El Backend — lo que corre en un servidor](#5-el-backend--lo-que-corre-en-un-servidor)
6. [El Panel de Admin — solo para administradores](#6-el-panel-de-admin--solo-para-administradores)
7. [Decisiones técnicas — por qué elegimos cada cosa](#7-decisiones-técnicas--por-qué-elegimos-cada-cosa)
8. [Qué funciona sin internet y qué no](#8-qué-funciona-sin-internet-y-qué-no)
9. [Cómo llega una notificación social al celular](#9-cómo-llega-una-notificación-social-al-celular)
10. [Stack tecnológico — resumen de todo lo que usamos](#10-stack-tecnológico--resumen-de-todo-lo-que-usamos)

---

## 1. ¿Qué estamos construyendo?

Una **app Android** que reemplaza la pantalla de inicio del teléfono (el "Launcher") y que tiene
tres funciones principales:

**Función 1 — Bloqueo de redes sociales**
El usuario elige qué apps quiere limitar (TikTok, Instagram, etc.) y define cuánto tiempo
por día puede usarlas. Cuando llega al límite, la app muestra una advertencia o directamente
bloquea el acceso según el nivel que tenga configurado.

**Función 2 — Tareas y sesiones de foco**
El usuario carga sus tareas con fecha límite. Puede iniciar una "sesión de foco" donde el
celular bloquea las redes mientras estudia/trabaja. El tiempo que dedica a las tareas le
"gana" tiempo extra para usar las redes después.

**Función 3 — Competencia con amigos**
Los usuarios pueden crear grupos con amigos/compañeros y competir para ver quién usa menos
las redes. Hay un ranking en tiempo real. El grupo puede ponerse reglas (modo estricto
obligatorio para todos, por ejemplo).

---

## 2. Cómo está dividido el sistema

El sistema tiene **4 partes** que trabajan juntas:

```
┌─────────────────────────────────────────────────────────────────────────────┐
│  CELULAR DEL USUARIO                                                        │
│  La APP (Java nativo, Android)                                              │
│  → Lo que ve y usa el usuario todos los días                                │
│  → Funciona sin internet para todo lo personal                              │
└──────────────────────────────┬──────────────────────────────────────────────┘
                               │ se comunica con
          ┌────────────────────┼────────────────────┐
          ▼                    ▼                    ▼
┌─────────────────┐  ┌─────────────────┐  ┌─────────────────────────────────┐
│   FIREBASE      │  │   BACKEND       │  │   PANEL ADMIN                   │
│   (Google)      │  │   PROPIO        │  │   (solo administradores)        │
│                 │  │                 │  │                                 │
│ • Login/sesión  │  │ • Lógica de     │  │ • Reportes estadísticos         │
│ • Ranking en    │  │   competencia   │  │ • Vista global de uso           │
│   tiempo real   │  │ • Grupos y      │  │ • No lo ve el usuario final     │
│                 │  │   desafíos      │  │                                 │
└─────────────────┘  └─────────────────┘  └─────────────────────────────────┘
```

> **Importante:** Firebase es un servicio de Google que ya existe, no lo programamos nosotros.
> El Backend y el Panel Admin sí los desarrollamos nosotros.

---

## 3. La APP — lo que corre en el celular

**Tecnología: Java nativo con Android Studio**

La app está hecha en Java, que es el lenguaje oficial de Android. Se desarrolla con
Android Studio (el IDE — el programa donde se escribe el código).

### 3.1 — ¿Qué hace exactamente?

La app tiene varios módulos internos. Acá está cada uno explicado:

---

### 🏠 Launcher (la pantalla de inicio)

**Qué es:** cuando instalás la app y la abrís por primera vez, Android te pregunta
"¿Querés usar esta app como pantalla de inicio?". Si aceptás, cada vez que apretás
el botón de home del celular, en vez de ver el launcher de fábrica, ves el nuestro.

**Qué muestra:** la grilla de apps instaladas, acceso rápido al calendario/tareas,
al ranking del grupo y al seguimiento de tiempo.

**Dato técnico:** esto se activa poniendo una línea en el archivo `AndroidManifest.xml`
del proyecto. Android detecta esa línea y sabe que la app puede ser un launcher.

---

### 📅 Calendario y Tareas

**Qué hace:** el usuario carga sus tareas con nombre, materia, fecha límite y tiempo
estimado. La app también puede leer los eventos que ya estén en el calendario de Google
del celular (sin tener que cargarlos de nuevo).

**Dato técnico:** Android tiene un "calendario del sistema" que ya sincroniza con
Google Calendar si el usuario tiene la cuenta configurada. La app lee ese calendario
directamente. Todo se guarda también en la base de datos local del celular (Room).

---

### ⚙️ Config (Configuración)

**Qué hace:** tiene dos partes.

La primera es la configuración propia de la app: cuántos minutos por día de cada red
social, si el modo estricto está activado, el ratio de recompensa (cuánto tiempo de
foco = cuánto tiempo de red), horarios de notificaciones, etc.

La segunda es el asistente de permisos: la app necesita permisos especiales de Android
para poder bloquear otras apps y medir el tiempo de uso. Estos permisos NO se pueden
pedir con un diálogo normal — el usuario tiene que ir a los ajustes del sistema y
activarlos manualmente. La app lo guía paso a paso.

> **¿Por qué estos permisos son especiales?**
> Porque son muy poderosos. Saber qué app está abierta en tiempo real y poder
> mostrar cosas encima de otras apps son funciones que Android protege mucho.
> No se pueden otorgar automáticamente, el usuario tiene que hacerlo a propósito.

---

### 🔒 Motor de Bloqueo

**Qué hace:** corre en segundo plano todo el tiempo. Hace dos cosas:
1. Mide cuántos minutos lleva el usuario en cada app marcada (TikTok, Instagram, etc.)
2. Cuando llega al límite, actúa según el nivel configurado

**Los 3 niveles:**

Los niveles escalan automáticamente: si el usuario ignora el Nivel 1, pasa al Nivel 2. Si ignora el Nivel 2, pasa al Nivel 3. El usuario es informado de todo esto durante la configuración inicial — no hay sorpresas en el momento.

| Nivel | Cuándo se activa | Qué pasa | ¿Se puede ignorar? |
|---|---|---|---|
| **Nivel 1 — Blando** | Al llegar al 100% del límite diario | Aparece un overlay a pantalla completa. El usuario tiene que esperar 10 segundos **o** confirmar dos veces para poder seguir **abriendo esa app de red social**. El ícono de la tarea pendiente aparece flotante en el borde de la pantalla y empieza a crecer. | Sí, siempre |
| **Nivel 2 — Insistente** | Se activa automáticamente si el usuario ignoró el Nivel 1 y sigue usando | Se notifica que se escaló al Nivel 2. Cada vez que abre una app bloqueada, aparece un overlay más invasivo que el del Nivel 1. Para poder seguir, tiene que escribir en un campo de texto el nombre de su tarea pendiente. La pantalla se oscurece progresivamente con cada minuto de uso. El celular vibra brevemente cada 2 minutos. | Sí, siempre |
| **Nivel 3 — Estricto** | Se activa automáticamente si el usuario ignoró el Nivel 2, o si el grupo lo definió como regla del desafío | La app queda **completamente bloqueada hasta las 00:00**. Al intentar abrirla, aparece de inmediato un overlay que cubre el 70% de la pantalla con las tareas pendientes y el tiempo que llevan vencidas — sin opción de cerrar ni continuar. Sin advertencia en el momento (el usuario fue informado en la configuración inicial). | No, salvo con el "pase de emergencia" (1 por semana, validado en el servidor) |

### Ideas de incomodidad — referencia de diseño

El objetivo central es que **usar el teléfono sea incómodo mientras hay tareas pendientes**, no que sea imposible. La incomodidad escala con el nivel.

Todas estas son overlay visuales mostradas encima de cualquier app usando el permiso `SYSTEM_ALERT_WINDOW`:

| Idea | Nivel sugerido | Descripción |
|---|---|---|
| **Ícono flotante que crece** | 1 → 2 → 3 | El ícono de la tarea pendiente aparece en el borde de la pantalla y crece con cada minuto de uso. En Nivel 1 ocupa ~10%, en Nivel 2 ~40%, en Nivel 3 ~70% de la pantalla. |
| **Apps grises en el launcher** | 1 | Las apps bloqueadas se muestran en escala de grises con un candado encima. |
| **Contador de "deuda" en tiempo real** | 1 | Widget fijo no cerrable: *"Llevas +12 min sobre tu límite"* que sube en vivo. |
| **Campo de texto para confirmar** | 2 | Para seguir usando una app bloqueada, hay que escribir el nombre de la tarea pendiente. Crea fricción sin bloquear. |
| **Niebla oscura progresiva** | 2 | Overlay semi-transparente que va oscureciendo la pantalla a medida que pasa el tiempo en la app bloqueada. |
| **Vibración háptica periódica** | 2 | El celular vibra brevemente cada 2 minutos mientras está en una app bloqueada. |
| **Wallpaper del launcher cambia** | 3 | El fondo de la pantalla de inicio cambia automáticamente para mostrar la lista de tareas pendientes con fondo rojo. |
| **Overlay de bloqueo fijo** | 3 | Cubre el 70% de la pantalla con las tareas pendientes. No se puede cerrar ni mover. |

**Dato técnico:** para detectar qué app está abierta en primer plano se usa
`UsageStatsManager`. Para mostrar los overlays encima de otras apps se usa
`WindowManager` con el permiso `SYSTEM_ALERT_WINDOW`. El motor corre como
`ForegroundService` (obligatorio desde Android 8 / API 26 en adelante) para que
el sistema operativo no lo cierre por optimización de batería — esto muestra una
notificación persistente pequeña en la barra de estado.

> **Versión mínima de Android soportada: API 26 (Android 8.0)**
> Cubre aproximadamente el 99% de los dispositivos activos. Por debajo de API 26,
> los `ForegroundService` no funcionan con las restricciones actuales y el motor
> no podría garantizar su funcionamiento en segundo plano.

---

### 🏆 Competencia (Ranking y Grupos)

**Qué hace:** muestra el ranking del grupo, los desafíos activos y el progreso de
cada integrante.

Los **desafíos** son tareas extra **predefinidas por la app** desde un catálogo fijo
(ej: *"No uses Instagram por 3 días"*, *"Completá 5 sesiones de foco esta semana"*).
El grupo los activa, no los crea. Si el usuario completa el desafío antes de que venza,
**gana los puntos indicados**. Los puntos se acumulan en su perfil dentro del grupo
y se muestran junto al ranking.

**Dato técnico:** los datos del ranking y los desafíos viven en Firestore (ver sección 4). La app
se "suscribe" a esos datos, lo que significa que cuando alguien del grupo completa un desafío
o cambia de posición, **la app lo ve automáticamente sin tener que recargar nada**.

**Sin internet:** muestra los últimos datos que guardó, con un aviso visible:
*"⚠ Sin conexión — mostrando datos del [fecha y hora del último sync]"*

---

### 🔔 Notificaciones

Hay dos tipos completamente distintos. Es importante entender la diferencia:

**Tipo A — Notificaciones locales (SIN internet):**
Son las que programa la propia app en el celular. No pasan por ningún servidor.
Ejemplos: "Tu tarea vence en 2 horas", "Resumen del día: usaste 45 min de TikTok",
el ícono flotante que crece cuando tenés tareas pendientes.

**Tipo B — Notificaciones push (CON internet):**
Son las que manda el servidor cuando pasa algo social. La app no las programa,
las recibe del exterior.
Ejemplos: "Te pasaron en el ranking", "El desafío terminó", "Te invitaron a un grupo".

---

### 💾 Base de Datos Local (Room)

**Qué es:** una mini base de datos que vive en el celular del usuario. Guarda todo
lo que la app necesita para funcionar sin internet.

**Qué guarda:**

| Tabla | Qué contiene |
|---|---|
| `tasks` | Todas las tareas del usuario |
| `focus_sessions` | Historial de sesiones de foco y tiempo ganado |
| `app_usage` | Minutos de uso por app por día |
| `config` | Todos los ajustes y preferencias |
| `permissions_state` | Si los permisos especiales están activados o no |
| `ranking_cache` | El último ranking descargado de internet, con fecha y hora |
| `challenges_cache` | Los desafíos activos del grupo |

---

## 4. Firebase — qué es y para qué lo usamos

Firebase es un conjunto de servicios de Google. **No lo programamos nosotros**,
lo usamos como si fuera un proveedor externo. Pagamos (o usamos el plan gratuito)
y obtenemos acceso a sus servicios.

Usamos dos de sus servicios:

### Firebase Authentication (Auth)

**Para qué:** manejar el login y registro de usuarios.

**Cómo funciona:**
1. El usuario abre la app y se registra con email y contraseña
2. Firebase verifica eso y le da un "token" (como un ticket de entrada)
3. Cada vez que la app hace algo que requiere saber quién es el usuario
   (mandar datos de uso, ver el ranking del grupo), manda ese token
4. El backend recibe el token, lo verifica con Firebase y sabe quién es

> **¿Por qué no guardamos las contraseñas nosotros?**
> Porque manejar contraseñas de forma segura es muy difícil de hacer bien.
> Firebase ya tiene todo eso resuelto. Nadie del equipo tiene que preocuparse
> por hashing, salting, rotación de tokens, etc.

### Firestore (Base de datos en tiempo real)

**Para qué:** guardar los datos de la competencia (rankings, grupos, desafíos)
de forma que todos los celulares del grupo los vean actualizados al instante.

**Cómo funciona:**
La app se "suscribe" a un documento de Firestore (ej: el ranking del grupo).
Cuando el servidor actualiza ese documento, Firestore avisa automáticamente
a todos los celulares suscritos. No hace falta que la app pregunte "¿cambió algo?"
cada tantos segundos — Firestore le avisa solo.

> **¿Por qué no guardamos esto en nuestra propia base de datos?**
> Porque hacer que múltiples celulares vean cambios en tiempo real requiere
> tecnología especial (WebSockets, etc.) que es compleja de implementar.
> Firestore ya lo tiene resuelto de forma nativa.

### Firebase Cloud Messaging (FCM)

**Para qué:** enviar notificaciones push a los celulares de los usuarios.

Cuando el servidor quiere avisarle algo a un usuario (ej: "te pasaron en el ranking"),
le manda un mensaje a FCM, y FCM se encarga de hacérselo llegar al celular.
Funciona incluso si la app está cerrada.

---

## 5. El Backend — lo que corre en un servidor

**Tecnología: Java con Spring Boot**

El backend es el "cerebro" de la parte social de la app. Corre en un servidor
(no en el celular). Lo desarrollamos nosotros.

> **¿Por qué Java también en el backend?**
> Porque la app ya está en Java. Mismo lenguaje, mismos patrones de código,
> el equipo no tiene que cambiar de forma de pensar entre una parte y la otra.

### ¿Qué hace la API?

- Crear grupos de competencia y generar el código para invitar amigos
- Recibir los datos de uso de cada usuario (cuántos minutos usó cada app hoy)
- Calcular el ranking del grupo y actualizarlo en Firestore
- Verificar si un usuario completó un desafío y sumar los puntos correspondientes
- Detectar cuando algo importante pasa (alguien completó un desafío, terminó un desafío,
  alguien superó a otro en el ranking) y avisar al sistema de notificaciones

### ¿Qué es RabbitMQ y para qué está?

RabbitMQ es una "cola de mensajes". Funciona como una bandeja de entrada:
la API deja mensajes ahí, y el sistema de notificaciones los lee y los procesa.

**¿Por qué no le avisamos directamente desde la API?**
Porque si el sistema de notificaciones se cae en ese momento, el mensaje se pierde.
Con RabbitMQ, el mensaje queda guardado en la cola hasta que el sistema de
notificaciones se recupere. Ningún "te pasaron en el ranking" se pierde.

```
Sin RabbitMQ:
  API → Notificaciones    (si Notificaciones está caído, el mensaje se pierde)

Con RabbitMQ:
  API → [cola] → Notificaciones    (si Notificaciones está caído, el mensaje
                                    espera en la cola y llega cuando vuelve)
```

### ¿Qué hace el Módulo de Notificaciones?

Lee los mensajes de la cola de RabbitMQ y los convierte en notificaciones push
que llegan al celular del usuario usando FCM.

Esto se hace directamente desde el backend Spring Boot usando el
**Firebase Admin SDK para Java** — no requiere un módulo separado en otro lenguaje.

---

## 6. El Panel de Admin — solo para administradores

Esta parte es para que los administradores del sistema puedan ver estadísticas
globales: cuánto tiempo en promedio usan las redes los usuarios, qué grupos
son más activos, etc.

**El usuario final NUNCA ve esto.** Es solo para quien administra la plataforma.

**Partes:**
- **Data Transformer (Python):** un job que corre una vez por noche, toma los datos
  de Firestore y los procesa para que sean fáciles de analizar
- **Base de datos de Analytics (PostgreSQL):** guarda los datos ya procesados
- **Módulo de Reportes (Python):** genera los reportes que pide el panel
- **Panel Admin (React):** la interfaz web donde el admin ve todo, con gráficos y tablas

---

## 7. Decisiones técnicas — por qué elegimos cada cosa

### ¿Por qué Java nativo y no Flutter?

Flutter es un framework de Google que permite hacer apps para Android **e** iOS
con un solo código. Su ventaja es la multiplataforma.

**La app es solo Android.** Sin iOS, esa ventaja no existe.

Además, las tres cosas más importantes que tiene que hacer la app
(bloquear otras apps, medir tiempo de uso, mostrar overlays) son funcionalidades
de muy bajo nivel de Android. En Flutter, igual habría que escribirlas en Java,
y "conectarlas" a Flutter por un mecanismo llamado Platform Channel.
Es decir, terminás escribiendo Java de todas formas, pero con una capa
extra de complejidad que no aporta nada.

```
Con Flutter:
  código Dart (UI) ──→ Platform Channel ──→ código Java (bloqueo real)
                        (capa extra)

Con Java nativo:
  código Java (UI + bloqueo)
  (directo, sin intermediario)
```

| ¿Qué necesitamos? | Con Flutter | Con Java nativo |
|---|---|---|
| Detectar qué app está abierta | Hay que escribirlo en Java igual | Se hace directamente en Java |
| Mostrar overlay de bloqueo | Hay que escribirlo en Java igual | Se hace directamente en Java |
| Medir tiempo de uso | Hay que escribirlo en Java igual | Se hace directamente en Java |
| SDK de Firebase | Wrapper no oficial (FlutterFire) | SDK oficial de Google |
| Consistencia con el backend | ❌ (la app sería Dart, el backend Java) | ✅ (todo Java) |

### ¿Por qué RabbitMQ y no las otras opciones?

Evaluamos tres opciones:

**Redis Pub/Sub:** muy simple, pero si el módulo de notificaciones se cae,
los mensajes que estaban en tránsito se pierden. Inaceptable para notificaciones.

**Kafka:** muy robusto, pero pensado para sistemas con millones de mensajes por
segundo (Netflix, Spotify, etc.). Para nuestro proyecto es un cañón para matar
una mosca. Muy complejo de configurar y mantener.

**RabbitMQ:** el punto medio correcto. Guarda los mensajes aunque el consumidor
esté caído, tiene colas nombradas, confirmaciones de entrega (ACKs) y es
relativamente simple de levantar con Docker.

### ¿Por qué Firestore para el ranking y no nuestra propia base de datos?

Para que el ranking se actualice en **tiempo real** en todos los celulares del grupo,
necesitamos que cuando alguien sube de posición, todos los demás lo vean
al instante sin tener que recargar la pantalla.

Hacer eso con una base de datos propia requiere implementar WebSockets o
tecnologías similares, que son complejas. Firestore ya tiene esa funcionalidad
incorporada de forma nativa y gratuita para el volumen que vamos a manejar.

### ¿Por qué no usar Node.js para el módulo de notificaciones?

~~El módulo de notificaciones fue planteado originalmente en Node.js~~. Después de revisar,
el **Firebase Admin SDK oficial de Google también existe para Java** y tiene el mismo
soporte para enviar notificaciones push (FCM). Por eso se eliminó el módulo Node.js y
el envío de notificaciones push se hace directamente desde el backend Spring Boot.

Resultado: una tecnología menos en el stack, todo el backend en un solo lenguaje (Java).

---

## 8. Qué funciona sin internet y qué no

Esta es una pregunta importante porque los usuarios pueden quedarse sin datos
en cualquier momento.

### ✅ Funciona SIEMPRE (con o sin internet)

- Ver y gestionar tareas
- Iniciar y completar sesiones de foco
- El motor de bloqueo sigue activo
- Las notificaciones de tareas (las locales)
- Toda la configuración
- Las estadísticas de uso del día

### ⚠️ Funciona CON LIMITACIONES sin internet

- **Ranking del grupo:** se muestra el último ranking guardado en el celular,
  con un banner en la pantalla que dice:
  *"⚠ Sin conexión — mostrando datos del [día y hora del último sync]"*

### ❌ NO funciona sin internet

- Ver cambios en el ranking en tiempo real
- Crear o unirse a grupos
- Recibir notificaciones sociales (push)
- Sincronizar los datos de uso con el backend

---

## 9. Cómo llega una notificación social al celular

Paso a paso lo que pasa cuando "te pasan en el ranking":

```
1. La app de Juan manda sus minutos de uso al servidor
   (Juan usó 45 min de TikTok hoy)

2. El servidor (API Java) recalcula el ranking del grupo
   → Juan sube al 1er puesto, vos bajás al 2do

3. El servidor actualiza el ranking en Firestore
   → Tu app lo ve automáticamente (sin hacer nada)

4. El servidor detecta que Juan te superó
   → Pone un mensaje en la cola de RabbitMQ:
      "Avisarle a [tu token de celular] que lo pasaron en el ranking"

5. El Módulo de Notificaciones (Node.js) lee ese mensaje de la cola

6. Node.js le manda el mensaje a Firebase (FCM):
   "Mandá esta notificación push al celular con este token"

7. Firebase FCM hace llegar la notificación a tu celular

8. Tu celular muestra: "Te pasaron en el ranking 📉"
   (el ranking ya estaba actualizado desde el paso 3)
```

---

## 10. Stack tecnológico — resumen de todo lo que usamos

| ¿Para qué? | ¿Qué usamos? | ¿Quién lo desarrolla? |
|---|---|---|
| La app del celular | Java nativo (Android Studio) | Nosotros |
| Guardar datos en el celular | Room (biblioteca oficial de Android) | Nosotros |
| Login y registro de usuarios | Firebase Authentication | Google (ya existe) |
| Ranking en tiempo real | Firebase Firestore | Google (ya existe) |
| Notificaciones push | Firebase Cloud Messaging (FCM) | Google (ya existe) |
| Lógica de competencia (grupos, ranking) | Java con Spring Boot (API REST) | Nosotros |
| Cola de mensajes para notificaciones | RabbitMQ | Nosotros (configuramos) |
| Enviar las notificaciones push | firebase-admin SDK para Java (desde Spring Boot) | Nosotros |
| Estadísticas para el admin | Python (pandas, FastAPI) | Nosotros |
| Base de datos de estadísticas | PostgreSQL | Nosotros |
| Panel web del admin | React | Nosotros |
| Servidor donde corre el backend | Railway (plataforma en la nube) | Nosotros (configuramos) |

---

## Preguntas frecuentes del equipo

**¿Android Studio es un lenguaje de programación?**
No. Android Studio es el programa donde escribimos el código (el IDE, como VS Code
pero para Android). El lenguaje que usamos dentro de Android Studio es **Java**.

**¿Por qué la app del celular y el backend usan el mismo lenguaje (Java)?**
Porque así el equipo no tiene que cambiar de forma de pensar entre una parte y otra.
Los patrones de código son los mismos, los errores se entienden igual, y si alguien
aprende algo en la app, le sirve para el backend también.

**¿Firebase es gratis?**
Tiene un plan gratuito (Spark) que cubre sobradamente un TP con pocos usuarios
de prueba. Para nuestro proyecto no vamos a pagar nada.

**¿Qué pasa si un integrante no sabe Java?**
Es normal, todos van a aprender durante el proyecto. La recomendación es arrancar
con el plan de trabajo (archivo `plan-de-trabajo.txt`) que tiene el paso a paso
de qué hace cada área y en qué orden.

---

*Documento generado: 6 de agosto de 2026 — App Anti-Procrastinación · Instituto Politécnico Modelo*
