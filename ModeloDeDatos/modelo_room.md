# Modelo de Datos — Room (Base de datos local del celular)

> **Última actualización:** 6 de agosto de 2026
> **Base de datos:** Room (SQLite con wrapper oficial de Android/Java)
> **¿Dónde vive?** Dentro del celular del usuario — no sale del dispositivo (salvo `app_usage`, que se sincroniza al backend)

---

## Contexto — ¿por qué existe esta base de datos?

La app tiene que funcionar **sin internet** para todo lo personal.
Room es la librería oficial de Android para manejar una base de datos SQLite local.
Guarda todo lo que el usuario necesita aunque no tenga conexión.

```
Celular del usuario
  └── Room DB (SQLite)
        ├── tasks              → tareas personales
        ├── focus_sessions     → historial de sesiones de foco
        ├── app_usage          → tiempo de uso por app por día
        ├── config             → todos los ajustes de la app
        ├── permissions_state  → estado de los permisos de Android
        ├── ranking_cache      → último ranking del grupo descargado
        └── challenges_cache   → desafíos activos del grupo
```

> **Importante:** Room NO reemplaza a Firestore ni a PostgreSQL.
> Cada base tiene su propósito:
> - **Room** → datos personales y caché offline (en el celular)
> - **Firestore** → datos sociales en tiempo real (ranking, grupos, desafíos)
> - **PostgreSQL** → analytics procesados para el panel admin

---

## Tablas

### 1. `tasks` — Tareas del usuario

Guarda todas las tareas que el usuario cargó manualmente en la app.
Es completamente privada — nunca se sube al servidor.

```sql
CREATE TABLE tasks (
    id              INTEGER         PRIMARY KEY AUTOINCREMENT,
    title           TEXT            NOT NULL,               -- nombre de la tarea
    subject         TEXT,                                   -- materia o categoría (opcional)
    due_date        INTEGER         NOT NULL,               -- fecha límite (timestamp Unix en ms)
    estimated_min   INTEGER,                                -- tiempo estimado en minutos (opcional)
    is_completed    INTEGER         NOT NULL DEFAULT 0,     -- 0 = pendiente, 1 = completada
    completed_at    INTEGER,                                -- timestamp de cuándo la completó (null si no)
    source          TEXT            NOT NULL DEFAULT 'manual', -- "manual" | "google_calendar"
    calendar_event_id TEXT,                                 -- ID del evento de Google Calendar si source = "google_calendar"
    created_at      INTEGER         NOT NULL,               -- timestamp de creación
    updated_at      INTEGER         NOT NULL                -- timestamp de última modificación
);

CREATE INDEX idx_tasks_due_date    ON tasks(due_date);
CREATE INDEX idx_tasks_completed   ON tasks(is_completed);
```

> **¿Qué es `source`?**
> La app puede leer eventos del Google Calendar del celular y mostrarlos como tareas
> sin que el usuario los cargue de nuevo. Si la tarea vino de ahí, `source = "google_calendar"`
> y se guarda el `calendar_event_id` para no duplicar si el calendario se sincroniza de nuevo.

> **¿Por qué los timestamps son `INTEGER`?**
> Room sobre SQLite no tiene tipo `DATETIME` nativo. La convención en Android es guardar
> timestamps como milisegundos desde epoch (Unix time en ms) en un campo `INTEGER`.
> Room los convierte a/desde `java.util.Date` o `java.time.LocalDateTime` con un `TypeConverter`.

---

### 2. `focus_sessions` — Sesiones de foco

Registra cada vez que el usuario inició una sesión de trabajo/estudio con el temporizador.
Las sesiones de foco "ganan" tiempo extra para usar las redes sociales después.

