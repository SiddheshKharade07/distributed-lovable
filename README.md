# distributed-lovable

An AI-powered application development platform built as distributed Spring Boot microservices.

## Project Overview

`distributed-lovable` is the distributed microservices implementation of an AI-assisted application builder inspired by Lovable. Clients interact with a single reactive API gateway; independent services own authentication and billing, project and file workspaces, and AI-driven code generation. Project files are stored in MinIO, generated previews run in isolated Kubernetes runner pods, and file writes are coordinated through a Kafka-based saga.

The repository contains **seven standalone Maven projects** (no root aggregator POM). Each service is independently buildable and deployable, shares common contracts and security via the `common-lib` auto-configured library, and imports its environment-specific settings from an **external Spring Cloud Config Server** backed by a separate Git repository (`lovable-config-server`). Gateway routes, datasource settings, JWT secret, Stripe keys, MinIO credentials, and LLM provider settings are **not stored in this repository**.

## Key Features

- **Centralized edge gateway** — reactive Spring Cloud Gateway with JWT signature validation, CORS rules, and public-route exemptions.
- **Service discovery and externalized configuration** — Eureka server plus Git-backed Spring Cloud Config Server with a `k8s` profile.
- **Authentication and subscription billing** — BCrypt password hashing, 1-hour HMAC-SHA JWTs, Stripe Checkout, customer portal, and signed webhook processing.
- **Project workspaces and collaboration** — project lifecycle, soft deletion, plan-limit checks, member invitations, and role-based permissions (`OWNER`, `EDITOR`, `VIEWER`).
- **MinIO-backed file storage** — file tree metadata in PostgreSQL, object content in MinIO, and starter-template cloning on project creation.
- **Streaming AI code generation** — Spring AI reactive streaming over SSE, file-tree context injection, a `read_files` tool, and XML-tagged response parsing into messages, tool logs, and file edits.
- **Kafka file-storage saga** — idempotent file persistence with `sagaId`-keyed deduplication and success/failure confirmation events.
- **Isolated preview execution** — Fabric8 Kubernetes client claims idle runner pods, mirrors project files via a MinIO `mc` sidecar, starts a Vite dev server, and registers routes in Redis.

## System Architecture

Key architectural decisions visible in the implementation:

- **Config-first bootstrap:** four services (`account-service`, `api-gateway`, `intelligence-service`, `workspace-service`) declare `spring.config.import: configserver:...` so routes, secrets, and integration endpoints stay outside source control.
- **Shared library via Spring Boot auto-configuration:** `common-lib` exports DTOs, enums, saga events, JWT utilities, a `JwtAuthFilter`, a Feign `RequestInterceptor`, and a `GlobalExceptionHandler` through `AutoConfiguration.imports`.
- **Synchronous reads, asynchronous writes:** OpenFeign (over Eureka) handles user, plan, permission, and file-tree lookups; Kafka decouples AI-generated file edits from MinIO persistence.
- **Defense in depth:** the gateway verifies JWT signatures at the edge, downstream services parse the `JwtUserPrincipal`, and method-level `@PreAuthorize` expressions enforce project permissions.
- **Pod-level preview isolation:** each deployed preview claims a dedicated `status: idle` runner pod, labels it `status: busy`, and exposes it through a Redis-backed reverse proxy.

## Architecture Diagram

