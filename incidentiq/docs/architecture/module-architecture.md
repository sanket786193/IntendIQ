# IncidentIQ Module Architecture

IncidentIQ partitions responsibilities into **cross-cutting platform modules** and **Hexagonal business modules** under `com.incidentiq`.

---

## 1. Module Inventory & Ownership

| Module | Classification | Ownership & Responsibilities | Current Status |
|---|---|---|---|
| `common` | Cross-cutting | Base exception types (`exception`), API response/error envelopes (`response`), reusable input validators (`validation`). Holds zero business rules. | Scaffolded (`package-info.java`) |
| `config` | Cross-cutting | Application-wide Spring configuration (Jackson, JPA auditing, OpenAPI, async/thread pool, observability). | Scaffolded (`package-info.java`) |
| `security` | Cross-cutting | Security filter chain, JWT/OAuth2 token authentication filters, CORS/CSRF, security context extraction. | Scaffolded (`package-info.java`) |
| `messaging` | Platform Infra | Apache Kafka configuration (`config`), reliable event publication contracts (`publisher`), Transactional Outbox mechanics (`outbox`). | Scaffolded (`package-info.java`) |
| `auth` | Business (Hexagonal) | Registration, login, credential validation, refresh/access token lifecycle. | Scaffolded (`package-info.java`) |
| `user` | Business (Hexagonal) | User profile lifecycle, preferences, and account status management. | Scaffolded (`package-info.java`) |
| `project` | Business (Hexagonal) | Monitored projects, project settings, and team membership/roles. | Scaffolded (`package-info.java`) |
| `service` | Business (Hexagonal) | Monitored application service registration, ownership, and ingestion credentials. | Scaffolded (`package-info.java`) |
| `ingestion` | Business (Hexagonal) | Inbound application log and operational event ingestion, schema validation, and normalization. | Scaffolded (`package-info.java`) |
| `detection` | Business (Hexagonal) | Detection rules, threshold/anomaly evaluation, deduplication windows, and event correlation. | Scaffolded (`package-info.java`) |
| `incident` | Business (Hexagonal) | Core incident aggregate, lifecycle state machine, severity classification, responders, and timeline. | Scaffolded (`package-info.java`) |
| `analysis` | Business (Hexagonal) | AI-powered root cause analysis (RCA), hypothesis generation, and remediation suggestions via Spring AI. | Scaffolded (`package-info.java`) |
| `rag` | Business (Hexagonal) | Knowledge documents (runbooks/postmortems), chunking, embeddings, pgvector storage, and historical incident search. | Scaffolded (`package-info.java`) |
| `notification` | Business (Hexagonal) | Alert routing policies, escalation dispatch, and delivery channels (Slack, Email, Webhook, WebSocket). | Scaffolded (`package-info.java`) |
| `audit` | Business (Hexagonal) | Append-only system activity and security audit trail. | Scaffolded (`package-info.java`) |

---

## 2. Hexagonal Layer Responsibilities (Per Business Module)

```mermaid
flowchart TB
    subgraph Infrastructure["infrastructure (Adapters & Config)"]
        Web["web.controller / web.dto"]
        Msg["messaging (Kafka Listeners & Producers)"]
        Pers["persistence (entity / repository / mapper)"]
        Ext["ai / vectorstore / channel / config"]
    end

    subgraph Application["application (Orchestration & Contracts)"]
        PortIn["port.in (Use Case Interfaces)"]
        UseCase["usecase (Application Services)"]
        PortOut["port.out (Repository / Event / External Ports)"]
    end

    subgraph Domain["domain (Pure Business Core)"]
        Model["model (Aggregates, Entities, Value Objects)"]
        Service["service (Pure Domain Services)"]
        Event["event (Domain Events)"]
        Ex["exception (Domain Exceptions)"]
    end

    Web --> PortIn
    Msg --> PortIn
    UseCase -.implements.-> PortIn
    UseCase --> Model
    UseCase --> Service
    UseCase --> PortOut
    Pers -.implements.-> PortOut
    Ext -.implements.-> PortOut
    Msg -.implements.-> PortOut
```

### Layer Rules

1. **`domain`**:
   - Contains aggregates, entities, value objects, domain events, domain exceptions, and domain services (where multi-aggregate logic exists, e.g., `detection` and `incident`).
   - **Must not** import Spring (`org.springframework.*`), JPA (`jakarta.persistence.*`), Jackson, Kafka, Redis, or Spring AI.
2. **`application`**:
   - Defines inbound ports (`port.in`) representing commands and queries.
   - Defines outbound ports (`port.out`) for persistence, event publication, inter-module queries, or external AI/vector/channel providers.
   - Implements use cases (`usecase`) using constructor injection and orchestrating transactions and domain objects.
3. **`infrastructure`**:
   - Adapts external I/O to application ports.
   - `web`: REST controllers and request/response DTOs (never exposing JPA entities or domain objects directly).
   - `persistence`: JPA `@Entity` classes, Spring Data repositories, and explicit mappers to/from domain models.
   - `messaging`: Kafka consumers/producers (planned).
   - Module-specific outbound adapters: `analysis.infrastructure.ai`, `rag.infrastructure.vectorstore`, `notification.infrastructure.channel`.
