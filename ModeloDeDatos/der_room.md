# DER — Room / SQLite (Base de datos local del celular)

> **Base de datos:** Room (SQLite)  
> **Última actualización:** 13 de agosto de 2026

---

## Diagrama Entidad-Relación

```mermaid
erDiagram
    tasks {
        INTEGER id PK
        TEXT    title
        TEXT    subject
        INTEGER due_date
        INTEGER estimated_min
        INTEGER is_completed
        INTEGER completed_at
        TEXT    source
        TEXT    calendar_event_id
        INTEGER created_at
        INTEGER updated_at
    }

    focus_sessions {
        INTEGER id PK
        INTEGER task_id FK
        INTEGER started_at
        INTEGER ended_at
        INTEGER planned_min
        INTEGER actual_min
        INTEGER was_completed
        INTEGER bonus_min_earned
        INTEGER created_at
    }

    app_usage {
        INTEGER id PK
        TEXT    usage_date
        TEXT    package_name
        TEXT    app_label
        INTEGER minutes_used
        INTEGER over_limit
        INTEGER limit_min
        INTEGER bonus_min_used
        INTEGER synced_at
    }

    config {
        TEXT    key PK
        TEXT    value
        INTEGER updated_at
    }

    permissions_state {
        TEXT    permission_name PK
        INTEGER is_granted
        INTEGER last_checked_at
    }

    ranking_cache {
        INTEGER id PK
        TEXT    group_id
        TEXT    group_name
        TEXT    user_id
        TEXT    display_name
        INTEGER total_minutes
        INTEGER rank
        INTEGER streak_days
        INTEGER synced_at
    }

    challenges_cache {
        INTEGER id PK
        TEXT    challenge_id
        TEXT    group_id
        TEXT    title
        TEXT    description
        INTEGER points_reward
        INTEGER start_date
        INTEGER end_date
        TEXT    status
        INTEGER strict_mode
        INTEGER daily_limit_min
        INTEGER synced_at
    }

    tasks             ||--o{   focus_sessions      : "asociada a"
    config            ||--o{   focus_sessions      : "ratio bonus"
    config            ||--o{   app_usage           : "límite diario"
    focus_sessions    }o--||   app_usage           : "bonus afecta uso"
    ranking_cache     }o--||   challenges_cache    : "mismo group_id"
    tasks             }o--||   app_usage           : "misma fecha"
    permissions_state ||--o{   app_usage           : "USAGE_STATS habilita"
    permissions_state ||--o{   focus_sessions      : "FOREGROUND_SERVICE habilita"
```

---

## Cardinalidades

| Relación | Tipo | FK real | Descripción |
|---|---|---|---|
| `tasks` → `focus_sessions` | 1 : N (opcional) | ✅ | Una tarea puede tener múltiples sesiones; `task_id` puede ser NULL (foco libre) |
| `config` → `focus_sessions` | lógica | ❌ | `focus_to_bonus_ratio` determina cuántos `bonus_min_earned` genera cada sesión |
| `config` → `app_usage` | lógica | ❌ | `strict_mode_level` y límites configurados se reflejan en `limit_min` de cada registro |
| `focus_sessions` → `app_usage` | lógica | ❌ | Los `bonus_min_earned` acumulados se descuentan del `minutes_used` permitido |
| `ranking_cache` ↔ `challenges_cache` | lógica | ❌ | Comparten `group_id` — representan datos del mismo grupo de Firestore |
| `permissions_state` → `app_usage` | lógica | ❌ | El permiso `USAGE_STATS` es requerido para que el Motor de Bloqueo registre uso de apps |
| `permissions_state` → `focus_sessions` | lógica | ❌ | El permiso `FOREGROUND_SERVICE` es requerido para que el temporizador de foco corra en segundo plano |

---

## Restricciones clave

| Tabla | Restricción |
|---|---|
| `app_usage` | `UNIQUE (usage_date, package_name)` — un registro por día por app |
| `ranking_cache` | `UNIQUE (group_id, user_id)` — un integrante por grupo |
| `challenges_cache` | `UNIQUE (challenge_id, group_id)` |
| `focus_sessions.task_id` | `ON DELETE SET NULL` — si se borra la tarea, la sesión queda sin tarea asociada |
| `config` | Clave-valor — no tiene columnas por ajuste para evitar migraciones de esquema |

---

## Datos que se sincronizan fuera del celular

| Tabla | Sincronización |
|---|---|
| `app_usage` | Se sube al backend una vez por día (`synced_at = NULL` = pendiente) |
| `ranking_cache` | Se descarga desde Firestore cuando hay conexión |
| `challenges_cache` | Se descarga desde Firestore cuando hay conexión |
| `tasks`, `focus_sessions`, `config`, `permissions_state` | Nunca salen del celular |

---

*DER generado a partir de [modelo_room.md](modelo_room.md)*