```mermaid
flowchart TB
    Client["Browser / Client"]

    subgraph Edge["Edge and Platform"]
        GW["API Gateway<br/>Spring Cloud Gateway"]
        CFG["Config Service<br/>port 8888"]
        DISC["Discovery Service<br/>Eureka, port 8761"]
    end

    subgraph Services["Business Microservices"]
        ACC["Account Service"]
        WSP["Workspace Service"]
        INT["Intelligence Service"]
        LIB["common-lib<br/>shared contracts and auto-config"]
    end

    subgraph Data["Data and Messaging"]
        PG[("PostgreSQL")]
        REDIS[("Redis")]
        KAFKA[["Kafka<br/>file-storage-request-event<br/>file-store-response"]]
        MINIO[("MinIO<br/>projects / starter-projects")]
    end

    subgraph Runtime["Preview Runtime"]
        K8S["Kubernetes API / runner-pool"]
        RUNNER["Runner Pods<br/>Vite dev server + mc syncer"]
        PROXY["lovable-proxy"]
    end

    EXT_AI["External AI Provider<br/>Spring AI OpenAI-compatible"]
    STRIPE["Stripe API / Webhooks"]

    Client -->|"HTTPS + Bearer JWT"| GW
    GW -->|"routes from external config"| ACC
    GW -->|"routes from external config"| WSP
    GW -->|"routes from external config"| INT

    GW -.->|"config import"| CFG
    ACC -.->|"config import"| CFG
    WSP -.->|"config import"| CFG
    INT -.->|"config import"| CFG

    GW -.->|"Eureka"| DISC
    ACC -.->|"Eureka"| DISC
    WSP -.->|"Eureka"| DISC
    INT -.->|"Eureka"| DISC
    CFG -.->|"Eureka client"| DISC

    LIB -.->|"compile dependency"| ACC
    LIB -.->|"compile dependency"| WSP
    LIB -.->|"compile dependency"| INT

    WSP -->|"Feign: user and plan lookup"| ACC
    INT -->|"Feign: user and plan lookup"| ACC
    INT -->|"Feign: file tree, content, permissions"| WSP
    INT -->|"SSE /chat/stream"| Client

    ACC --> PG
    ACC <-->|"Checkout, portal, webhooks"| STRIPE
    WSP --> PG
    WSP --> MINIO
    WSP --> REDIS
    WSP -->|"publish ACK"| KAFKA
    WSP -->|"Fabric8 client"| K8S
    INT --> PG
    INT -->|"publish file requests"| KAFKA
    INT -->|"ChatClient"| EXT_AI
    KAFKA -->|"request consumer"| WSP
    KAFKA -->|"response consumer"| INT

    K8S --> RUNNER
    RUNNER <-->|"mc mirror"| MINIO
    REDIS -->|"route:domain lookup"| PROXY
    PROXY -->|"forward to podIp:5173"| RUNNER
```

## Microservices Overview

| Module | Responsibility | Key integrations | Local port |
|---|---|---|---|
| `api-gateway` | Reactive edge routing, JWT signature validation, CORS, public-route exemptions | Spring Cloud Gateway, Eureka client, Config client, JJWT | From external config |
| `config-service` | Git-backed centralized configuration server | Spring Cloud Config Server, Eureka client, actuator | `8888` |
| `discovery-service` | Service registry and discovery | Eureka Server, actuator | `8761` |
| `account-service` | Signup/login, JWT issuance, users, plans, subscriptions, Stripe billing | PostgreSQL/JPA, MapStruct, Stripe SDK, `common-lib`, Eureka, Config client | From external config |
| `workspace-service` | Projects, members, permissions, files, starter templates, Kafka saga consumer, Kubernetes previews | PostgreSQL/JPA, MinIO, Redis, Kafka, Fabric8 Kubernetes client, OpenFeign, `common-lib` | From external config |
| `intelligence-service` | Streaming AI chat, file-tree context, tool-based file reads, chat/usage persistence, saga initiation | Spring AI, PostgreSQL/JPA, Kafka, OpenFeign, `common-lib` | From external config |
| `common-lib` | Shared DTOs, enums, saga event records, JWT utilities, filter, Feign interceptor, exception handling | Spring Security, JJWT, OpenFeign, Spring Boot auto-configuration | Library (no app) |

`common-lib` contains no `@SpringBootApplication`. Its `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` registers `SharedSecurityAutoConfiguration` (`AuthUtil`, `JwtAuthFilter`, Feign bearer-token interceptor) and `SharedExceptionAutoConfiguration` (`GlobalExceptionHandler`).

