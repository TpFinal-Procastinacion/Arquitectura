# Diagrama de Arquitectura — App Anti-Procrastinación

> **Cómo leer este diagrama:**
> Los números **①②③...** son los flujos de datos en orden.
> El código de colores indica quién desarrolla qué:
> 🔵 **Azul** = nosotros (la app del celular) · 🟠 **Naranja** = Google (Firebase, no lo programamos) · 🟣 **Violeta** = nosotros (el servidor) · 🟢 **Verde** = nosotros (panel interno)

---

```mermaid
flowchart LR

  %% ══════════════════════════════════════════════════
  %%  BLOQUE AZUL — APP ANDROID
  %% ══════════════════════════════════════════════════
  subgraph PHONE["📱  APP ANDROID · Java nativo · API 26+"]

    subgraph LAUNCHER["🏠  Lo que ve y usa el usuario — Launcher"]
      LAU["🏠 Launcher"]
      CAL["📅 Calendario & Tareas"]
      COMP["🏆 Ranking & Grupos"]
      CFG["⚙️ Config & Permisos"]
      NOTIF["🔔 Notificaciones"]
    end

    subgraph MOTOR["🔒  Motor de Bloqueo · siempre activo en segundo plano"]
      USS["📊 UsageStatsManager"]
      OVL["🪟 Overlays Niv 1 → Niv 2 → Niv 3"]
      USS ==>|"límite alcanzado"| OVL
    end

    ROOM[("💾 Room DB")]

    LAUNCHER ==> ROOM
    MOTOR ==> ROOM
  end

  %% ══════════════════════════════════════════════════
  %%  BLOQUE NARANJA — FIREBASE
  %% ══════════════════════════════════════════════════
  subgraph FB["🔥  FIREBASE · Servicios de Google · no lo programamos"]
    AUTH["🔑 Authentication"]
    STORE[("📊 Firestore")]
    FCM["📤 FCM"]
  end

  %% ══════════════════════════════════════════════════
  %%  BLOQUE VIOLETA — BACKEND PROPIO
  %% ══════════════════════════════════════════════════
  subgraph BACK["☁️  BACKEND PROPIO · Railway · Java / Spring Boot"]
    API["🔧 API REST"]
    MQ["📬 RabbitMQ"]
    NOTB["📡 Módulo Notificaciones"]
    API ==>|"deja mensaje"| MQ
    MQ ==>|"lee y procesa"| NOTB
  end

  %% ══════════════════════════════════════════════════
  %%  BLOQUE VERDE — PANEL ADMIN
  %% ══════════════════════════════════════════════════
  subgraph ADMIN["🖥️  PANEL ADMIN · solo administradores · el usuario no lo ve"]
    DT["🐍 Data Transformer"]
    PG[("🗄️ PostgreSQL")]
    REP["📈 Reportes · FastAPI"]
    PANEL["🌐 Panel Web · React"]
    DT ==> PG ==> REP ==> PANEL
  end

  %% ══════════════════════════════════════════════════
  %%  ANOTACIONES FLOTANTES
  %% ══════════════════════════════════════════════════
  N_LAU(["Reemplaza la pantalla de inicio del celular<br/>El usuario elige si lo usa como home"])
  N_USS(["ForegroundService: Android no puede cerrarlo<br/>Mide el tiempo con UsageStatsManager"])
  N_OVL(["Niv 1: icono crece, espera 10 seg<br/>Niv 2: escribi el nombre de la tarea<br/>Niv 3: bloqueado hasta las 00:00"])
  N_ROOM(["tasks · focus_sessions · app_usage<br/>config · ranking_cache<br/>Funciona SIN internet"])
  N_AUTH(["Login y registro de usuarios<br/>Emite Token JWT, no guardamos contrasenas"])
  N_STORE(["Todos los celulares del grupo ven<br/>el cambio automaticamente sin recargar"])
  N_FCM(["Entrega el push al celular correcto<br/>Funciona aunque la app este cerrada"])
  N_API(["Crea grupos, calcula ranking, valida tokens<br/>Corre en Railway 24/7"])
  N_MQ(["Si el modulo de notif se cae,<br/>los mensajes esperan aqui y no se pierden"])
  N_NOTB(["Usa firebase-admin SDK para Java<br/>Le dice a FCM a quien mandarle que"])
  N_DT(["Corre 1 vez por noche, no interfiere<br/>con el sistema en tiempo real"])
  N_PG(["Mejor que MySQL para<br/>consultas analiticas complejas"])

  LAU -.- N_LAU
  USS -.- N_USS
  OVL -.- N_OVL
  ROOM -.- N_ROOM
  AUTH -.- N_AUTH
  STORE -.- N_STORE
  FCM -.- N_FCM
  API -.- N_API
  MQ -.- N_MQ
  NOTB -.- N_NOTB
  DT -.- N_DT
  PG -.- N_PG

  %% ══════════════════════════════════════════════════
  %%  FLUJOS PRINCIPALES — flechas gruesas y numeradas
  %% ══════════════════════════════════════════════════

  LAU ==>|"① Login / registro"| AUTH
  AUTH -.->|"Token JWT"| LAU

  COMP ==>|"② Suscripcion tiempo real"| STORE

  MOTOR ==>|"③ Datos de uso"| API
  API -.->|"valida token"| AUTH

  API ==>|"④ Actualiza ranking"| STORE

  NOTB ==>|"⑤ Dispara push"| FCM
  FCM ==>|"⑥ Entrega al celular"| NOTIF

  STORE ==>|"⑦ Datos nocturnos"| DT

  %% ══════════════════════════════════════════════════
  %%  ESTILOS
  %% ══════════════════════════════════════════════════
  classDef phoneStyle fill:#dbeafe,stroke:#1e40af,stroke-width:4px
  classDef launchStyle fill:#bfdbfe,stroke:#2563eb,stroke-width:2px
  classDef motorStyle fill:#bfdbfe,stroke:#2563eb,stroke-width:2px,stroke-dasharray:6
  classDef fbStyle fill:#fef3c7,stroke:#b45309,stroke-width:4px
  classDef backStyle fill:#ede9fe,stroke:#6d28d9,stroke-width:4px
  classDef adminStyle fill:#d1fae5,stroke:#047857,stroke-width:4px
  classDef dbStyle fill:#f0fdf4,stroke:#15803d,stroke-width:2px
  classDef noteStyle fill:#fffde7,stroke:#fbbf24,stroke-width:1px

  class PHONE phoneStyle
  class LAUNCHER launchStyle
  class MOTOR motorStyle
  class FB fbStyle
  class BACK backStyle
  class ADMIN adminStyle
  class ROOM,STORE,PG dbStyle
  class N_LAU,N_USS,N_OVL,N_ROOM,N_AUTH,N_STORE,N_FCM,N_API,N_MQ,N_NOTB,N_DT,N_PG noteStyle
```

