# DER — Firestore (NoSQL)

> **Base de datos:** Firebase Firestore  
> **Última actualización:** 16 de agosto de 2026

> **Nota importante:** Firestore es NoSQL — no existen FK ni joins.
> Las relaciones del diagrama son **referencias por ID** que la app resuelve manualmente.
> Las subcolecciones (`members`, `challenges`, `joinRequests`) viven **dentro** del documento del grupo.

---

## Diagrama Entidad-Relación

```mermaid
erDiagram
    users {
        string userId PK
        string displayName
        string email
        string fcmToken
        timestamp createdAt
        string avatarUrl
        array groupIds
        number totalMinutes
        number streakDays
        timestamp lastSync
    }

    groups {
        string groupId PK
        string name
        string createdBy
        string inviteCode
        string inviteLinkToken
        timestamp createdAt
        array appsToTrack
        string activeChallenge
    }

    members {
        string userId    PK
        string groupId   PK
        string displayName
        timestamp joinedAt
        number rank
    }

    challenges {
        string challengeId PK
        string groupId     PK
        timestamp startDate
        timestamp endDate
        string status
        boolean strictMode
        number dailyLimitMin
        string winner
        array finalRanking
    }

    joinRequests {
        string requestId PK
        string groupId   PK
        string userId
        string displayName
        string status
        string source
        timestamp requestedAt
        timestamp resolvedAt
    }

    users        ||--o{   groups        : "creó (createdBy)"
    groups       ||--o{   members       : "subcolección"
    groups       ||--o{   challenges    : "subcolección"
    groups       ||--o{   joinRequests  : "subcolección"
    users        ||--o{   members       : "es integrante"
    users        ||--o{   joinRequests  : "solicitó unirse"
    challenges   }o--o|   users         : "winner"
    groups       }o--o|   challenges    : "activeChallenge"
```

---

## Estructura de rutas (Firestore)

```
/users/{userId}
/groups/{groupId}
/groups/{groupId}/members/{userId}
/groups/{groupId}/challenges/{challengeId}
/groups/{groupId}/joinRequests/{requestId}
```

---

## Relaciones

| Relación | Tipo | Descripción |
|---|---|---|
| `users` → `groups` | 1 : N | Un usuario puede crear múltiples grupos (`createdBy`) |
| `groups` → `members` | 1 : N | Subcolección — cada grupo tiene sus integrantes |
| `groups` → `challenges` | 1 : N | Subcolección — cada grupo tiene su historial de desafíos |
| `groups` → `joinRequests` | 1 : N | Subcolección — cada grupo tiene sus solicitudes de unión |
| `users` → `members` | 1 : N | Un usuario puede ser integrante de múltiples grupos |
| `users` → `joinRequests` | 1 : N | Un usuario puede solicitar unirse a múltiples grupos |
| `challenges` → `users` | N : 0..1 | `winner` referencia al `userId` ganador (null si está activo) |
| `groups` → `challenges` | N : 0..1 | `activeChallenge` referencia al `challengeId` activo (null si no hay) |

---

## Desnormalización intencional

| Campo duplicado | Dónde | Fuente original | Por qué |
|---|---|---|---|
| `displayName` en `members` | `/groups/{g}/members/{u}` | `/users/{u}.displayName` | Evita una segunda lectura al cargar el ranking |
| `displayName` en `joinRequests` | `/groups/{g}/joinRequests/{r}` | `/users/{u}.displayName` | Evita una segunda lectura al mostrar la solicitud al admin |

---

*DER generado a partir de [modelo_firestore.md](modelo_firestore.md)*