## Technology Stack

| Layer | Technology | Version / source |
|---|---|---|
| Language & runtime | Java | `21` (all POMs) |
| Framework | Spring Boot | `4.2.1` (starter parent) |
| Cloud | Spring Cloud | `2026.0.1` BOM |
| AI | Spring AI OpenAI starter | `2.1.1` BOM (`spring-ai-starter-model-openai`) |
| Gateway | Spring Cloud Gateway Server WebFlux | Spring Cloud `2026.0.1` |
| Discovery / Config | Netflix Eureka Server/Client, Spring Cloud Config | Spring Cloud `2026.0.1` |
| Security | Spring Security, JJWT (`api`, `impl`, `jackson`) | `0.12.6` |
| Persistence | Spring Data JPA, PostgreSQL driver, MapStruct, Lombok | MapStruct `1.6.3` |
| Messaging | Spring for Apache Kafka | `4.1.2` in `workspace-service`; managed in `intelligence-service` |
| Object storage | MinIO Java client, OkHttp URL connection | `8.6.0` |
| Caching / routing | Spring Data Redis (`StringRedisTemplate`) | Spring Boot managed |
| Container orchestration | Fabric8 Kubernetes Client | Spring Boot managed |
| Payments | Stripe Java SDK | `31.1.0` |
| Build & images | Maven Wrapper, Jib Maven Plugin | Wrapper `3.3.4`, Jib `3.4.4` |
| Local infrastructure | pgvector PostgreSQL, MinIO, Confluent local Kafka, Redis, Node | `0.8.1-pg18-trixie`, `latest`, `7.5.0`, `7-alpine`, `20-alpine` |

## Inter-Service Communication

### Synchronous (OpenFeign over Eureka)

`@EnableFeignClients` is enabled in `workspace-service` and `intelligence-service`. `SharedSecurityAutoConfiguration` installs a Feign `RequestInterceptor` that copies the current JWT from `SecurityContextHolder` into `Authorization: Bearer <token>` unless the header is already set.

| Caller | Feign client | Target service paths |
|---|---|---|
| `workspace-service` | `AccountClient` | `GET /internal/v1/users/by-email`, `GET /internal/v1/billing/current-plan` |
| `intelligence-service` | `AccountClient` | `GET /internal/v1/users/by-email`, `GET /internal/v1/billing/current-plan` |
| `intelligence-service` | `WorkspaceClient` | `GET /internal/v1/projects/{projectId}/files/tree`, `GET /internal/v1/projects/{projectId}/files/content`, `GET /internal/v1/projects/{projectId}/permissions/check` |

Feign clients specify `path = "/account"` and `path = "/workspace"` on top of `/internal/v1/...`, while local controllers declare no such prefix; those prefixes are expected to come from `server.servlet.context-path` in the external configuration repository.

### Asynchronous (Kafka saga)

| Topic | Producer | Consumer group | Key / payload |
|---|---|---|---|
| `file-storage-request-event` | `intelligence-service` (`AiGenerationServiceImpl`) | `workspace-group` (`FileStorageConsumer`) | Key `project-<projectId>`; `FileStoreRequestEvent(projectId, sagaId, filePath, content, userId)` |
| `file-store-response` | `workspace-service` (`FileStorageConsumer`) | `intelligence-group` (`IntelligenceSagaResponseHandler`) | `FileStoreResponseEvent(sagaId, success, errorMessage, projectId)` |

`FileStorageConsumer` checks `ProcessedEventRepository.existsById(sagaId)` before writing to MinIO, making retries idempotent. `ChatEvent` in `intelligence-service` is a PostgreSQL entity tracking `PENDING`, `CONFIRMED`, or `FAILED` status — it is not a Kafka message.

## Authentication and Authorization

