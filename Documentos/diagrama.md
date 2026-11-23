```mermaid
flowchart TB
    subgraph APP["APP (Android Studio / Java nativo)"]
        direction TB
        Competencia[Competencia]
        QueMostramos{"¿Qué muestro?"}
        CalendarioTareas[Calendario/tareas]
        Config[Config]
        Apps[Apps]
        DBLocal[("DB LOCAL")]
        Notificaciones[Notificaciones]
        Launcher["Launcher"]

        QueMostramos --> Competencia
        QueMostramos --> CalendarioTareas
        QueMostramos --> Config
        QueMostramos --> Apps
        QueMostramos --> Launcher
        Notificaciones --> Launcher
    end

    subgraph FB["Firebase"]
        direction TB
        DBFirestore[("DB Firestore")]
        Authenticator["Authenticator"]
        FCM["FCM (Cloud Messaging)"]
    end

    subgraph ONLINE["Online"]
        direction TB
        FrontAdmin["Front Admin (React)<br/>reportes y analytics"]
        API["API Admin<br/>(FastAPI · Python)"]
        Analytics["Analytics<br/>(Python)"]
        DataTransformer["Data Transformer<br/>(Python · ETL)"]
        DB2[("DB · PostgreSQL + Redis (caché)<br/>Reportes y analytics")]
        ModuloReportes["Módulo de reportes<br/>(Java · Spring Boot)"]
        ModuloEventos["Módulo de eventos<br/>(Java · Spring Boot)"]
        ColaMensajes["Cola de mensajes (broker)<br/>RabbitMQ · exchange «eventos»"]
        ModuloNotificaciones["Módulo de notificaciones<br/>(Java · Spring Boot)"]

        FrontAdmin --> API
        API --> Analytics
        Analytics --> DB2
        DataTransformer --> DB2
        ModuloReportes -- "guarda eventos" --> DB2
        ModuloReportes -- "consume (reportes.eventos)" --> ColaMensajes
        ModuloEventos -- "publica" --> ColaMensajes
        ModuloNotificaciones -- "consume" --> ColaMensajes
    end

    APP -- SDK --> FB
    DataTransformer --> DBFirestore
    ModuloEventos -- "escucha Firestore" --> DBFirestore
    ModuloNotificaciones -- "envía push y lee tokens" --> FCM
```

> Convención: `A --> B` significa "A se conecta con B" (igual que en la captura original);
> el texto de la flecha dice qué hace. Versión dibujada: `diagrama_corregido.png`
> (fuente editable en Excalidraw: `diagrama_corregido.excalidraw`).
