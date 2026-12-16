# Impact Radius: NO-458 — Pick a Veterinarian When Booking a Visit & See Upcoming Visits

- **Jira Story**: `NO-458` — *[PETCLINIC] Pick a veterinarian when booking a visit and see upcoming visits*
- **Base commit SHA**: `320e267289790eb1969b75505ea054509ad10042` (`sdd-demo-setup`)
- **Component map**: [`specs/000-component-map.md`](../000-component-map.md)
- **Summary**: **2 Direct** (`visits-service`, `api-gateway`), **1 Downstream** (`customers-service`), **3 Read-only** (`vets-service`, `discovery-server`, `config-server`), **2 Untouched** (`genai-service`, `admin-server`).

## Call & Dependency Trace (Entry Point -> Storage -> Callers)

1. **Booking a visit (write path)**:
   - Entry: Vue SPA `VisitsPage.js` (`/owners/:ownerId/pets/:petId/visits`) fetches `GET /api/vet/vets` (Read-only `vets-service`) and `GET /api/visit/owners/{ownerId}/pets/{petId}/visits`, then submits `{ date, description, vetId }` via `POST /api/visit/owners/{ownerId}/pets/{petId}/visits`.
   - Routing: `api-gateway` proxies `/api/visit/**` (`application.yml:29-34`, `StripPrefix=2`) to `visits-service` (`VisitResource.create`, `VisitResource.java:56-65`).
   - Storage: `visits-service` persists nullable `vet_id` on `visits` (`Visit.java:31-50`, `hsqldb/schema.sql:3-10`, `mysql/schema.sql:5-11`). Existing rows remain `vet_id = NULL`.
2. **Viewing upcoming visits per vet (read path)**:
   - Entry: Vue SPA `VetsPage.js` (`/vets`) calls `GET /api/gateway/vets` on `api-gateway` (`ApiGatewayController`).
   - Composition: `ApiGatewayController` calls `VetsServiceClient` (`GET http://vets-service/vets`, Read-only) and `VisitsServiceClient` (`GET http://visits-service/vets/visits?vetId=...&from=YYYY-MM-DD`, Resilience4j fallback to empty list), returning vets with their upcoming visits (`date >= today`) sorted ascending.
3. **Backward-compatible pet visit history (regression path)**:
   - `OwnerDetailsPage.js` calls `GET /api/gateway/owners/{ownerId}` -> `customers-service` (`GET /owners/{ownerId}`, Downstream) + `visits-service` (`GET /pets/visits?petId=...`). Visits saved with `vetId = null` still render in `pet.visits` and `VisitsPage.js`.
4. **Build vs runtime dependencies**:
   - All 8 modules share only the root Maven parent POM (`pom.xml:18-27`); there are **no** inter-module Maven compile dependencies. All cross-module coupling is runtime HTTP via Eureka (`lb://<service>`).

## Module Classification

| Module | Classification | Reason | Verified Evidence (`320e267`) | Tests to Run |
| --- | --- | --- | --- | --- |
| `spring-petclinic-visits-service` | **Direct** | Owns `visits` table and API. Add nullable `vet_id` column/field, repository query for upcoming visits by vet IDs, and `GET /vets/visits` endpoint. | `Visit.java:31-50`, `VisitRepository.java:33-38`, `VisitResource.java:56-82`, `db/hsqldb/schema.sql:3-10`, `db/mysql/schema.sql:5-11` | `./mvnw -pl spring-petclinic-visits-service test` |
| `spring-petclinic-api-gateway` | **Direct** | Hosts BFF composition and Vue SPA. Add `vetId` to `VisitDetails`, add `VetsServiceClient`, `VisitsServiceClient.getUpcomingVisitsForVets`, `GET /api/gateway/vets`, and update `VisitsPage.js` & `VetsPage.js`. | `ApiGatewayController.java:54-82`, `VisitsServiceClient.java:42-48`, `VisitDetails.java:21-26`, `VisitsPage.js:17-91`, `VetsPage.js:6-45`, `OwnerDetailsPage.js:72-94` | `./mvnw -pl spring-petclinic-api-gateway test` |
| `spring-petclinic-customers-service` | **Downstream** | Participates in `GET /api/gateway/owners/{ownerId}` aggregation with `visits-service`; no code edits, verify owner/pet/visit history flow has no regression. | `OwnerResource.java:67-70`, `PetResource.java:89-93`, `ApiGatewayController.java:54-66` | `./mvnw -pl spring-petclinic-customers-service test` |
| `spring-petclinic-vets-service` | **Read-only** | Existing `GET /vets` (`@Cacheable("vets")`) is reused without edits by `VisitsPage.js` (dropdown) and `ApiGatewayController` (`/api/gateway/vets`). | `VetResource.java:34-48`, `Vet.java:36-55`, `db/hsqldb/data.sql:1-16` | `./mvnw -pl spring-petclinic-vets-service test` |
| `spring-petclinic-discovery-server` | **Read-only** | Eureka registry resolves `lb://vets-service`, `lb://visits-service`, and `lb://customers-service` at runtime; no edits. | `discovery-server/src/main/resources/application.yml:1-21`, `api-gateway/src/main/resources/application.yml:23-40` | None (runtime platform only) |
| `spring-petclinic-config-server` | **Read-only** | Supplies externalized Spring Cloud Config on port 8888 when running the stack locally; no edits. | `config-server/src/main/resources/application.yml:1-16` | None (runtime platform only) |
| `spring-petclinic-genai-service` | **Untouched** | Chat/RAG service; only reads `vets-service` at startup (`VectorStoreController.java:66-72`) and calls `customers-service`. Does not call `visits-service`; `GET /vets` contract is unchanged. | `VectorStoreController.java:66-72`, `AIDataProvider.java:42-91`, `genai/dto/VisitDetails.java:23-28` | None |
| `spring-petclinic-admin-server` | **Untouched** | Spring Boot Admin monitoring UI; completely outside the visit-booking and Vets-page request paths. | `admin-server/src/main/resources/application.yml:1-29` | None |