1. **Issuance:** `POST /auth/signup` and `POST /auth/login` in `account-service` use BCrypt password hashing and `AuthUtil.generateAccessToken` (HMAC-SHA, `jwt.secret-key`, 1-hour expiry, claims `sub`, `userId`, `name`) to return `AuthResponse(token, userProfile)`.
2. **Edge validation:** `GatewayJwtAuthFilter` (`GlobalFilter`, order `-1`) checks `app.security.publicRoutes` via `AntPathMatcher`; non-public paths require a `Bearer` token validated by `JwtGatewayService` using the same `jwt.secret-key`. Invalid tokens return a structured 401 `ApiError`.
3. **Downstream authentication:** `JwtAuthFilter` from `common-lib` parses the token into `JwtUserPrincipal`, stores it as the `Authentication` principal (with the raw JWT as credentials for Feign propagation and tool calls), and routes exceptions through `HandlerExceptionResolver`.
4. **Service security policies:** `account-service` permits `/auth/**`, `/webhooks/**`, `/actuator/**`, and `/internal/**`; `workspace-service` permits only `/actuator/**`; `intelligence-service` permits `/actuator/**` plus `ASYNC`/`ERROR` dispatchers. All other routes require authentication.
5. **Method-level authorization:** `workspace-service` `SecurityExpressions` resolve `ProjectRole` permissions from `ProjectMemberRepository`; `intelligence-service` `SecurityExpressions` delegate permission checks to `workspace-service` via `WorkspaceClient`, mapping `FeignException.Unauthorized` to `CredentialsExpiredException`. Both expose a `@security` bean used by `@PreAuthorize` expressions.

## AI Code Generation Workflow

Chat delivery uses server-sent events; file writes happen asynchronously after the stream completes.

```mermaid
sequenceDiagram
    participant C as Client
    participant GW as API Gateway
    participant INT as Intelligence Service
    participant ACC as Account Service
    participant WSP as Workspace Service
    participant AI as External AI Provider
    participant MQ as Kafka
    participant MIN as MinIO

    C->>GW: POST /chat/stream (Bearer JWT, message, projectId)
    GW->>INT: forward authenticated request
    INT->>ACC: Feign GET /internal/v1/billing/current-plan
    INT->>WSP: Feign permissions/check + files/tree
    INT->>AI: stream ChatClient prompt + read_files tool + file tree advisor
    AI-->>INT: streamed chunks
    INT-->>GW: SSE StreamResponse(text)
    GW-->>C: text/event-stream

    Note over INT: On stream completion: record token usage,<br/>persist ChatSession / ChatMessage / ChatEvent
    INT->>MQ: publish FileStoreRequestEvent(sagaId, filePath, content)
    MQ->>WSP: consume file-storage-request-event
    WSP->>WSP: deduplicate by sagaId (ProcessedEvent)
    WSP->>MIN: PutObject to projects/{projectId}/{filePath}
    WSP->>MQ: publish FileStoreResponseEvent(sagaId, success)
    MQ->>INT: consume file-store-response
    INT->>INT: mark ChatEvent CONFIRMED or FAILED
```

Implementation details:

- `PromptUtils.CODE_GENERATION_SYSTEM_PROMPT` defines an XML protocol (`<tool args="...">`, `<message phase="start|planning|completed">`, `<file path="...">`) targeting a React 18 + TypeScript + Vite + Tailwind + daisyUI stack.
- `FileTreeContextAdvisor` injects the current project file tree as a system message; `CodeGenerationTools.read_files` fetches file contents from `workspace-service` using the caller's JWT.
- `LlmResponseParser` extracts tags into ordered `ChatEvent` rows (`THOUGHT`, `MESSAGE`, `TOOL_LOG`, `FILE_EDIT`). Each `FILE_EDIT` receives a UUID `sagaId` before publication.
- `UsageServiceImpl.checkDailyTokensUsage()` fetches the user's plan via Feign and rejects requests with HTTP 429 when the daily token limit is reached (unless `unlimitedAi` is true). Successful generations record `UsageLog` entries.

