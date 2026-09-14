3# Modelo de Datos — Analytics (PostgreSQL)

> **Última actualización:** 6 de agosto de 2026
> **Base de datos:** PostgreSQL (Relacional)
> **¿Quién la consulta?** El módulo de Reportes (FastAPI) → Panel Admin (React).

---

## Contexto — ¿de dónde vienen los datos?

```
Firestore (grupos, rankings, desafíos)  ─┐
                                          ├──→ Data Transformer (Python) ──→ PostgreSQL
Backend / Room sync (uso de apps)       ─┘
```

Los datos **NO** se escriben en tiempo real. Se procesan una vez por noche.
PostgreSQL no reemplaza a Firestore — son dos bases con propósitos distintos.

---

## Tablas

### 1. `dim_users` — Perfil demográfico del usuario

Contiene los datos personales y de registro de cada usuario.
Se sincroniza desde Firestore (`/users/{userId}`) y datos que el usuario completa
opcionalmente al registrarse.

```sql
CREATE TABLE dim_users (
    user_id         VARCHAR(128)    PRIMARY KEY,  -- mismo ID que Firebase Auth / Firestore
    display_name    VARCHAR(100)    NOT NULL,
    email           VARCHAR(255)    NOT NULL,
    gender          VARCHAR(20),                  -- "male" | "female" | "other" | NULL si no completó
    age             SMALLINT,                     -- calculado desde fecha de nacimiento, o NULL
    country         VARCHAR(80),                  -- país de origen declarado al registrarse
    first_login_at  TIMESTAMPTZ     NOT NULL,     -- cuándo se registró por primera vez
    last_login_at   TIMESTAMPTZ,                  -- última vez que abrió la app
    last_device     VARCHAR(150),                 -- modelo del dispositivo en el último login
                                                  -- ej: "Samsung Galaxy A54", "Motorola G84"
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);
```

> **Nota sobre `gender` y `age`:** son campos opcionales. El usuario puede no completarlos.
> El Data Transformer los deja en `NULL` si no están disponibles — nunca inventa datos.

> **¿Cómo sabemos el `last_device`?** La app Android lo reporta al hacer login usando
> `android.os.Build.MODEL` y `android.os.Build.MANUFACTURER`. El backend lo guarda.

---

### 2. `fact_user_groups` — Pertenencia a grupos (competencia)

Registra a qué grupos pertenece cada usuario y cuándo se unió/salió.
Permite saber la cantidad de grupos activos por usuario en cualquier momento.

```sql
CREATE TABLE fact_user_groups (
    id              SERIAL          PRIMARY KEY,
    user_id         VARCHAR(128)    NOT NULL REFERENCES dim_users(user_id),
    group_id        VARCHAR(128)    NOT NULL,     -- ID del grupo en Firestore
    group_name      VARCHAR(200),                 -- copia del nombre del grupo
    joined_at       TIMESTAMPTZ     NOT NULL,
    left_at         TIMESTAMPTZ,                  -- NULL si sigue en el grupo
    is_active       BOOLEAN         NOT NULL DEFAULT TRUE
);

-- Índice para consultas frecuentes: "¿cuántos grupos tiene este usuario?"
CREATE INDEX idx_fug_user_id ON fact_user_groups(user_id);
```

> **Consulta típica del panel:**
> ```sql
> SELECT user_id, COUNT(*) AS total_groups
> FROM fact_user_groups
> WHERE is_active = TRUE
> GROUP BY user_id;
> ```

---

### 3. `fact_challenges` — Desafíos completados por usuario

Registra cada desafío en el que participó un usuario y si lo completó o no.
Un desafío es una **tarea extra** propuesta dentro del grupo. Completarla otorga puntos.

```sql
CREATE TABLE fact_challenges (
    id                  SERIAL          PRIMARY KEY,
    user_id             VARCHAR(128)    NOT NULL REFERENCES dim_users(user_id),
    group_id            VARCHAR(128)    NOT NULL,
    challenge_id        VARCHAR(128)    NOT NULL,  -- ID del desafío en Firestore
    title               VARCHAR(255)    NOT NULL,  -- título de la tarea extra
    start_date          DATE            NOT NULL,
    end_date            DATE            NOT NULL,
    status              VARCHAR(20)     NOT NULL,  -- "completed" | "expired" | "active"
    points_reward       SMALLINT        NOT NULL,  -- puntos que valía el desafío
    points_earned       SMALLINT        NOT NULL DEFAULT 0, -- 0 si no lo completó, points_reward si sí
    completed_at        TIMESTAMPTZ,               -- cuándo lo completó. NULL si no completó
    recorded_at         TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_fc_user_id ON fact_challenges(user_id);
CREATE INDEX idx_fc_status  ON fact_challenges(status);
```

