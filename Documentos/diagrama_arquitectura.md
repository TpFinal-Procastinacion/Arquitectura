```mermaid
flowchart LR
  %% =========================
  %% APP
  %% =========================
  subgraph APP
    CT[Calendario/Tareas] --> QM[¿Qué muestro?]
    CFG[Config] --> APPS[Apps]
    QM --> APPS
    COMP[Competencia]
    QM --> L[Launcher - Android Studio / Flutter]
    NOTIF[Notificaciones] --> L
    DBL[(DB LOCAL)]
  end

  %% SDK entre APP y backend
  APP -->|SDK| FB
  APP -->|SDK| ON

  %% =========================
  %% FIREBASE
  %% =========================
  subgraph FB[Firebase]
    FDB[(DB)] --- FS[Firestore]
    AUTH[Authenticator]
  end

  %% =========================
  %% ONLINE
  %% =========================
  subgraph ON[Online]
    API[API - General Java]
    FA[Front Admin - React - reports y analytics]
    DT[Data Transformer *]
    DBR[(DB * - Reportes y analytics)]
    MR[Módulo de reportes *]
    AN[Analytics *]
    ME[Módulo de eventos *]
    MQ[Cola de mensajes / broker - Redis/RabbitMQ/Kafka]
    MN[Modelo de notificaciones *]

    API --> FA
    FA --> DBR
    DT --> DBR
    MR --> DBR
    AN --> DBR
    ME --> MQ --> MN
  end

  %% Integraciones Firebase <-> Online
  API --> FS
  DT --> AUTH
  ME --> AUTH
```