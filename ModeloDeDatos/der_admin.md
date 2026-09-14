# DER — Analytics (PostgreSQL)

> **Base de datos:** PostgreSQL  
> **Última actualización:** 13 de agosto de 2026

---

## Diagrama Entidad-Relación

```mermaid
erDiagram
    dim_users {
        VARCHAR_128 user_id PK
        VARCHAR_100 display_name
        VARCHAR_255 email
        VARCHAR_20  gender
        SMALLINT    age
        VARCHAR_80  country
        TIMESTAMPTZ first_login_at
        TIMESTAMPTZ last_login_at
        VARCHAR_150 last_device
        TIMESTAMPTZ created_at
    }

    fact_user_groups {
        SERIAL      id PK
        VARCHAR_128 user_id FK
        VARCHAR_128 group_id
        VARCHAR_200 group_name
        TIMESTAMPTZ joined_at
        TIMESTAMPTZ left_at
        BOOLEAN     is_active
    }

    fact_challenges {
        SERIAL      id PK
        VARCHAR_128 user_id FK
        VARCHAR_128 group_id
        VARCHAR_128 challenge_id
        VARCHAR_255 title
        DATE        start_date
        DATE        end_date
        VARCHAR_20  status
        SMALLINT    points_reward
        SMALLINT    points_earned
        TIMESTAMPTZ completed_at
        TIMESTAMPTZ recorded_at
    }

    fact_app_usage {
        BIGSERIAL   id PK
        VARCHAR_128 user_id FK
        DATE        usage_date
        VARCHAR_255 package_name
        VARCHAR_100 app_label
        SMALLINT    minutes_used
        BOOLEAN     over_limit
        SMALLINT    limit_min
        TIMESTAMPTZ recorded_at
    }

    dim_users ||--o{ fact_user_groups : "pertenece a"
    dim_users ||--o{ fact_challenges  : "participa en"
    dim_users ||--o{ fact_app_usage   : "registra uso de"
```

---

## Cardinalidades

| Relación | Tipo | Descripción |
|---|---|---|
| `dim_users` → `fact_user_groups` | 1 : N | Un usuario puede pertenecer a múltiples grupos |
| `dim_users` → `fact_challenges` | 1 : N | Un usuario puede participar en múltiples desafíos |
| `dim_users` → `fact_app_usage` | 1 : N | Un usuario tiene un registro por app por día |

---

## Restricciones clave

| Tabla | Restricción |
|---|---|
| `fact_app_usage` | `UNIQUE (user_id, usage_date, package_name)` — un registro por usuario/día/app |
| `fact_user_groups` | `left_at = NULL` si el usuario sigue en el grupo |
| `fact_challenges` | `completed_at = NULL` si `status != 'completed'` |
| Todos los FK | Apuntan a `dim_users.user_id` (mismo ID de Firebase Auth) |

---

*DER generado a partir de [modelo_admin.md](modelo_admin.md)*