---

## 📋 Guía de Presentación — qué decir en cada bloque

### 📱 Bloque Azul — La APP (celular)

> *"Todo lo que está en azul corre directamente en el teléfono del usuario. Lo desarrollamos nosotros en Java con Android Studio."*

| Módulo | Qué decir si te preguntan |
|---|---|
| **Motor de Bloqueo** | Es el núcleo del proyecto. Corre como `ForegroundService`, que es un tipo especial de proceso que Android no puede matar. Mide el tiempo de uso con `UsageStatsManager` y muestra overlays encima de otras apps con `SYSTEM_ALERT_WINDOW`. La escalación es automática: Nivel 1 → 2 → 3. |
| **Launcher** | Reemplaza la pantalla de inicio del teléfono. Android lo permite con una línea en el `AndroidManifest.xml`. El usuario elige si lo usa como home o no. |
| **Calendario & Tareas** | El usuario carga sus tareas manualmente. La app también puede leer el Google Calendar que ya tiene el celular, sin que el usuario tenga que cargar todo de nuevo. |
| **Config & Permisos** | La app necesita permisos muy poderosos (saber qué app está abierta, poner cosas encima de otras apps). Esos permisos no se pueden pedir con un diálogo normal — el usuario tiene que ir a Ajustes manualmente. La app lo guía paso a paso. |
| **Ranking & Grupos** | Se conecta directamente a Firestore. Cuando el servidor actualiza el ranking o un usuario completa un desafío, este módulo lo ve al instante sin hacer nada. Los **desafíos son predefinidos por la app** — el grupo los activa desde un catálogo fijo, no los crea manualmente. Completarlos otorga puntos que se acumulan en el perfil del usuario dentro del grupo. |
| **Room DB** | Base de datos local del celular. Guarda todo para que la app funcione sin internet: tareas, sesiones de foco, el último ranking descargado, la configuración. |