## Infrastructure and External Integrations

| Integration | Implementation in this repository |
|---|---|
| **Spring Cloud Config** | `config-service` serves Git-backed configuration on port `8888`, `default-label: main`, with a `k8s` profile targeting `lovable-config-server` and disabling Eureka. Services import `configserver:${...:http://localhost:8888}`. |
| **Eureka** | `discovery-service` runs on port `8761` with self-registration disabled; business services and the gateway are Eureka clients. |
| **PostgreSQL** | JPA entities in `account-service` (users, plans, subscriptions), `workspace-service` (projects, members, files, processed events), and `intelligence-service` (sessions, messages, chat events, usage logs). `services.docker-compose.yml` runs `pgvector/pgvector:0.8.1-pg18-trixie` on host port `9010`; no vector-store or embedding code exists. |
| **MinIO / object storage** | `StorageConfig` builds a `MinioClient` from `minio.*` properties. Buckets `projects` (object key `<projectId>/<cleanPath>`) and `starter-projects` (template prefix `react-vite-tailwind-daisyui-starter/`) are used by `workspace-service`. |
| **Redis** | `RedisConfig` provides `StringRedisTemplate`. `KubernetesDeploymentServiceImpl` stores `route:<domain> = <podIp>:5173` with a 6-hour TTL for `lovable-proxy`. |
| **Kafka** | Local KRaft broker (`confluent-local:7.5.0`) exposed on `9092` (container) and `29092` (host); topics listed above. |
| **Kubernetes / previews** | `runner-pool` Deployment (2 replicas) with `node:20-alpine` Vite runner on port `5173` and an `mc` MinIO syncer sidecar sharing an `emptyDir` `/app` plus hostPath `/mnt/pnpm-store`. `KubernetesDeploymentServiceImpl` claims an idle pod, labels it `status: busy` and `project-id: <id>`, runs `mc mirror` and `npm install && npm run dev`, and returns `http://project-<id>.app.domain.com:8090`. On failure it deletes the claimed pod. NetworkPolicy `isolate-project-pods` permits ingress to `status: busy` pods only from `lovable-proxy` on TCP `5173`. |
| **Stripe** | `PaymentConfig` sets `Stripe.apiKey` from `stripe.api.key`; `BillingController` verifies `Stripe-Signature` with `stripe.webhook.secret`; `StripePaymentProcessor` handles checkout, billing portal, and subscription lifecycle webhooks. |
| **External AI provider** | `spring-ai-starter-model-openai` with `ChatClient` and `SimpleLoggerAdvisor`. Provider base URL, model, and API key are supplied by external config; no provider name or key is hardcoded in this repository. |

> **Security note:** `services.docker-compose.yml` and `k8s/runner-pods.yml` contain hardcoded **local development defaults** for PostgreSQL and MinIO credentials. They are intended for local experimentation only and must be replaced with secret injection for any shared or production environment. Never commit `.env` files or real tokens.

## Project Structure

```text
distributed-lovable/
├── README.md                        # This document
├── services.docker-compose.yml      # Local pgvector, MinIO, and Kafka containers
├── k8s/
│   ├── infra.yml                    # lovable-local namespace, MinIO ExternalName, Redis
│   ├── lovable-proxy.yml            # Reverse proxy Deployment + LoadBalancer
│   ├── policy.yml                   # NetworkPolicy for busy runner pods
│   └── runner-pods.yml              # Runner pool + MinIO syncer sidecar
├── common-lib/                      # Shared DTOs, enums, events, JWT security, auto-config
├── config-service/                  # Spring Cloud Config Server (:8888)
├── discovery-service/               # Eureka Server (:8761)
├── api-gateway/                     # Spring Cloud Gateway + JWT filter
├── account-service/                 # Auth, plans, subscriptions, Stripe
├── workspace-service/               # Projects, members, files, Kafka consumer, K8s previews
└── intelligence-service/            # Spring AI streaming, chat persistence, saga producer
```

