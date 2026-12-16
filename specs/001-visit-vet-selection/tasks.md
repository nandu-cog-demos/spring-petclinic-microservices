# Tasks: Pick a Veterinarian When Booking a Visit & See Upcoming Visits

**Input**: [Spec](spec.md), [plan](plan.md), and [`contracts/`](contracts/) (approved at `eb5bf41db5f4b9bbad3404c06968d066d64346c5`).

**Format**: `[ID] [P?] [USn] Description with path and verification`. Use `[P]` only for tasks without ordering dependencies or overlapping edits.

## Phase 1: Backend Services (Parallel)

- [ ] **T001** `[P]` `[US1][US2][US3]` Add nullable `vet_id` persistence and `GET /vets/visits` upcoming-visits query in `spring-petclinic-visits-service`
  - **Branch**: `devin/no-458-t001-visits-service` (from `001-visit-vet-selection`; PR into `001-visit-vet-selection`)
  - **Exact paths**:
    - `spring-petclinic-visits-service/src/main/resources/db/hsqldb/schema.sql`
    - `spring-petclinic-visits-service/src/main/resources/db/hsqldb/data.sql`
    - `spring-petclinic-visits-service/src/main/resources/db/mysql/schema.sql`
    - `spring-petclinic-visits-service/src/main/resources/db/mysql/data.sql`
    - `spring-petclinic-visits-service/src/main/java/org/springframework/samples/petclinic/visits/model/Visit.java`
    - `spring-petclinic-visits-service/src/main/java/org/springframework/samples/petclinic/visits/model/VisitRepository.java`
    - `spring-petclinic-visits-service/src/main/java/org/springframework/samples/petclinic/visits/web/VisitResource.java`
    - `spring-petclinic-visits-service/src/test/java/org/springframework/samples/petclinic/visits/web/VisitResourceTest.java`
  - **Verification**: `./mvnw -pl spring-petclinic-visits-service test`

- [ ] **T002** `[P]` `[US1][US2][US3]` Extend `VisitDetails` with `vetId` and add `GET /api/gateway/vets` composition with Resilience4j fallback in `spring-petclinic-api-gateway`
  - **Branch**: `devin/no-458-t002-gateway-bff` (from `001-visit-vet-selection`; PR into `001-visit-vet-selection`)
  - **Exact paths**:
    - `spring-petclinic-api-gateway/src/main/java/org/springframework/samples/petclinic/api/dto/VisitDetails.java`
    - `spring-petclinic-api-gateway/src/main/java/org/springframework/samples/petclinic/api/dto/VetDetails.java`
    - `spring-petclinic-api-gateway/src/main/java/org/springframework/samples/petclinic/api/dto/SpecialtyDetails.java`
    - `spring-petclinic-api-gateway/src/main/java/org/springframework/samples/petclinic/api/application/VetsServiceClient.java`
    - `spring-petclinic-api-gateway/src/main/java/org/springframework/samples/petclinic/api/application/VisitsServiceClient.java`
    - `spring-petclinic-api-gateway/src/main/java/org/springframework/samples/petclinic/api/boundary/web/ApiGatewayController.java`
    - `spring-petclinic-api-gateway/src/test/java/org/springframework/samples/petclinic/api/boundary/web/ApiGatewayControllerTest.java`
    - `spring-petclinic-api-gateway/src/test/java/org/springframework/samples/petclinic/api/application/VisitsServiceClientIntegrationTest.java`
  - **Verification**: `./mvnw -pl spring-petclinic-api-gateway test`, plus downstream `./mvnw -pl spring-petclinic-customers-service test` and read-only `./mvnw -pl spring-petclinic-vets-service test`

## Phase 2: Frontend Vue SPA & End-to-End Verification (Dependent)

- [ ] **T003** `[US1][US2][US3]` Add required veterinarian selector to `VisitsPage.js` and upcoming visits + empty state to `VetsPage.js` in `spring-petclinic-api-gateway` (depends on T002; full E2E also depends on T001)
  - **Branch**: `devin/no-458-t003-spa-ui` (stacked on `devin/no-458-t002-gateway-bff`; PR into `devin/no-458-t002-gateway-bff`)
  - **Exact paths**:
    - `spring-petclinic-api-gateway/src/main/resources/static/scripts/pages/VisitsPage.js`
    - `spring-petclinic-api-gateway/src/main/resources/static/scripts/pages/VetsPage.js`
  - **Verification**: `./mvnw -pl spring-petclinic-api-gateway test`, downstream `./mvnw -pl spring-petclinic-customers-service test`, read-only `./mvnw -pl spring-petclinic-vets-service test`, plus full running-app browser test via `testing_agent` (gateway + discovery + config + customers + vets + T001 visits-service) with screenshots and recording.

## Dependencies & Execution Order

- **Parallel group 1**: **T001** (Child Devin 1) and **T002** (Child Devin 2) start simultaneously off `001-visit-vet-selection`; zero overlapping files.
- **Sequential chain**: **T003** stacks on **T002** in Child Devin 2 and runs full browser E2E verification once T001's `visits-service` branch is available.
- **PR rule**: One reviewable PR per task (3 PRs total), never merged.
