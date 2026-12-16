# Component Map: `spring-petclinic-microservices`

- **Repository**: [`nandu-cog-demos/spring-petclinic-microservices`](https://github.com/nandu-cog-demos/spring-petclinic-microservices)
- **Base branch**: `sdd-demo-setup`
- **Inspected commit SHA**: `320e267289790eb1969b75505ea054509ad10042`
- **DeepWiki index**: [Overview & wiki](https://devin-gtm.devinenterprise.com/wiki/nandu-cog-demos/spring-petclinic-microservices) · [Ask trace (NO-458)](https://devin-gtm.devinenterprise.com/search/api_c3fc18b8-f5aa-4449-8317-ed7a1987c7fc)
- **Maven reactor**: [`pom.xml:18-27`](https://github.com/nandu-cog-demos/spring-petclinic-microservices/blob/320e267289790eb1969b75505ea054509ad10042/pom.xml#L18-L27) (8 modules, Spring Boot 4.2.0, Spring Cloud 2026.0.0, JDK 17)

## 1. Module Taxonomy (Existing Baseline)

| Group | Module | Responsibility | Data Ownership | Key Evidence |
| --- | --- | --- | --- | --- |
| Edge / BFF & SPA | `spring-petclinic-api-gateway` | Spring Cloud Gateway (WebFlux) routing, `/api/gateway/**` BFF composition, Vue 3 SPA | None (DTOs only) | `application.yml:22-47`, `ApiGatewayController.java:36-83`, `router.js:12-48` |
| Domain Service | `spring-petclinic-customers-service` | Owner, Pet, and PetType CRUD REST APIs | `owners`, `pets`, `types` | `OwnerResource.java:39-92`, `PetResource.java:36-100` |
| Domain Service | `spring-petclinic-vets-service` | Veterinarian & specialty read API (`@Cacheable("vets")`) | `vets`, `specialties`, `vet_specialties` | `VetResource.java:34-48`, `Vet.java:36-55` |
| Domain Service | `spring-petclinic-visits-service` | Pet visit creation and query REST APIs | `visits` (`pet_id` scalar ref) | `VisitResource.java:44-82`, `Visit.java:31-50`, `db/hsqldb/schema.sql:3-10` |
| Domain Service | `spring-petclinic-genai-service` | LLM chat assistant & RAG vector store | In-memory `SimpleVectorStore` (no JPA tables) | `VectorStoreController.java:36-91`, `AIDataProvider.java:27-93` |
| Platform | `spring-petclinic-config-server` | Centralized Spring Cloud Config server (port 8888) | External Git/native config | `application.yml:1-16` |
| Platform | `spring-petclinic-discovery-server` | Netflix Eureka service registry | In-memory instance registry | `application.yml:1-21` |
| Platform | `spring-petclinic-admin-server` | Spring Boot Admin monitoring UI | None | `application.yml:1-29` |

## 2. Directed Routes, Service Calls & Contracts (Existing)

### Gateway Proxy Routes (`spring-petclinic-api-gateway/src/main/resources/application.yml:12-47`)
Default filters: `CircuitBreaker` (`defaultCircuitBreaker`, fallback `/fallback`) and `Retry` (1 retry on `POST` `503 SERVICE_UNAVAILABLE`).

| Public Path | Target Service | Filter | Downstream Controller |
| --- | --- | --- | --- |
| `/api/customer/**` | `lb://customers-service` | `StripPrefix=2` | `OwnerResource` (`/owners`), `PetResource` (`/petTypes`, `/owners/*/pets/**`) |
| `/api/vet/**` | `lb://vets-service` | `StripPrefix=2` | `VetResource` (`GET /vets`) |
| `/api/visit/**` | `lb://visits-service` | `StripPrefix=2` | `VisitResource` (`POST/GET /owners/*/pets/{petId}/visits`, `GET /pets/visits`) |
| `/api/genai/**` | `lb://genai-service` | `StripPrefix=2`, `genaiCircuitBreaker` | `PetclinicChatClient` (`POST /chatclient`) |

### Gateway Composition & Inter-Service Calls

```text
Vue SPA (api-gateway static/)
  ├── GET  /api/customer/owners                     ──> customers-service: GET /owners
  ├── GET  /api/gateway/owners/{ownerId}            ──> ApiGatewayController.getOwnerDetails (line 54-66)
  │     ├── WebClient GET http://customers-service/owners/{ownerId}  (CustomersServiceClient)
  │     └── WebClient GET http://visits-service/pets/visits?petId=.. (VisitsServiceClient:42-48, CB fallback -> empty)
  ├── GET  /api/visit/owners/{o}/pets/{p}/visits    ──> visits-service: VisitResource.read (line 67-70)
  ├── POST /api/visit/owners/{o}/pets/{p}/visits    ──> visits-service: VisitResource.create (line 56-65)
  ├── GET  /api/vet/vets                            ──> vets-service: VetResource.showResourcesVetList (line 44-48)
  └── POST /api/genai/chatclient                    ──> genai-service

genai-service (runtime / startup)
  ├── Startup: WebClient GET http://vets-service/vets (VectorStoreController:66-72, only if vectorstore.json absent)
  └── Tools:   RestClient GET/POST customers-service/owners, /owners/{id}/pets (AIDataProvider:42-86)
```

### Existing Visit & Vet Contracts
- **`visits-service` `Visit` entity** (`Visit.java:31-50`, `hsqldb/schema.sql:3-10`, `mysql/schema.sql:5-11`): `id`, `pet_id` (NOT NULL), `visit_date` (`yyyy-MM-dd`), `description` (max 8192). No `vet_id` column or field exists today.
- **`visits-service` seed data** (`hsqldb/data.sql:1-4`, `mysql/data.sql:1-4`): 4 historical visits (2008–2013) with no vet assignment.
- **`vets-service` `Vet` entity** (`Vet.java:36-55`, `hsqldb/data.sql:1-16`): 6 seeded vets (IDs 1–6) with specialties (`radiology`, `surgery`, `dentistry`). `GET /vets` is `@Cacheable("vets")`.
- **`api-gateway` `VisitDetails` DTO** (`VisitDetails.java:21-26`): `(Integer id, Integer petId, String date, String description)`.
- **Vue SPA pages**:
  - `VisitsPage.js:10-95`: loads pet visits (`GET /api/visit/owners/{o}/pets/{p}/visits`), submits `{ date, description }` via `POST`, redirects to `/owners/details/{ownerId}`.
  - `VetsPage.js:6-45`: loads `GET /api/vet/vets`, renders Name and Specialties only.
  - `OwnerDetailsPage.js:8-102`: loads `GET /api/gateway/owners/{ownerId}`, renders pet details and `pet.visits` (`date`, `description`).

## 3. Proposed Work for NO-458 (Separate from Existing Baseline)

> Story **NO-458**: *Pick a veterinarian when booking a visit and see upcoming visits*

- **`spring-petclinic-visits-service` (Direct)**:
  - Add nullable `vet_id` column to `visits` schema (HSQLDB + MySQL) and nullable `Integer vetId` to `Visit` (backward-compatible with existing rows where `vet_id` is `NULL`).
  - Add repository query + `GET /vets/visits?vetId=...&from=YYYY-MM-DD` endpoint returning upcoming visits (`date >= from`, ordered by date ascending) filtered to the requested vet IDs.
- **`spring-petclinic-api-gateway` (Direct)**:
  - Extend `VisitDetails` DTO with nullable `Integer vetId`.
  - Add `VetsServiceClient` and `VisitsServiceClient.getUpcomingVisitsForVets(...)`, plus `GET /api/gateway/vets` composition endpoint with Resilience4j circuit-breaker fallback (mirroring `getOwnerDetails`).
  - Update `VisitsPage.js` to fetch `/api/vet/vets`, let the owner select a veterinarian, submit `vetId`, and display vet info in visit history (preserving visits with `vetId == null`).
  - Update `VetsPage.js` to load `GET /api/gateway/vets` and display each veterinarian's upcoming visits with an explicit empty state.
- **Unchanged modules**: `vets-service` (reused read-only via `GET /vets`), `customers-service` (downstream verification only), `discovery-server`, `config-server`, `genai-service`, `admin-server`.
