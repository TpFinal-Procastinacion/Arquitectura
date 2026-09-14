# Constitución General — Proyecto "App Anti-Procrastinación"
### TP Final de Arquitectura de Software — Instituto Politécnico Modelo (equipo de 8 integrantes)

> **Alcance de este documento:** esta es la Constitución **raíz** del proyecto.
> Fija el contexto de negocio, la arquitectura completa del sistema y las
> decisiones transversales que **ningún módulo puede contradecir**. Cada
> módulo (App Android, Backend, Módulo de Notificaciones, Panel Admin, etc.)
> redacta **su propia Constitución** de módulo, que hereda y referencia ésta,
> y que solo agrega el detalle específico de su stack, sus convenciones de
> código y su estructura interna. Ver Sección 9.

---

## Sección 1 — Contexto de negocio

La aplicación es un Launcher Android nativo que reemplaza la pantalla de
inicio del teléfono del usuario. Resuelve tres problemas relacionados con la
procrastinación digital:

1. **Bloqueo progresivo de redes sociales**: tres niveles escalables.
   - Nivel 1 (Blando): overlay dismissable con mensaje de acompañamiento.
   - Nivel 2 (Insistente): overlay que requiere confirmación activa para cerrar.
   - Nivel 3 (Estricto): overlay que solo desaparece al completar una acción
     (sesión de foco, desafío pendiente, etc.).
   - **Pase de emergencia**: desbloqueo único, decidido y ejecutado
     completamente en el servidor. No hay contador local; el backend es la
     única fuente de verdad.

2. **Tareas y sesiones de foco**: el usuario registra tareas y completa
   sesiones de foco cronometradas. Completar una sesión "gana" minutos extra
   de uso de redes sociales según un ratio configurable.

3. **Competencia social grupal**: grupos de amigos compiten por un ranking en
   tiempo real. Los desafíos son un catálogo fijo predefinido por la
   plataforma; el usuario no puede crearlos.

Existe un segundo tipo de usuario, el **administrador de plataforma**, que
solo accede al Panel Admin interno (web) con estadísticas globales. Nunca es
un usuario de la app final.

**Filosofía del producto**: usar el teléfono debe ser INCÓMODO mientras hay
tareas pendientes, no imposible. La fricción escala pero nunca sorprende
(todo fue explicado en el onboarding). Los mensajes ante rachas rotas son de
acompañamiento, nunca punitivos.

**Alcance v1**: solo Android, distribución por APK directo (no Google Play
Store).

---

## Sección 2 — Arquitectura general del sistema

El sistema se compone de capas independientes que **no se colapsan ni se
saltan**:

```
App Android  ──(SDKs oficiales)──▶  Firebase (Auth, Firestore, FCM)
App Android  ──(REST / JWT)──────▶  Backend propio (API)
Backend propio  ──▶  RabbitMQ  ──▶  Módulo de Notificaciones  ──▶  FCM
Panel Admin  ──(solo vía Módulo de Reportes)──▶  PostgreSQL
```

Reglas fijas de esta arquitectura:

- El **Panel Admin nunca lee de Firestore en tiempo real**; solo lee de
  PostgreSQL a través del Módulo de Reportes. La sincronización
  Firestore → PostgreSQL ocurre exclusivamente vía el proceso ETL.
- El **Backend propio es la única fuente de verdad para todo lo que se pueda
  hacer trampa** (ver Sección 5 — Seguridad).
- La comunicación Backend → Notificaciones es **siempre asíncrona**, vía
  RabbitMQ, nunca una llamada directa.
- Todo lo **personal** del usuario (tareas, sesiones de foco, motor de
  bloqueo, configuración, estadísticas del día) debe poder funcionar **100%
  offline**. Solo lo **social** (ranking, grupos, desafíos, push) depende de
  internet y debe degradar mostrando la última caché local disponible.

### Componentes y su responsabilidad

| Componente | Responsabilidad | Depende de |
|---|---|---|
| App Android | UI, motor de bloqueo local, tareas/foco offline | Firebase SDKs, API REST del backend |
| Firebase (Google) | Auth, Firestore (ranking/desafíos en tiempo real), FCM | — |
| Backend propio | Valida JWT de Firebase, lógica de negocio server-side, expone API REST | Firebase Admin SDK, RabbitMQ |
| Módulo de Notificaciones | Consume RabbitMQ, envía push vía FCM | RabbitMQ, Firebase Admin SDK |
| Panel Admin (ETL + Reportes + Web) | Estadísticas globales para el administrador de plataforma | PostgreSQL (nunca Firestore directo) |

### Áreas de propiedad del equipo

El equipo de 8 integrantes se organiza en 4 áreas. **Toda spec debe declarar
a qué área pertenece**:

- **A — App** (3 personas): módulo Android (o el cliente que corresponda).
- **B — API** (2 personas): backend propio.
- **C — Notificaciones + Admin** (2 personas): módulo de notificaciones y
  Panel Admin (ETL, Reportes, Web).
- **D — Firebase / Integración / QA** (1 persona): configuración de
  Firebase, integración entre áreas, testing transversal.