Each module follows the standard Maven layout (`pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`, `src/main/java`, `src/main/resources`, `src/test/java`) plus its own `.gitignore` and `.gitattributes`.

## Prerequisites

- **JDK 21** and Git (Maven is provided by each module's Maven Wrapper).
- **Docker** with Compose for local PostgreSQL/pgvector, MinIO, and Kafka.
- Access to the **external Git configuration repository** (`lovable-config-server`) with credentials supplying `GIT_URI`, `GIT_USERNAME`, and `GIT_PASSWORD`.
- Valid configuration values in that repository (or environment) for JWT, datasources, Kafka, MinIO, Stripe, and the OpenAI-compatible LLM endpoint.
- A **Kubernetes cluster** with the `lovable-local` namespace and a `lovable-proxy:latest` image only if you want to exercise preview deployment.

## Local Development Setup

All commands below are for **Windows PowerShell**, run from `D:\distributed-lovable`.

1. **Start local infrastructure** (PostgreSQL/pgvector on `9010`, MinIO on `9000`/`9001`, Kafka on `9092`/`29092`):

   ```powershell
   docker compose -f services.docker-compose.yml up -d
   ```

2. **Provide config-server Git credentials locally** (never commit them). `config-service` reads `GIT_URI`, `GIT_USERNAME`, and `GIT_PASSWORD` from its environment or an ignored local `.env` file:

   ```powershell
   $env:GIT_URI = "<your-config-repo-uri>"
   $env:GIT_USERNAME = "<your-config-username>"
   $env:GIT_PASSWORD = "<your-config-token>"
   ```

3. **Install the shared library** before building services that depend on it:

   ```powershell
   .\common-lib\mvnw.cmd -f common-lib\pom.xml clean install
   ```

4. **Start services in dependency order** — use one terminal per service, or launch background processes:

   ```powershell
   .\config-service\mvnw.cmd -f config-service\pom.xml spring-boot:run
   .\discovery-service\mvnw.cmd -f discovery-service\pom.xml spring-boot:run
   .\account-service\mvnw.cmd -f account-service\pom.xml spring-boot:run
   .\workspace-service\mvnw.cmd -f workspace-service\pom.xml spring-boot:run
   .\intelligence-service\mvnw.cmd -f intelligence-service\pom.xml spring-boot:run
   .\api-gateway\mvnw.cmd -f api-gateway\pom.xml spring-boot:run
   ```

   Verify the platform endpoints at `http://localhost:8888/actuator/health` (Config Server) and `http://localhost:8761` (Eureka dashboard). All other service ports and routes come from the external configuration repository.

## Environment Configuration

This repository intentionally contains **no application secrets**. The following names were verified in source; their values must be provided by `lovable-config-server` or the process environment.

| Name | Consumed by | Purpose |
|---|---|---|
| `GIT_URI`, `GIT_USERNAME`, `GIT_PASSWORD` | `config-service` | Git backend credentials for the configuration repository |
| `CONFIG_SERVER_URL` | `workspace-service` | Config Server URL override (default `http://localhost:8888`) |
| `CONFIG_SERVER-_URL` | `account-service`, `api-gateway`, `intelligence-service` | Config Server URL override as currently spelled in these modules |
| `jwt.secret-key` | `common-lib`, `api-gateway` | Shared HMAC-SHA signing/verification key |
| `spring.datasource.*` | `account-service`, `workspace-service`, `intelligence-service` | PostgreSQL connection settings |
| `spring.kafka.bootstrap-servers` | `workspace-service`, `intelligence-service` | Kafka broker address |
| `minio.url`, `minio.accessKey`, `minio.secretKey`, `minio.project-bucket` | `workspace-service` | MinIO connection and project bucket |
| `spring.data.redis.*` | `workspace-service` | Redis connection for preview routes |
| `stripe.api.key`, `stripe.webhook.secret`, `app.frontend.url` | `account-service` | Stripe Checkout, webhook verification, redirect URLs |
| `app.security.publicRoutes` | `api-gateway` | Ant-style patterns exempted from JWT validation |
| `spring.ai.openai.*` | `intelligence-service` | OpenAI-compatible model endpoint and API key |

Spring Cloud Gateway route definitions are also external to this repository. Note the inconsistent `CONFIG_SERVER-_URL` placeholder in three modules; set `CONFIG_SERVER_URL` in your environment for `workspace-service` and use the exact placeholder present in the other modules if overriding them locally.

## Running the Application

- **Development:** run each module via its own Maven Wrapper (`.\<module>\mvnw.cmd -f <module>\pom.xml spring-boot:run`) as shown above.
- **Package:** run `.\<module>\mvnw.cmd -f <module>\pom.xml clean package`. In `account-service`, `api-gateway`, `config-service`, `intelligence-service`, and `workspace-service`, the `jib-maven-plugin` is bound to the `package` phase and pushes images to `docker.io/siddheshkharade07/lovable-*`.
- **Container image only:** `.\<module>\mvnw.cmd -f <module>\pom.xml jib:build` (requires configured Docker registry authentication).
- **Tests:** every module currently includes only the Spring Initializr `@SpringBootTest contextLoads` stub; there are no unit or integration test suites yet.

## API Documentation

Paths below are **service-local** as declared by controllers. Public URL prefixes and gateway routes are defined in the external configuration repository and are not present here.

### Account Service

| Method | Path | Notes |
|---|---|---|
| `POST` | `/auth/signup` | Body `SignupRequest(name, username, password)`; returns `AuthResponse(token, userProfile)` |
| `POST` | `/auth/login` | Body `LoginRequest(username, password)`; returns `AuthResponse` |
| `GET` | `/auth/me` | **Partially implemented:** currently passes a hardcoded `userId = 1L`, and `UserServiceImpl.getProfile` returns `null` |
| `GET` | `/api/me/subscription` | Authenticated; returns `SubscriptionResponse` |
| `POST` | `/api/payments/checkout` | Body `CheckoutRequest(planId)`; returns `CheckoutResponse` |
| `POST` | `/api/payments/portal` | Returns `PortalResponse` |
| `POST` | `/webhooks/payment` | Stripe webhook; requires `Stripe-Signature` header |
| `GET` | `/internal/v1/users/{id}` | Internal `UserDto` lookup |
| `GET` | `/internal/v1/users/by-email?email=...` | Internal lookup used by Feign clients |
| `GET` | `/internal/v1/billing/current-plan` | Internal `PlanDto` lookup |

### Workspace Service

| Method | Path | Notes |
|---|---|---|
| `GET` | `/projects` | Summary list for the authenticated user |
| `GET` | `/projects/{id}` | Project summary (`@security.canViewProject`) |
| `POST` | `/projects` | Body `ProjectRequest(name)`; enforces plan project limit; returns `201` |
| `PATCH` | `/projects/{id}` | Body `ProjectRequest(name)` (`@security.canEditProject`) |
| `DELETE` | `/projects/{id}` | Soft delete (`@security.canDeleteProject`); returns `204` |
| `POST` | `/projects/{id}/deploy` | Claims runner pod and returns `DeployResponse` with preview URL |
| `GET`, `POST` | `/projects/{projectId}/members` | List / invite (`InviteMemberRequest(username, role)`) |
| `PATCH`, `DELETE` | `/projects/{projectId}/members/{memberId}` | Update role / remove member |
| `GET` | `/projects/{projectId}/files` | Returns `FileTreeDto` |
| `GET` | `/projects/{projectId}/files/content?path=...` | File content from MinIO |
| `GET` | `/internal/v1/projects/{projectId}/files/tree` | Internal Feign endpoint (requires JWT) |
| `GET` | `/internal/v1/projects/{projectId}/files/content?path=...` | Internal Feign endpoint (requires JWT) |
| `GET` | `/internal/v1/projects/{projectId}/permissions/check?permission=...` | Permission check delegated to `ProjectService.hasPermission` |

### Intelligence Service

| Method | Path | Notes |
|---|---|---|
| `POST` | `/chat/stream` | Body `ChatRequest(message, projectId)`; `produces = text/event-stream`; `@security.canEditProject` |
| `GET` | `/chat/projects/{projectId}` | Chat history (`List<ChatResponse>`) for the authenticated user |

Example SSE request (replace the host and token with values from your external gateway configuration):

```powershell
curl.exe -N -X POST "http://localhost:8080/chat/stream" `
  -H "Authorization: Bearer <jwt>" `
  -H "Content-Type: application/json" `
  -d '{"message":"Create a landing page","projectId":1}'
```

`curl.exe` invokes native curl so that `-N` (unbuffered SSE streaming) is not intercepted by the PowerShell `curl` alias.

## Docker and Kubernetes Deployment

**Local infrastructure** ([services.docker-compose.yml](services.docker-compose.yml)) provisions only backing services — application containers are built with Jib:

| Service | Host ports |
|---|---|
| `pgvector` (PostgreSQL + pgvector) | `9010:5432` |
| `minio` (API / Console) | `9000:9000`, `9001:9001` |
| `kafka` (KRaft broker) | `9092:9092`, `29092:29092` |

**Kubernetes manifests** ([k8s/infra.yml](k8s/infra.yml), [k8s/lovable-proxy.yml](k8s/lovable-proxy.yml), [k8s/policy.yml](k8s/policy.yml), [k8s/runner-pods.yml](k8s/runner-pods.yml)) target the `lovable-local` namespace:

- `infra.yml` creates the namespace, a `minio-service` ExternalName pointing at `host.docker.internal`, and a `redis-server` Deployment with `redis-service` (ClusterIP `:6379`).
- `runner-pods.yml` creates `runner-pool` with two idle pods running the Vite runner and `mc` syncer sidecar.
- `lovable-proxy.yml` deploys `lovable-proxy:latest` with `REDIS_URL=redis://redis-service:6379` behind a LoadBalancer on port `80`.
- `policy.yml` isolates `status: busy` pods, allowing ingress only from `app: lovable-proxy` on TCP `5173`.

```powershell
kubectl apply -f k8s\infra.yml
kubectl apply -f k8s\runner-pods.yml
kubectl apply -f k8s\lovable-proxy.yml
kubectl apply -f k8s\policy.yml
```

Preview deployment assumptions to review before using in another environment: the namespace `lovable-local`, the proxy port `8090`, the preview domain pattern `project-<id>.app.domain.com`, and the `lovable-proxy:latest` image are currently hardcoded in `KubernetesDeploymentServiceImpl` / `lovable-proxy.yml`.

## Future Enhancements

No formal product roadmap is tracked in this repository. The following are **observed gaps rather than committed plans**, listed to clarify what is not yet implemented:

- `GET /auth/me` needs to resolve the authenticated user ID instead of the hardcoded `1L` placeholder; `UserServiceImpl.getProfile` needs a real implementation.
- Spring Cloud Gateway routes, `server.servlet.context-path` values, and public-route lists are maintained outside this repository; no route definitions exist here.
- The `@SpringBootTest` suites are stubs; automated unit and integration coverage is not yet present.
- Hardcoded local credentials in Docker Compose and Kubernetes manifests should be externalized to secret management, and the preview domain/proxy port should be configurable.
- `intelligence-service` declares a compile dependency on `account-service` that is not used by any source file.