---

### 🔥 Bloque Naranja — Firebase (Google)

> *"Firebase es como contratar un servicio. Google ya resolvió el login seguro, la base de datos en tiempo real y la entrega de notificaciones. Nosotros lo usamos, no lo programamos."*

| Servicio | Qué decir si te preguntan |
|---|---|
| **Authentication** | Maneja todo el login y registro. Cuando un usuario se loguea, Firebase le da un Token JWT — es como un ticket firmado por Google que prueba quién es. Nuestro backend lo verifica sin guardar contraseñas. |
| **Firestore** | Guarda el ranking del grupo. La clave es la suscripción en tiempo real: cuando el backend escribe el ranking nuevo, **todos los celulares del grupo que están suscritos lo ven automáticamente**, sin recargar ni preguntar. |
| **FCM (Cloud Messaging)** | Es el cartero de las notificaciones push. Nuestro servidor le dice "mandá este mensaje a este celular", y FCM lo entrega — incluso si la app está cerrada. |

---

### ☁️ Bloque Violeta — Backend Propio (Railway)

> *"Este es el servidor que desarrollamos nosotros en Java con Spring Boot. Corre en Railway, que es una plataforma en la nube — conectamos nuestro GitHub y Railway lo ejecuta las 24 horas automáticamente."*

| Componente | Qué decir si te preguntan |
|---|---|
| **API REST** | Recibe los datos de los celulares (cuántos minutos usó cada uno), calcula quién ganó la competencia, crea grupos, valida desafíos. Cada request que llega incluye el Token JWT del usuario para saber quién es. |
| **RabbitMQ** | Cola de mensajes. Cuando el servidor detecta que "Juan superó a Pedro en el ranking", en vez de enviar la notificación directamente, deja un mensaje en la cola. Si el módulo de notificaciones se cae en ese momento, el mensaje **espera en la cola y no se pierde**. |
| **Módulo de Notificaciones** | Lee los mensajes de RabbitMQ y los convierte en notificaciones push usando el `firebase-admin` SDK para Java. Le dice a FCM exactamente a qué celular mandar qué mensaje. |

---

### 🖥️ Bloque Verde — Panel Admin

> *"El panel admin es solo para nosotros como administradores de la plataforma. El usuario final nunca lo ve. Sirve para ver estadísticas globales: qué grupos son más activos, cuánto tiempo promedio se usan las redes, etc."*

| Componente | Qué decir si te preguntan |
|---|---|
| **Data Transformer** | Un script Python que corre automáticamente una vez por noche. Toma los datos de Firestore y los procesa para que sean fáciles de analizar. No interfiere con el sistema en tiempo real. |
| **PostgreSQL** | Base de datos de estadísticas ya procesadas. Usamos PostgreSQL (y no MySQL) porque tiene mejor soporte para consultas analíticas complejas y se integra muy bien con Python/pandas. |
| **Generador de Reportes** | Una API en Python que el panel web consulta para pedir reportes: "dame el promedio de uso de la última semana", "qué app se usa más", etc. |
| **Panel Web (React)** | La interfaz donde el administrador ve los gráficos y tablas. Solo accesible internamente. |

---

## 🔢 Los 7 flujos — qué decir de cada uno

