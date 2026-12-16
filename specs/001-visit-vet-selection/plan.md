# Implementation Plan: Pick a Veterinarian When Booking a Visit & See Upcoming Visits

**Branch**: `001-visit-vet-selection` · **Spec**: [Feature spec](spec.md) · **Jira**: `NO-458`

## Summary

Extend `visits-service` with a nullable `vet_id` column and a batch upcoming-visits query endpoint (`GET /vets/visits?vetId=...&from=YYYY-MM-DD`), compose vets with their upcoming visits in `api-gateway` (`GET /api/gateway/vets` with Resilience4j fallback), and update the Vue 3 SPA (`VisitsPage.js`, `VetsPage.js`) so owners pick a vet when booking and see each vet's upcoming visits on the Vets page.

**Settled stakeholder decisions (Teams thread `1797402323330`):**
- **Q1**: Veterinarian selection is **required** on the `VisitsPage.js` UI form; `vetId` remains optional/nullable in `visits-service` REST API for backward compatibility.
- **Q2**: Upcoming visits include today (`date >= today`), sorted by `visit_date ASC, id ASC`.
- **Q3**: `VetsPage.js` shows date and description only (keeping `customers-service` out of the Vets query); `VisitsPage.js` Previous Visits shows the veterinarian name (or `—` for legacy unassigned visits).

**Key design calls (4):**
1. **Scalar nullable `vet_id` in `visits-service`** — mirrors existing `pet_id` decoupling; preserves all legacy rows (`vet_id = NULL`) with zero cross-service DB coupling.
2. **Gateway composition (`GET /api/gateway/vets`) instead of modifying `vets-service`** — keeps `vets-service` read-only and `@Cacheable("vets")` pure, and mirrors `ApiGatewayController.getOwnerDetails` with a Resilience4j circuit breaker fallback.
3. **Batch query `GET /vets/visits?vetId=1,2,...&from=YYYY-MM-DD`** — mirrors `GET /pets/visits?petId=...`, avoiding N+1 HTTP calls from the gateway.
4. **Calendar-date `from` boundary (`visit_date >= today`, inclusive)** — today's visits appear as upcoming; yesterday and earlier are excluded.

## Technical Context

- **Runtime**: JDK 17, Spring Boot 4.2.0, Spring Cloud 2026.0.0, Vue 3 (ESM static scripts in `api-gateway`).
- **Direct modules & test commands** (from `AGENTS.md`):
  - `spring-petclinic-visits-service`: `./mvnw -pl spring-petclinic-visits-service test`
  - `spring-petclinic-api-gateway`: `./mvnw -pl spring-petclinic-api-gateway test`
- **Downstream / Read-only verification commands**:
  - `spring-petclinic-customers-service` (Downstream): `./mvnw -pl spring-petclinic-customers-service test`
  - `spring-petclinic-vets-service` (Read-only): `./mvnw -pl spring-petclinic-vets-service test`
- **Storage & compatibility**: HSQLDB (local default) and MySQL schemas both receive nullable `vet_id`. Existing `data.sql` rows stay unassigned (`vet_id = NULL`) by using explicit column lists or `NULL` value so legacy visits remain backward compatible.

## Constitution Check

1. **Evidence first**: DeepWiki taxonomy/trace verified against source at commit `320e267289790eb1969b75505ea054509ad10042` and committed in [`specs/000-component-map.md`](../000-component-map.md).
2. **Design before code**: Impact radius, spec, plan, and contracts published on `001-visit-vet-selection`. **Teams approval**: Approved by Nandu Narayanan on 2026-12-15 at revision `eb5bf41db5f4b9bbad3404c06968d066d64346c5` in `COG-GTM › nandu-teams` (team `20ffc60a-db5d-48d3-aab2-200c66d8eba4`, channel `19:e2c06c937b8f415591a2b2d48d2dc42c@thread.tacv2`, thread `1797402323330`, approval message `1797402522848`).
3. **Small, tested changes**: Split into focused PRs per task (`visits-service` backend, `api-gateway` BFF, Vue SPA UI) with module test runs and testing-agent browser verification. Never merge demo PRs.

## Project Structure

- **Documentation**: `specs/001-visit-vet-selection/{impact-radius.md, impact-radius.html, spec.md, plan.md, contracts/, tasks.md}`.
- **Source Code** (scoped strictly to Direct modules in [impact radius](impact-radius.md)):
  - **`spring-petclinic-visits-service`**:
    - `src/main/resources/db/hsqldb/schema.sql` & `data.sql` — add nullable `vet_id INTEGER` + `CREATE INDEX visits_vet_id ON visits (vet_id)`; keep seed rows with `NULL` `vet_id`.
    - `src/main/resources/db/mysql/schema.sql` & `data.sql` — add nullable `vet_id INT(4) UNSIGNED`; keep seed rows with `NULL` `vet_id`.
    - `src/main/java/.../visits/model/Visit.java` — add `@Min(1) @Column(name = "vet_id") private Integer vetId;` + getter/setter + `VisitBuilder.vetId(Integer)`.
    - `src/main/java/.../visits/model/VisitRepository.java` — add `findByVetIdInAndDateGreaterThanEqualOrderByDateAscIdAsc(Collection<Integer> vetIds, Date fromDate)`.
    - `src/main/java/.../visits/web/VisitResource.java` — add `GET /vets/visits` (`vetId` list, optional `from` `yyyy-MM-dd` defaulting to start of today).
    - `src/test/java/.../visits/web/VisitResourceTest.java` — add tests for creating visits with/without `vetId`, invalid `vetId`, and `GET /vets/visits` upcoming filtering.
  - **`spring-petclinic-api-gateway`**:
    - `src/main/java/.../api/dto/VisitDetails.java` — add nullable `Integer vetId` (with 4-arg convenience constructor or updated callers).
    - `src/main/java/.../api/dto/VetDetails.java` & `SpecialtyDetails.java` (new) — DTOs for vet + `List<VisitDetails> upcomingVisits`.
    - `src/main/java/.../api/application/VetsServiceClient.java` (new) — WebClient `GET http://vets-service/vets`.
    - `src/main/java/.../api/application/VisitsServiceClient.java` — add `getUpcomingVisitsForVets(List<Integer> vetIds, LocalDate fromDate)`.
    - `src/main/java/.../api/boundary/web/ApiGatewayController.java` — add `GET /api/gateway/vets` with Resilience4j circuit breaker `"getVets"` fallback to empty upcoming visits.
    - `src/main/resources/static/scripts/pages/VisitsPage.js` — fetch `/api/vet/vets`, add Veterinarian `<select>` input, submit `vetId`, show vet name (or `—`) in Previous Visits.
    - `src/main/resources/static/scripts/pages/VetsPage.js` — fetch `/api/gateway/vets`, add Upcoming Visits column with `No upcoming visits` empty state.
    - `src/test/java/.../api/boundary/web/ApiGatewayControllerTest.java` & `src/test/java/.../api/application/VisitsServiceClientIntegrationTest.java` — add tests for `/api/gateway/vets` (happy path + fallback), `getUpcomingVisitsForVets`, and `vetId` serialization.
- **Contracts**:
  - [`contracts/visits-api.md`](contracts/visits-api.md) — `visits` schema and `visits-service` REST contracts (`POST /owners/*/pets/{petId}/visits`, `GET /vets/visits`, backward compatibility for `vetId: null`).
  - [`contracts/gateway-vets-api.md`](contracts/gateway-vets-api.md) — `GET /api/gateway/vets` composition contract, fallback behavior, and `VisitDetails` DTO extension.
