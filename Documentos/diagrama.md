```mermaid
flowchart TB
    subgraph APP["APP (Android Studio / Java nativo)"]
        direction TB
        Competencia[Competencia]
        QueMostramos{"¿Que mostramos?"}
        CalendarioTareas[Calendario/tareas]
        Config[Config]
        Apps[Apps]
        DBLocal[("DB LOCAL")]
        Notificaciones[Notificaciones]
        Launcher["Launcher"]

        Competencia --> QueMostramos
        CalendarioTareas <--> QueMostramos
        Config --> CalendarioTareas
        Apps --> QueMostramos
        QueMostramos --> Launcher
        Notificaciones --> Launcher
    end

    subgraph FB["Firebase"]
        direction TB
        DBFirestore[("DB Firestore")]
        Authenticator["Authenticator"]
    end

    subgraph ONLINE["Online"]
        direction TB
        subgraph ROW1[" "]
            direction LR
            FrontAdmin["Front Admin (React)<br/>reportes y analytics"]
            API["API<br/>(General - JAVA)"]
            ModuloReportes["Modulo de reportes *"]
            Analytics["Analytics *"]
        end
        subgraph ROW2[" "]
            direction LR
            DataTransformer["Data Transformer *"]
            DB2[("DB<br/>Reportes y analytics")]
            ModuloEventos["Modulo de eventos *"]
            ColaMensajes["Cola de mensajes broker<br/>(Redis - RabbitMQ - Kafka)"]
            ModuloNotificaciones["Modelo de notificaciones *"]
        end

        FrontAdmin --> API
        ModuloReportes --> DB2
        Analytics --> DB2
        DataTransformer --> DB2
        ColaMensajes --> ModuloEventos
        ModuloNotificaciones --> ColaMensajes
    end

    APP <-- SDK --> DBFirestore
    API --> DBFirestore
    DataTransformer --> Authenticator
    ModuloEventos --> APP
```
