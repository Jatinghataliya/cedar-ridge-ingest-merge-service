# Cedar Ridge Ingest and Merge Service

Spring Boot API for importing Cedar Ridge member snapshots and recent claims into tenant-scoped golden member records, reconciling quality gaps, and supporting care-manager outreach.

## Architecture

The application is a modular monolith. `member` owns member search and golden records; `identity` resolves the tenant-scoped vendor identifier; `merge` applies non-destructive updates; `ingestion` validates files and tracks idempotent batches; `claim` and `qualitygap` own claim history and gap state; `worklist` calculates outreach priority; `contactoutcome` records outreach; `tenant` resolves and scopes requests. Controllers use DTOs and application services. PostgreSQL constraints enforce tenant-consistent foreign keys and business uniqueness.

## Technology

- Java 21, Spring Boot 3.5, Maven
- PostgreSQL 16, Spring Data JPA, Flyway
- Spring Web, Validation, Security, Actuator
- JUnit 5, Mockito, Testcontainers
- Docker and Docker Compose

## Database

Flyway creates tenant, member, member quality gap, claim, ingestion batch, and contact outcome tables. Tenant-scoped uniqueness keys prevent duplicate members, claims, batches, and outcomes. Composite foreign keys prevent a record from pointing at another tenant's member. Checks constrain status and measure values. The `member` table stores source system and source update time for merge provenance.

```mermaid
erDiagram
    TENANT ||--o{ MEMBER : owns
    TENANT ||--o{ INGESTION_BATCH : tracks
    MEMBER ||--o{ MEMBER_QUALITY_GAP : has
    MEMBER ||--o{ CLAIM : receives
    MEMBER ||--o{ CONTACT_OUTCOME : records
    TENANT ||--o{ MEMBER_QUALITY_GAP : scopes
    TENANT ||--o{ CLAIM : scopes
    TENANT ||--o{ CONTACT_OUTCOME : scopes
```

## Local setup

Requirements: JDK 21+, Maven 3.9+, Docker.

```powershell
$env:SPRING_PROFILES_ACTIVE = "local"
$env:JAVA_TOOL_OPTIONS = "-Duser.timezone=UTC"
$env:DB_URL = "jdbc:postgresql://localhost:5432/cedarridge"
$env:DB_USERNAME = "cedarridge"
$env:DB_PASSWORD = "set-a-local-password"
mvn spring-boot:run
```

For the seeded local tenant, send `X-Tenant-Key: dev-local-key` or `Authorization: Bearer dev-local-key`. The local profile restores the seeded local key hash and also permits omitting the header for local development. The database stores only the SHA-256 hash. Use the local profile when first creating a development database; production migrations replace the seed key with a non-routable random hash.

## Docker Compose

Set `DB_PASSWORD` in the environment before starting Compose; the Compose fallback and active `local` profile are only for local development.

```powershell
$env:DB_PASSWORD = "set-a-local-password"
docker compose up --build
```

Flyway migrates the database on startup. The API listens on port 8080. Health and readiness are exposed at `/actuator/health` and `/actuator/health/readiness`.

## Ingestion

Upload a JSON file using `POST /api/v1/ingestion/members` or `POST /api/v1/ingestion/claims` as multipart form field `file`. Each member page is a separately idempotent upload; uploading one page does not imply snapshot completion.

## API

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/v1/ingestion/members` | Upload one paginated member snapshot file |
| POST | `/api/v1/ingestion/claims` | Upload recent claims |
| GET | `/api/v1/members/{mbrId}` | Retrieve a tenant-scoped golden record and gaps |
| GET | `/api/v1/members` | Filter and page members |
| GET | `/api/v1/worklist` | Page outreach candidates by priority |
| POST | `/api/v1/outcomes` | Persist an idempotent contact outcome |
| GET | `/api/v1/admin/ingestion-summary` | Tenant-scoped operational counts |
| GET | `/actuator/health` | Health and readiness groups |

Member search accepts `mbrId`, `firstName`, `lastName`, `riskLevel`, `enrollmentStatus`, `careManager`, and `measureCode`; `page` is zero-based, `size` is 1–100, and `sort` accepts Spring format such as `sort=lastName,asc`. List responses omit names, phone, and birth year. Sortable fields are allow-listed.

The worklist accepts `careManager`, `riskLevel`, `measureCode`, `enrollmentStatus`, `page`, and `size`. Priority is risk weight (Very High 400, High 300, Moderate 200, Low 100), plus 25 per open gap, 10 for no previous contact, or 5 when contact is over 30 days old. These are implementation assumptions, not clinical guidance. Candidates who are deceased or opted out are excluded; phone/SMS preferences determine eligible channels.

Contact outcomes accept `mbrId`, `idempotencyKey`, `channel` (`PHONE` or `SMS`), `outcome` (`REACHED`, `WRONG_NUMBER`, `VOICEMAIL`, `NO_ANSWER`), and ISO-8601 `occurredAt`. New outcomes return 201; a repeated key returns 200 with `DUPLICATE`.

### Request and response examples

```http
GET /api/v1/members?firstName=Alex&riskLevel=High&page=0&size=10&sort=lastName,asc
X-Tenant-Key: dev-local-key
```

The paginated result contains `content`, `totalElements`, `totalPages`, `number`, and `size`. Each member list item contains only `mbrId`, `riskLevel`, `careManager`, and `enrollmentStatus`.

```http
POST /api/v1/outcomes
Content-Type: application/json
X-Tenant-Key: dev-local-key

{
  "mbrId": "SYN-M-000001",
  "idempotencyKey": "outcome-request-001",
  "channel": "PHONE",
  "outcome": "REACHED",
  "occurredAt": "2026-12-20T10:00:00Z"
}
```

First acceptance returns `201 {"status":"ACCEPTED"}`; a repeated tenant-scoped key returns `200 {"status":"DUPLICATE"}`.

## Tests

```powershell
mvn test
```

PostgreSQL integration tests use Testcontainers and are skipped if a usable Docker environment is unavailable.

## Deployment

Build a container with `docker build -t cedar-ridge-ingest-merge-service .`. In production, activate `SPRING_PROFILES_ACTIVE=prod` and supply `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `SERVER_PORT`, and `SEED_TENANT_API_KEY_HASH` through the deployment platform's secret manager. The seed-key hash must be the SHA-256 hex digest of the API key used for the seeded tenant; alternatively, provision tenant API key hashes through a trusted operational process. Do not use the development tenant key or Compose password in production. Run PostgreSQL with backups, TLS, restricted network access, and an operational Flyway migration policy. Readiness is available through the Actuator readiness group.

## Assumptions and limitations

- `mbr_id` is the authoritative deterministic identity for each tenant. Matching does not infer identity from names, birth year, or phone.
- Claims do not contain source claim IDs; SHA-256 is generated from the canonical member/code/service date/received date/note tuple.
- Ingestion records are isolated in their own transactions. A malformed record is counted as failed while independent rows can commit.
- The priority formula is demonstrative and must be approved by business/clinical stakeholders before operational use.
- Tenant API key provisioning/rotation is an operational responsibility; no public tenant-administration endpoint is provided.
- Current search uses offset pagination. Keyset paging and asynchronous ingestion are future scale improvements.

## Future scalability

See [ARCHITECTURE.md](./ARCHITECTURE.md) for a concise scale-out path, including partitioning, bulk ingestion, queues, and backpressure.