**Resolución de conflictos entre áreas**: si una spec de un área asume un
contrato (formato de datos, endpoint, evento) que otra área no confirmó
explícitamente, la spec queda bloqueada hasta que ambas áreas lo acuerden por
escrito en el propio archivo de spec. Ninguna área puede asumir unilateralmente
el comportamiento de otra.

---

## Sección 3 — Principios transversales de datos y modelado

- Cada componente que persiste datos declara su **propio modelo** (Room,
  Firestore, PostgreSQL), pero todo cambio de modelo se documenta en
  `/docs` (o el directorio de documentación viva que corresponda) **como
  parte del mismo cambio**, no después.
- Los **timestamps** se manejan como epoch ms (INTEGER) en todos los
  sistemas, salvo campos de fecha pura (ej. `usage_date`) que usan formato
  `TEXT "YYYY-MM-DD"` por legibilidad y orden lexicográfico.
- Los **ajustes y preferencias** nuevos se agregan como filas en una tabla o
  colección clave-valor (`config`), nunca como columnas/campos nuevos, para
  evitar migraciones por cada preferencia.
- **Datos demográficos opcionales** (género, edad, país, etc.): si el
  usuario no los completó, se guarda `NULL`/`null` en toda la cadena. Nunca
  se inventan valores ni se usan defaults que parezcan datos reales.
- Los **ETL son siempre idempotentes** (upsert): correrlos dos veces nunca
  duplica datos, y nunca inventan datos ausentes.

---

## Sección 4 — Comportamiento offline (regla central)

Todo lo **personal** debe funcionar 100% offline, siempre, sin excepciones:
tareas, sesiones de foco, motor de bloqueo, alarmas/recordatorios,
configuración, estadísticas del día.

Solo lo **social** depende de internet: ranking de grupos, catálogo de
desafíos, pase de emergencia, push notifications.

**Regla de degradación**: si no hay internet, se muestra la última caché
local disponible junto con un banner **no bloqueante** indicando la fecha y
hora del último sync. El banner nunca impide usar el resto de la app.

Un desafío con modo estricto obligatorio puede forzar el nivel de bloqueo
más alto incluso sin conexión, leyendo la caché local — no depende de una
respuesta en vivo del backend.

El **pase de emergencia** es la única acción que puede bloquear
completamente al usuario si no hay internet, porque su validación en
servidor no tiene excepción. Esto debe comunicarse claramente en la UI.

---

## Sección 5 — Seguridad y privacidad

- **Anti-trampa**: cualquier contador o estado que pueda manipularse
  localmente para hacer trampa (ej. el pase de emergencia) se valida
  **siempre en el servidor**, nunca solo en el cliente. El cliente solo
  muestra el resultado de la validación.
- **Contraseñas**: el equipo nunca las maneja, ve, ni almacena. Es
  responsabilidad exclusiva de Firebase Authentication.
- **JWT**: el token emitido por Firebase Auth se envía en cada request al
  backend propio (`Authorization: Bearer <token>`). La validación se hace en
  un único punto centralizado del backend, nunca repetida por endpoint.
- **Errores**: el backend responde siempre con JSON consistente y códigos
  HTTP semánticos (401/403/404/422/500). Nunca se expone un stack trace al
  cliente.
- **RabbitMQ**: el consumidor hace ACK solo tras procesamiento exitoso; un
  mensaje nunca se pierde silenciosamente si el consumidor falla.
- **Datos de uso**: los datos de uso de apps son locales por defecto y solo
  se envían al backend en forma agregada, y solo con el consentimiento
  explícito obtenido en el onboarding.
- **Política de privacidad**: toda app cliente debe mostrar una pantalla de
  política de privacidad durante el onboarding, con consentimiento explícito
  antes de recolectar cualquier dato.
- **Permisos especiales**: cualquier permiso sensible del sistema operativo
  debe verificarse explícitamente antes de usar la API que depende de él;
  nunca se asume que ya está concedido.

---

## Sección 6 — Estructura de repositorios y documentación viva

- Cada módulo (App, Backend, Notificaciones, Admin) vive en su propio
  repositorio o carpeta independiente, con su propia Constitución de módulo
  (ver Sección 9).
- Cada módulo mantiene:
  - `/specs` — especificaciones de Spec Kit (.md), organizadas por feature,
    con la spec declarando su área de propiedad (A/B/C/D).
  - `/docs` — documentación viva de arquitectura y modelo de datos, que se
    actualiza junto con el código, nunca después.
  - `README.md` — instrucciones de build, permisos/variables de entorno
    requeridas, y notas de setup.
- Ningún módulo copia código de un prototipo/demo directamente a su rama
  principal sin revisión; los prototipos son solo referencia de estructura.

---

## Sección 7 — Testing (principios transversales)