```sql
CREATE TABLE focus_sessions (
    id              INTEGER         PRIMARY KEY AUTOINCREMENT,
    task_id         INTEGER,                                -- tarea asociada (puede ser null si es foco libre)
    started_at      INTEGER         NOT NULL,               -- timestamp de inicio
    ended_at        INTEGER,                                -- timestamp de fin (null si está en curso)
    planned_min     INTEGER         NOT NULL,               -- duración planeada en minutos
    actual_min      INTEGER,                                -- duración real (null si no terminó)
    was_completed   INTEGER         NOT NULL DEFAULT 0,     -- 0 = interrumpida, 1 = completada
    bonus_min_earned INTEGER        NOT NULL DEFAULT 0,     -- minutos extra de redes ganados por esta sesión
    created_at      INTEGER         NOT NULL,

    FOREIGN KEY (task_id) REFERENCES tasks(id) ON DELETE SET NULL
);

CREATE INDEX idx_fs_task_id    ON focus_sessions(task_id);
CREATE INDEX idx_fs_started_at ON focus_sessions(started_at);
```

> **¿Cómo se calcula `bonus_min_earned`?**
> Depende del ratio configurado en `config` (campo `focus_to_bonus_ratio`).
> Si el ratio es 2:1, una sesión de 30 minutos completada gana 15 minutos de red.
> El Motor de Bloqueo descuenta esos minutos del límite diario restante.

> **`task_id` puede ser NULL:** el usuario puede iniciar un foco libre sin asociarlo a ninguna tarea.

---

### 3. `app_usage` — Tiempo de uso por app por día

Registra cuántos minutos pasó el usuario en cada app monitoreada cada día.
El Motor de Bloqueo escribe acá en tiempo real. Una vez por día, la app sincroniza
estos datos con el backend (que luego los procesa para PostgreSQL).

```sql
CREATE TABLE app_usage (
    id              INTEGER         PRIMARY KEY AUTOINCREMENT,
    usage_date      TEXT            NOT NULL,               -- fecha en formato "YYYY-MM-DD"
    package_name    TEXT            NOT NULL,               -- ej: "com.instagram.android"
    app_label       TEXT,                                   -- nombre legible: "Instagram"
    minutes_used    INTEGER         NOT NULL DEFAULT 0,     -- minutos acumulados ese día
    over_limit      INTEGER         NOT NULL DEFAULT 0,     -- 0 = dentro del límite, 1 = superó
    limit_min       INTEGER,                                -- límite configurado ese día (para historial)
    bonus_min_used  INTEGER         NOT NULL DEFAULT 0,     -- de los minutes_used, cuántos fueron con bonus
    synced_at       INTEGER,                                -- cuándo se subió al backend (null = pendiente)

    UNIQUE (usage_date, package_name)                       -- un registro por día por app
);

CREATE INDEX idx_au_date         ON app_usage(usage_date);
CREATE INDEX idx_au_package      ON app_usage(package_name);
CREATE INDEX idx_au_synced       ON app_usage(synced_at);
```

> **`synced_at` = null** significa que ese registro todavía no se subió al backend.
> Cuando la app recupera conexión, sube todos los registros pendientes en lote y
> actualiza `synced_at` con el timestamp de sincronización.

> **¿Por qué `usage_date` es `TEXT` y no `INTEGER`?**
> Para este campo puntual, guardar el string `"2026-08-06"` es más legible y evita
> errores de conversión de zona horaria. Las consultas de rango funcionan igual
> porque el formato ISO 8601 ordena lexicográficamente igual que por fecha.

---

### 4. `config` — Configuración y preferencias

Guarda todos los ajustes de la app como pares clave-valor.
Usar una tabla clave-valor en vez de columnas fijas permite agregar nuevas
configuraciones sin migrar el esquema.

```sql
CREATE TABLE config (
    key             TEXT            PRIMARY KEY,    -- nombre del ajuste
    value           TEXT            NOT NULL,       -- valor serializado como string
    updated_at      INTEGER         NOT NULL        -- timestamp de última modificación
);
```

**Claves que usa la app:**

