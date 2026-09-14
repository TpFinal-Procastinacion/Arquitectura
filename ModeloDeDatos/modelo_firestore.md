# Modelo de Datos — Firestore (NoSQL)

> **Última actualización:** 6 de agosto de 2026
> **Base de datos:** Firebase Firestore (No relacional — documentos y colecciones)

---

## ¿Cómo leer este documento?

Firestore no tiene tablas como una base de datos relacional.
Tiene **colecciones** (como carpetas) que contienen **documentos** (como archivos JSON).
Los documentos pueden tener **subcolecciones** adentro.

```
colección/
  documento/
    campo: valor
    subcolección/
      documento/
        campo: valor
```

---

## Colecciones

### 1. `users`

Guarda el perfil público de cada usuario y su token para recibir notificaciones push.

**Ruta:** `/users/{userId}`
El `userId` es el mismo que genera Firebase Authentication al registrarse.

```
users/
  {userId}/
    displayName:   string         → nombre visible en el ranking ("Juan P.")
    email:         string         → email de la cuenta
    fcmToken:      string         → token del celular para recibir push vía FCM
    createdAt:     timestamp      → fecha de registro
    avatarUrl:     string | null  → foto de perfil (opcional)
    groupIds:      array          → lista de groupIds a los que pertenece el usuario
                                   ej: ["groupId1", "groupId2"]
```

> **¿Por qué `groupIds` en el usuario?**
> Las subcolecciones de Firestore no se pueden consultar en sentido inverso de forma eficiente.
> Sin este campo, responder "¿a qué grupos pertenece este usuario?" requeriría buscar
> en los `members` de *todos* los grupos. Con `groupIds`, es una sola lectura.
> Se mantiene sincronizado con escrituras atómicas (`arrayUnion`/`arrayRemove`) cada vez
> que el usuario se une o sale de un grupo.

> **Nota:** La contraseña NO se guarda acá. Firebase Auth la maneja por separado.
> El `fcmToken` se actualiza cada vez que el usuario abre la app — FCM puede cambiar el token.

---

### 2. `groups`

Guarda la información de cada grupo de competencia.

**Ruta:** `/groups/{groupId}`
El `groupId` lo genera Firestore automáticamente al crear el grupo.

```
groups/
  {groupId}/
    name:              string        → nombre del grupo ("Los del turno mañana")
    createdBy:         string        → userId del usuario que creó el grupo
    inviteCode:        string        → código corto para unirse ("ABC123")
    inviteLinkToken:   string        → token largo (UUID) para el link de invitación
                                       el link quedaría: https://tuapp.com/join/{inviteLinkToken}
    createdAt:         timestamp     → fecha de creación
    appsToTrack:       array         → lista de package names a monitorear
                                       ej: ["com.instagram.android", "com.zhiliaoapp.musically"]
    activeChallenge:   string | null → challengeId del desafío activo (null si no hay)
```

---

### 3. `groups/{groupId}/members`

Subcolección dentro de cada grupo. Guarda el estado de cada integrante en el grupo.

**Ruta:** `/groups/{groupId}/members/{userId}`

```
groups/
  {groupId}/
    members/
      {userId}/
        displayName:    string     → copia del nombre (para no buscar en /users cada vez)
        totalMinutes:   number     → minutos acumulados de uso en el desafío actual
        lastSync:       timestamp  → última vez que la app mandó datos al servidor
        joinedAt:       timestamp  → cuándo se unió al grupo
        rank:           number     → posición actual en el ranking (1 = menos uso)
        streakDays:     number     → días consecutivos dentro del límite
```

> **¿Por qué `displayName` está repetido acá y en `/users`?**
> Para no tener que hacer dos lecturas cada vez que se muestra el ranking.
> Esto se llama **desnormalización** y es una práctica común en NoSQL.

---

### 4. `groups/{groupId}/challenges`

Subcolección dentro de cada grupo. Guarda el historial de desafíos (el activo y los pasados).

**Ruta:** `/groups/{groupId}/challenges/{challengeId}`

```
groups/
  {groupId}/
    challenges/
      {challengeId}/
        startDate:       timestamp        → inicio del desafío
        endDate:         timestamp        → fin del desafío
        status:          string           → "active" | "finished"
        strictMode:      boolean          → si el Nivel 3 es obligatorio para todos
        dailyLimitMin:   number           → límite de minutos por día del desafío
        winner:          string | null    → userId del ganador (null si está activo)
        finalRanking:    array            → snapshot del ranking al terminar
                                           [{ userId, displayName, totalMinutes, rank }]
```

---

### 5. `groups/{groupId}/joinRequests`

Subcolección dentro de cada grupo. Guarda el historial de todas las solicitudes de unión,
tanto las que llegaron por código corto como por link.

**Ruta:** `/groups/{groupId}/joinRequests/{requestId}`

```
groups/
  {groupId}/
    joinRequests/
      {requestId}/
        userId:        string           → userId de quien pide unirse
        displayName:   string           → copia del nombre (para mostrarlo sin buscar en /users)
        status:        string           → "pending" | "accepted" | "rejected"
        source:        string           → "code" | "link" → por dónde llegó la solicitud
        requestedAt:   timestamp        → cuándo se envió la solicitud
        resolvedAt:    timestamp | null → cuándo el admin aceptó o rechazó (null si está pendiente)
```

> **¿Por qué guardar todas las solicitudes y no solo las pendientes?**
> Para tener un historial. Si el mismo usuario intenta unirse dos veces, se puede detectar.
> También sirve para saber cuánta gente llegó por link vs por código (`source`).
>
> **Flujo completo:**
> - Usuario ingresa código corto → app busca grupo con ese `inviteCode` → crea `joinRequest` con `source: "code"`
> - Usuario abre link → app busca grupo con ese `inviteLinkToken` → crea `joinRequest` con `source: "link"`
> - Admin acepta → `status` pasa a `"accepted"` + se crea el documento en `members/`
> - Admin rechaza → `status` pasa a `"rejected"`

---

## Resumen visual

```
users/
  {userId}                → perfil + fcmToken

groups/
  {groupId}               → info del grupo + código de invitación + token de link
    members/
      {userId}            → minutos, rank, streak de cada integrante
    challenges/
      {challengeId}       → desafío activo e historial de desafíos
    joinRequests/
      {requestId}         → solicitudes de unión (historial completo)
```

---

## ¿Qué datos NO van a Firestore?

| Dato | Dónde vive | Por qué |
|---|---|---|
| Tareas del usuario | Room (DB local del celular) | Es personal, no se comparte |
| Sesiones de foco | Room (DB local del celular) | Es personal, no se comparte |
| Uso por app por día (detallado) | Room + PostgreSQL (analytics) | Firestore no está optimizado para series de tiempo |
| Configuración del bloqueo | Room (DB local del celular) | No necesita sincronizarse en tiempo real |
| Reportes y estadísticas globales | PostgreSQL | Consultas analíticas complejas |

---

*Documento creado: 6 de agosto de 2026 — App Anti-Procrastinación · Instituto Politécnico Modelo*