> **Consultas típicas del panel:**
> ```sql
> -- Cantidad de desafíos completados y puntos totales por usuario
> SELECT user_id, COUNT(*) AS challenges_completed, SUM(points_earned) AS total_points
> FROM fact_challenges
> WHERE status = 'completed'
> GROUP BY user_id
> ORDER BY total_points DESC;
>
> -- Desafíos con mayor tasa de completitud
> SELECT challenge_id, title,
>        COUNT(*) FILTER (WHERE status = 'completed') AS completions,
>        COUNT(*) AS total_participants,
>        ROUND(COUNT(*) FILTER (WHERE status = 'completed') * 100.0 / COUNT(*), 1) AS completion_rate
> FROM fact_challenges
> GROUP BY challenge_id, title
> ORDER BY completion_rate DESC;
> ```

---

### 4. `fact_app_usage` — Tiempo en pantalla por app, por usuario, por día

Es la tabla más grande. Registra cuántos minutos pasó cada usuario en cada app
cada día. El Data Transformer la alimenta noche a noche.

```sql
CREATE TABLE fact_app_usage (
    id              BIGSERIAL       PRIMARY KEY,
    user_id         VARCHAR(128)    NOT NULL REFERENCES dim_users(user_id),
    usage_date      DATE            NOT NULL,      -- el día al que corresponde el registro
    package_name    VARCHAR(255)    NOT NULL,       -- ej: "com.instagram.android"
    app_label       VARCHAR(100),                  -- nombre legible: "Instagram"
    minutes_used    SMALLINT        NOT NULL,       -- minutos de uso ese día
    over_limit      BOOLEAN         NOT NULL DEFAULT FALSE, -- TRUE si superó el límite ese día
    limit_min       SMALLINT,                      -- cuál era el límite ese día (para contexto)
    recorded_at     TIMESTAMPTZ     NOT NULL DEFAULT NOW(),

    UNIQUE (user_id, usage_date, package_name)     -- un registro por usuario/día/app
);

CREATE INDEX idx_fau_user_date   ON fact_app_usage(user_id, usage_date);
CREATE INDEX idx_fau_package     ON fact_app_usage(package_name);
CREATE INDEX idx_fau_date        ON fact_app_usage(usage_date);
```

> **Consultas típicas del panel:**
> ```sql
> -- Promedio de minutos diarios por app (última semana)
> SELECT package_name, app_label, ROUND(AVG(minutes_used), 1) AS avg_minutes
> FROM fact_app_usage
> WHERE usage_date >= CURRENT_DATE - INTERVAL '7 days'
> GROUP BY package_name, app_label
> ORDER BY avg_minutes DESC;
>
> -- Cuántos usuarios superaron su límite hoy
> SELECT COUNT(DISTINCT user_id) AS users_over_limit
> FROM fact_app_usage
> WHERE usage_date = CURRENT_DATE AND over_limit = TRUE;
> ```

---

## Resumen visual

```
dim_users
  └── fact_user_groups   (1 usuario → N grupos)
  └── fact_challenges    (1 usuario → N desafíos)
  └── fact_app_usage     (1 usuario → N filas por día por app)
```

```
dim_users ──┬──→ fact_user_groups  → ¿a cuántos grupos pertenece?
            ├──→ fact_challenges   → ¿cuántos desafíos completó?
            └──→ fact_app_usage    → ¿cuánto tiempo en pantalla por app?
```

---

## ¿Qué NO va en PostgreSQL?

| Dato | Dónde vive | Por qué |
|---|---|---|
| Ranking en tiempo real | Firestore | Necesita actualizarse al instante |
| Tareas del usuario | Room (celular) | Es privado, no se comparte |
| Sesiones de foco individuales | Room (celular) | No se sincronizan al servidor |
| Contraseñas / tokens de auth | Firebase Auth | No los tocamos nosotros |
| `fcmToken` del celular | Firestore `/users` | Lo usa el backend para push, no analytics |

---

## Notas para el Data Transformer

- Corre **una vez por noche** (cron job, ej: 03:00 AM).
- Hace **upsert** (INSERT ... ON CONFLICT UPDATE) para no duplicar registros si corre dos veces.
- Si Firestore no tiene el dato (ej: el usuario no completó género), inserta `NULL` — nunca inventa.
- El campo `last_device` se obtiene del backend (el celular lo reporta en cada login).
- `app_label` (el nombre legible de la app) se resuelve con un diccionario estático
  de `package_name → nombre` que el equipo mantiene. Si no está en el diccionario, se deja el `package_name`.

---

*Documento creado: 6 de agosto de 2026 — App Anti-Procrastinación · Instituto Politécnico Modelo*