| `key` | Tipo del valor | Descripción | Ejemplo |
|---|---|---|---|
| `focus_to_bonus_ratio` | float | Minutos de foco necesarios por cada minuto de bonus de red | `"2.0"` |
| `strict_mode_level` | int (1/2/3) | Nivel de bloqueo actualmente activo | `"1"` |
| `notification_summary_hour` | int (0–23) | Hora del resumen diario de uso | `"21"` |
| `notification_task_reminder_min` | int | Minutos antes del vencimiento para avisar | `"120"` |
| `onboarding_completed` | bool (0/1) | Si el usuario ya pasó el tutorial inicial | `"1"` |
| `last_usage_sync_at` | int (timestamp) | Última sincronización de `app_usage` al backend | `"1754521200000"` |
| `emergency_pass_used_week` | int (timestamp) | Inicio de la semana en que se usó el pase de emergencia | `"1754089200000"` |

> **¿Por qué no una columna por ajuste?**
> Porque cada vez que se agrega una preferencia nueva, habría que hacer una migración
> de base de datos (agregar la columna). Con clave-valor, se insertan nuevas claves sin tocar el esquema.

---

### 5. `permissions_state` — Estado de los permisos de Android

La app necesita permisos especiales que el usuario tiene que activar manualmente en Ajustes.
Esta tabla guarda si ya están concedidos para no pedirlos de nuevo en cada arranque.

```sql
CREATE TABLE permissions_state (
    permission_name TEXT            PRIMARY KEY,    -- identificador del permiso
    is_granted      INTEGER         NOT NULL DEFAULT 0, -- 0 = no concedido, 1 = concedido
    last_checked_at INTEGER         NOT NULL        -- última vez que la app verificó el estado
);
```

**Permisos que rastrea la app:**

| `permission_name` | ¿Para qué sirve? | ¿Cómo se activa? |
|---|---|---|
| `USAGE_STATS` | Detectar qué app está abierta en primer plano (`UsageStatsManager`) | Ajustes → Acceso a datos de uso |
| `SYSTEM_ALERT_WINDOW` | Mostrar overlays encima de otras apps (`WindowManager`) | Ajustes → Mostrar sobre otras apps |
| `FOREGROUND_SERVICE` | Mantener el Motor de Bloqueo activo en segundo plano | Se concede automáticamente al instalar |
| `RECEIVE_NOTIFICATIONS` | Recibir notificaciones push (Android 13+, API 33+) | Diálogo normal del sistema |
| `READ_CALENDAR` | Leer eventos del Google Calendar del celular | Diálogo normal del sistema |

> **¿Por qué guardamos esto en Room si Android ya sabe el estado?**
> Para saber cuándo fue la última verificación y no consultar el sistema en cada render.
> Al abrir la app, se compara `last_checked_at`: si pasaron más de X minutos, se reverifica.

---

### 6. `ranking_cache` — Caché del ranking del grupo

Guarda el último ranking descargado de Firestore para mostrarlo sin internet.
Cuando no hay conexión, la app muestra estos datos con el aviso:
*"⚠ Sin conexión — mostrando datos del [fecha y hora del último sync]"*

```sql
CREATE TABLE ranking_cache (
    id              INTEGER         PRIMARY KEY AUTOINCREMENT,
    group_id        TEXT            NOT NULL,       -- ID del grupo en Firestore
    group_name      TEXT            NOT NULL,       -- nombre del grupo (copia local)
    user_id         TEXT            NOT NULL,       -- ID del integrante
    display_name    TEXT            NOT NULL,       -- nombre visible
    total_minutes   INTEGER         NOT NULL,       -- minutos acumulados en el desafío actual
    rank            INTEGER         NOT NULL,       -- posición (1 = menos uso)
    streak_days     INTEGER         NOT NULL DEFAULT 0,
    synced_at       INTEGER         NOT NULL,       -- timestamp de cuándo se descargó este dato

    UNIQUE (group_id, user_id)                      -- un registro por integrante por grupo
);

CREATE INDEX idx_rc_group_id ON ranking_cache(group_id);
```

