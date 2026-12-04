# IncidentIQ Package Structure Convention

## 1. Root Layout

```text
incidentiq/
├── src/
│   ├── main/
│   │   ├── java/com/incidentiq/
│   │   │   ├── IncidentIqApplication.java
│   │   │   ├── common/          # Shared exceptions, response wrappers, validators
│   │   │   ├── config/          # Application-wide Spring configuration
│   │   │   ├── security/        # Security filter chain, JWT filters, principal context
│   │   │   ├── auth/            # Registration, login, token lifecycle
│   │   │   ├── user/            # User profiles & account management
│   │   │   ├── project/         # Monitored projects & membership
│   │   │   ├── service/         # Monitored application services
│   │   │   ├── ingestion/       # Log & event ingestion
│   │   │   ├── detection/       # Rules, correlation, deduplication
│   │   │   ├── incident/        # Incident aggregate & lifecycle
│   │   │   ├── analysis/        # AI root cause analysis
│   │   │   ├── rag/             # Embeddings, pgvector & historical search
│   │   │   ├── messaging/       # Kafka infra & Transactional Outbox
│   │   │   ├── notification/    # Alert routing & delivery channels
│   │   │   └── audit/           # Immutable activity & audit trail
│   │   └── resources/
│   │       ├── application.yml
│   │       ├── application-dev.yml
│   │       ├── application-prod.yml
│   │       ├── db/migration/
│   │       └── prompts/
│   └── test/
│       ├── java/com/incidentiq/
│       │   ├── IncidentIqApplicationTests.java
│       │   ├── TestIncidentIqApplication.java
│       │   ├── TestcontainersConfiguration.java
│       │   ├── architecture/    # Planned ArchUnit fitness tests
│       │   └── <module>/        # Mirrored unit & integration tests per module
│       └── resources/
│           └── application-test.yml
├── docs/
├── .github/workflows/
├── compose.yml
├── Dockerfile
├── .env.example
├── .gitignore
├── .dockerignore
├── pom.xml
└── README.md
```

---

## 2. Standard Business Module Convention

Business modules follow the internal layout below, **omitting packages that are not relevant to the module**:

```text
<module>/
├── domain/
│   ├── model/         # Aggregates, entities, value objects, enums
│   ├── event/         # Domain event records
│   ├── exception/     # Module-specific domain exceptions
│   └── service/       # Only when pure cross-aggregate domain logic is required
├── application/
│   ├── port/
│   │   ├── in/        # Inbound command/query interfaces
│   │   └── out/       # Outbound persistence/event/external service ports
│   └── usecase/       # Application service implementations
└── infrastructure/
    ├── web/
    │   ├── controller/
    │   └── dto/
    │       ├── request/
    │       └── response/
    ├── persistence/
    │   ├── entity/
    │   ├── repository/
    │   └── mapper/
    ├── messaging/     # Only for modules producing/consuming broker messages
    └── config/        # Only for modules needing Spring bean/property wiring
```

### Intentional Module Tailoring (Phase 1)

- `auth`, `user`, `project`, `service`: No `domain/service` or `infrastructure/messaging` initially.
- `detection`, `incident`: Include `domain/service` for correlation logic and incident lifecycle state transitions.
- `analysis`: Adds `infrastructure/ai` for Spring AI `ChatClient` adapters.
- `rag`: Adds `infrastructure/vectorstore` for pgvector/embedding adapters.
- `notification`: Adds `infrastructure/channel` for Slack/Email/Webhook/WebSocket adapters.
- `audit`: Read-only query API (`dto/response` only, no `dto/request` or `domain/exception` initially).
- `common`, `config`, `security`, `messaging`: Technical/platform modules organized by technical concern rather than forced into domain/application/infrastructure layers.

Every Java package includes a `package-info.java` describing its responsibility. Empty test and resource directories use `.gitkeep`.