| Flujo | Título | Explicación para presentar |
|---|---|---|
| **①** | Login | El usuario se registra con email y contraseña. Firebase verifica y devuelve un Token JWT. Desde ese momento, cada vez que la app manda algo al servidor, incluye ese token para probar identidad. |
| **②** | Ranking en tiempo real | La app se suscribe a Firestore una vez. Cuando el backend actualiza el ranking (flujo ④), Firestore avisa a todos los celulares del grupo automáticamente. No hay que recargar ni preguntar "¿cambió algo?". |
| **③** | Datos de uso al servidor | La app manda cuántos minutos usó el usuario en cada red social hoy. El backend valida el token, registra los datos, recalcula el ranking y verifica si el usuario completó algún desafío activo — si es así, suma los puntos correspondientes. |
| **④** | Backend actualiza Firestore | Después de recalcular, el backend escribe el ranking nuevo en Firestore. Eso dispara automáticamente el flujo ② en todos los celulares del grupo. |
| **⑤** | Dispara notif push | El servidor detecta que algo importante pasó (Juan superó a Pedro). Deja un mensaje en RabbitMQ. El Módulo de Notificaciones lo lee y le ordena a FCM que entregue la notificación. |
| **⑥** | Entrega push al celular | FCM entrega la notificación al celular de Pedro. Llega aunque la app esté cerrada. Pedro ve: "Te pasaron en el ranking". |
| **⑦** | Analytics nocturno | Una vez por noche, el Data Transformer lee los datos acumulados en Firestore y los procesa para el panel admin. No afecta al sistema principal. |

---

## ❓ Preguntas que puede hacer el profesor — y qué responder

**¿Por qué Java nativo y no Flutter?**
> Flutter permite hacer apps para Android e iOS con un solo código. Pero la app es solo Android, así que no hay ventaja. Además, el motor de bloqueo necesita APIs de muy bajo nivel de Android (UsageStatsManager, SYSTEM_ALERT_WINDOW) que en Flutter igual habría que escribirlas en Java. Terminás escribiendo Java de todas formas, pero con una capa extra de complejidad innecesaria.

**¿Por qué Firestore para el ranking y no su propia base de datos?**
> Para que el ranking se actualice en tiempo real en todos los celulares sin que tengan que recargar, necesitaríamos WebSockets, que son complejos de implementar. Firestore ya tiene esa funcionalidad incorporada y gratis para nuestro volumen.

**¿Por qué RabbitMQ y no algo más simple?**
> Con Redis Pub/Sub (la alternativa simple), si el módulo de notificaciones se cae en el momento en que el servidor intenta mandar algo, el mensaje se pierde. Con RabbitMQ, el mensaje queda guardado en la cola hasta que el módulo se recupere.

**¿El celular funciona sin internet?**
> Sí para todo lo personal: tareas, sesiones de foco, el motor de bloqueo, estadísticas del día. Sin internet, el ranking muestra los últimos datos guardados con un aviso: "Sin conexión — datos del [fecha y hora del último sync]".

**¿Qué es Railway?**
> Una plataforma en la nube donde se despliega el backend. Conectamos nuestro repositorio de GitHub y Railway corre el servidor Java automáticamente las 24 horas. Tiene plan gratuito suficiente para el TP. No necesitamos tener ninguna PC encendida.

**¿Por qué el pase de emergencia se valida en el servidor?**
> Porque si el contador de "ya usé el pase esta semana" viviera solo en el celular, cualquier usuario podría borrar los datos de la app o reinstalarla y tener pases infinitos. Al validarlo en el servidor, no se puede hacer trampa.

**¿Por qué API 26 como mínimo?**
> Porque desde Android 8 (API 26), los servicios en segundo plano que no sean ForegroundService pueden ser matados por el sistema para ahorrar batería. El motor de bloqueo necesita ser un ForegroundService para garantizar que siga corriendo. API 26 cubre el ~99% de los dispositivos activos hoy.

**¿Cómo funcionan los desafíos?**
> Los desafíos son tareas predefinidas por la app (ej: "No uses TikTok por 3 días"). El grupo los activa desde un catálogo fijo — ningún usuario los crea. Tienen una fecha de vencimiento y un premio en puntos. El backend verifica automáticamente si la condición se cumplió (cruzando los datos de uso) y suma los puntos al perfil del usuario en Firestore. Los puntos se muestran junto al ranking del grupo.