- Cada módulo define en su propia Constitución las herramientas de testing
  específicas de su stack (ver Sección 9), pero todos respetan estos
  principios:
  - **No se introducen frameworks de testing nuevos** sin una necesidad real
    documentada en la spec correspondiente. La necesidad la valida el área
    de propiedad responsable de esa spec, no una persona individual.
  - **Tests de integración obligatorios** en cualquier punto de contacto
    entre módulos (ej. endpoint del backend con JWT inválido → 401).
  - **Tests de idempotencia obligatorios** en cualquier proceso de
    sincronización o ETL: correrlo dos veces no debe duplicar datos.
  - Todo lo que dependa de comportamiento específico de un dispositivo o
    entorno real (hardware, SO, capas de personalización) se prueba en ese
    entorno real, nunca solo en un simulador/emulador, cuando exista
    evidencia de que el emulador no lo reproduce fielmente.

---

## Sección 8 — Cómo trabajan los agentes de IA bajo Spec Kit

**Prioridad absoluta**: esta Constitución (y la del módulo correspondiente)
tiene prioridad sobre cualquier pedido puntual que la contradiga. Si hay
conflicto, el agente debe señalarlo **antes de proceder** y esperar
confirmación explícita del equipo.

**Flujo obligatorio para features no triviales**:
```
/constitution → /specify → /clarify → /plan (Constitution Check) → /tasks → /implement
```
No se implementa lógica de negocio nueva sin spec y plan previos.

**Decisiones cerradas a nivel de proyecto** (no se pueden reabrir sin pedido
explícito y por escrito de al menos 2 integrantes del equipo):
- Solo Android en v1, sin iOS.
- Distribución por APK directo, sin Google Play Store.
- RabbitMQ como broker de mensajería (evaluado y descartado: Redis Pub/Sub
  por falta de persistencia, Kafka por complejidad innecesaria para el
  volumen del proyecto).
- Firebase como proveedor de Auth/Firestore/FCM (no se programa un
  reemplazo propio).
- El pase de emergencia se valida siempre en servidor, sin lógica local de
  conteo.
- El Panel Admin lee siempre de PostgreSQL vía el Módulo de Reportes, nunca
  de Firestore en tiempo real.

**Reglas para cada spec**:
- Declarar a qué área de propiedad pertenece (A/B/C/D).
- Declarar explícitamente su comportamiento offline (funciona sin internet /
  requiere internet / degrada a caché).
- Si toca un modelo de datos: actualizar la documentación de modelo de datos
  correspondiente como parte del mismo cambio.
- Si asume un contrato con otra área (formato de datos, endpoint, evento):
  ese contrato debe estar confirmado por escrito por ambas áreas antes de
  implementarse.

---

## Sección 9 — Relación con las Constituciones de módulo

Este documento es la **raíz**. Cada módulo (App, Backend, Notificaciones,
Panel Admin, etc.) redacta su propia `constitution.md` de módulo, que:

1. **Declara qué versión de esta Constitución general usa como base**
   (ej. "Basada en Constitución General v1.0.0").
2. **No puede contradecir ninguna decisión cerrada** de la Sección 8 de este
   documento. Si un módulo necesita hacerlo, primero se enmienda esta
   Constitución general (ver Sección 10), no la del módulo.
3. Agrega únicamente lo específico de su stack: lenguaje, convenciones de
   nomenclatura, estructura de paquetes/carpetas interna, tablas o
   colecciones de su propio modelo de datos, permisos específicos de su
   plataforma, y las herramientas de testing concretas que usa.
4. Hereda sin necesidad de repetir: el contexto de negocio (Sección 1), la
   arquitectura general (Sección 2), los principios offline (Sección 4) y
   de seguridad (Sección 5) de este documento. Un módulo puede *citarlos*
   brevemente para dar contexto, pero no debe copiar el texto completo.

---

## Sección 10 — Gobernanza de la Constitución

**Versión actual**: 1.0.0
**Fecha de ratificación**: _(a completar por el equipo)_
**Equipo ratificante**: Equipo de 8 integrantes — TP Final Arquitectura de
Software, Instituto Politécnico Modelo.

**Versionado semántico**:
- **MAJOR**: cambio de una decisión cerrada (Sección 8), o cualquier cambio
  que rompa lo que un módulo ya asume como base.
- **MINOR**: nueva sección, nueva regla que agrega restricción sin
  contradecir las existentes, nuevo componente en la arquitectura.
- **PATCH**: corrección de redacción o aclaración sin cambio de intención.

**Proceso de enmienda**:
1. Un integrante propone la enmienda por escrito (documento en `/specs` o
   issue en el repositorio), explicando la razón del cambio.
2. Al menos 2 integrantes deben aprobar explícitamente.
3. Se actualiza esta Constitución y se incrementa la versión.
4. Si el cambio afecta una decisión cerrada, **todos los módulos deben
   revisar su propia Constitución** para verificar que sigue siendo
   compatible.
5. El cambio se registra en el historial de commits con el mensaje:
   `constitution(vX.Y.Z): [descripción del cambio]`

**Historial de versiones**:
- 1.0.0 — Versión inicial: extraída y generalizada a partir de la
  Constitución del módulo Android v2.0.0, incorporando la arquitectura
  completa del sistema (backend, RabbitMQ, Panel Admin) y las áreas de
  propiedad del equipo.