> **¿Cuándo se actualiza esta tabla?**
> Cada vez que la app recibe una actualización de Firestore,
> reemplaza todos los registros del grupo con los datos nuevos y actualiza `synced_at`.

---

### 7. `challenges_cache` — Caché de desafíos activos

Guarda el desafío activo del grupo para mostrarlo sin internet.
Los desafíos son **predefinidos por la app** (catálogo fijo) y el grupo los activa.
Completar uno suma puntos al perfil del usuario en Firestore.

```sql
CREATE TABLE challenges_cache (
    id              INTEGER         PRIMARY KEY AUTOINCREMENT,
    challenge_id    TEXT            NOT NULL,       -- ID del desafío en Firestore
    group_id        TEXT            NOT NULL,       -- grupo al que pertenece
    title           TEXT            NOT NULL,       -- "No uses TikTok por 3 días"
    description     TEXT,                           -- descripción detallada
    points_reward   INTEGER         NOT NULL,       -- puntos que vale completarlo
    start_date      INTEGER         NOT NULL,       -- timestamp de inicio
    end_date        INTEGER         NOT NULL,       -- timestamp de vencimiento
    status          TEXT            NOT NULL,       -- "active" | "finished"
    strict_mode     INTEGER         NOT NULL DEFAULT 0, -- 1 si el desafío exige Nivel 3 a todos
    daily_limit_min INTEGER,                        -- límite de minutos por día del desafío
    synced_at       INTEGER         NOT NULL,       -- cuándo se descargó de Firestore

    UNIQUE (challenge_id, group_id)
);

CREATE INDEX idx_cc_group_id ON challenges_cache(group_id);
CREATE INDEX idx_cc_status   ON challenges_cache(status);
```

> **¿Por qué hay una caché de desafíos si Firestore ya los tiene?**
> Para que el Motor de Bloqueo pueda verificar localmente si hay un desafío activo
> con modo estricto obligatorio, sin depender de internet. Si `strict_mode = 1` y
> hay conexión perdida, el Nivel 3 igual se aplica.

---

## Resumen visual

```
Room DB (celular)
  ├── tasks                → tareas personales del usuario
  │     └── ← focus_sessions (task_id FK)
  ├── focus_sessions       → historial de sesiones de foco
  ├── app_usage            → tiempo por app por día · se sincroniza al backend
  ├── config               → todos los ajustes (clave-valor)
  ├── permissions_state    → estado de los 5 permisos especiales
  ├── ranking_cache        → último ranking de Firestore · se muestra offline
  └── challenges_cache     → desafíos activos · el Motor los lee sin internet
```

---

## ¿Qué datos NO van en Room?

| Dato | Dónde vive | Por qué |
|---|---|---|
| Ranking en tiempo real | Firestore | Necesita actualizarse en todos los celulares al instante |
| Grupos y miembros | Firestore | Datos sociales compartidos |
| Contraseñas / sesión de login | Firebase Auth | No los manejamos nosotros |
| Estadísticas globales de la plataforma | PostgreSQL | Consultas analíticas, no caben en el celular |
| `fcmToken` del celular | Firestore `/users` | Lo necesita el backend para enviar push, no la app local |

---

## Nota sobre migraciones

Room requiere incrementar el número de versión (`version` en `@Database`) cada vez que
se modifica el esquema. Si se agrega una columna o tabla nueva sin migración, Room
**borra y recrea** la base de datos, perdiendo todos los datos del usuario.

Para el TP se usa la estrategia `fallbackToDestructiveMigration()` durante desarrollo
(acepta que se borre todo mientras se itera el esquema). En producción real habría
que escribir migraciones explícitas.

---

*Documento creado: 6 de agosto de 2026 — App Anti-Procrastinación · Instituto Politécnico Modelo*
