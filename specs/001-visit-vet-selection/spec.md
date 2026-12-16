# Feature Specification: Pick a Veterinarian When Booking a Visit & See Upcoming Visits

**Feature Branch**: `001-visit-vet-selection` · **Jira**: `NO-458` · **Status**: Ready for Approval

## Impact radius

See [`impact-radius.md`](impact-radius.md) and [`impact-radius.html`](impact-radius.html) (inspected SHA `320e267289790eb1969b75505ea054509ad10042`).

| Module | Direct change / Downstream-affected / Read-only / Untouched | Reason and file:line evidence |
| --- | --- | --- |
| `spring-petclinic-visits-service` | **Direct change** | Add nullable `vet_id` column (`db/hsqldb/schema.sql:3-10`, `db/mysql/schema.sql:5-11`), `Visit.vetId` (`Visit.java:31-50`), repository query (`VisitRepository.java:33-38`), and `GET /vets/visits` (`VisitResource.java:56-82`). |
| `spring-petclinic-api-gateway` | **Direct change** | Add `vetId` to `VisitDetails` (`VisitDetails.java:21-26`), add `VetsServiceClient` + `GET /api/gateway/vets` (`ApiGatewayController.java:54-82`), update `VisitsPage.js:17-91` and `VetsPage.js:6-45`. |
| `spring-petclinic-customers-service` | **Downstream-affected** | Co-aggregated in `GET /api/gateway/owners/{ownerId}` (`OwnerResource.java:67-70`, `PetResource.java:89-93`); no edits, verify owner/pet/visit history flow. |
| `spring-petclinic-vets-service` | **Read-only** | Existing `GET /vets` (`VetResource.java:34-48`, `@Cacheable("vets")`) reused without edits for visit form dropdown and gateway aggregation. |
| `spring-petclinic-discovery-server` | **Read-only** | Eureka runtime service resolution for `lb://` routes (`discovery-server/src/main/resources/application.yml:1-21`). |
| `spring-petclinic-config-server` | **Read-only** | Externalized config on port 8888 (`config-server/src/main/resources/application.yml:1-16`). |
| `spring-petclinic-genai-service` | **Untouched** | Reads `GET /vets` at startup only (`VectorStoreController.java:66-72`); does not call `visits-service`. |
| `spring-petclinic-admin-server` | **Untouched** | Monitoring UI outside request path (`admin-server/src/main/resources/application.yml:1-29`). |

## Components touched (cite 000-component-map)

- [`spring-petclinic-visits-service`](../000-component-map.md#1-module-taxonomy-existing-baseline) — owns the `visits` table and `/owners/*/pets/{petId}/visits`, `/pets/visits` endpoints.
- [`spring-petclinic-api-gateway`](../000-component-map.md#2-directed-routes-service-calls--contracts-existing) — owns `/api/gateway/**` BFF composition and the Vue 3 SPA (`VisitsPage.js`, `VetsPage.js`, `OwnerDetailsPage.js`).
- Reused read-only: [`spring-petclinic-vets-service`](../000-component-map.md#existing-visit--vet-contracts) (`GET /vets`). Implementation details live in [`plan.md`](plan.md).

## Exists vs New

| Capability or contract | Exists today (source) | New or changed in this feature |
| --- | --- | --- |
| Visit storage (`visits` table) | `id`, `pet_id`, `visit_date`, `description` (`Visit.java:35-49`, `hsqldb/schema.sql:3-8`) | Add nullable `vet_id` column + index `visits_vet_id` and nullable `Integer vetId` on `Visit`. |
| Create visit (`POST /owners/*/pets/{petId}/visits`) | Accepts `{ date, description }`, saves with `petId` (`VisitResource.java:56-65`) | Also accepts optional `vetId` (`@Min(1)` when present) and returns `vetId` in `201 Created` JSON. |
| Upcoming visits by vet | None | New `GET /vets/visits?vetId=1,2&from=YYYY-MM-DD` returning `{ items: [...] }` with `date >= from`, ordered by date ascending. |
| Gateway Vets aggregation | `VetsPage.js:10` calls `GET /api/vet/vets` directly | New `GET /api/gateway/vets` composing `vets-service` + `visits-service` with Resilience4j fallback to empty `upcomingVisits`. |
| Visit booking form (`VisitsPage.js`) | Date + Description inputs (`VisitsPage.js:68-82`) | Add Veterinarian `<select>` populated from `GET /api/vet/vets`; submit `vetId`; show assigned vet in Previous Visits. |
| Vets directory (`VetsPage.js`) | Name + Specialties columns (`VetsPage.js:26-41`) | Add Upcoming Visits column showing each vet's upcoming visits (`date >= today`) and clear empty state (`No upcoming visits`). |
| Legacy visit history | `OwnerDetailsPage.js:77-80`, `VisitsPage.js:86-89` | Unassigned visits (`vetId: null`) continue to appear in pet visit history without error. |

## User Scenarios & Testing

### User Story 1 - Select a veterinarian when booking a visit (Priority: P1)

**Independent Test**: Open `/owners/{ownerId}/pets/{petId}/visits`, pick an existing vet, submit a future date and description, and verify `POST` saves `vetId` and persists it on reload.

**Acceptance Scenario**: Given an existing pet and seeded veterinarians, when the owner selects a veterinarian and submits the visit form, then the visit is saved with that `vetId` and appears in the pet's visit history.

### User Story 2 - See each veterinarian's upcoming visits on the Vets page (Priority: P1)

**Independent Test**: Seed/create a past visit and an upcoming visit for Vet A and an upcoming visit for Vet B, open `/vets`, and verify each row shows only its own upcoming visits and vets with none show the empty state.

**Acceptance Scenario**: Given visits across multiple vets and dates, when a user opens `/vets`, then each vet row lists only that vet's visits with `date >= today` (ordered ascending) and displays `No upcoming visits` when empty.

### User Story 3 - Preserve legacy visits saved without a veterinarian (Priority: P2)

**Independent Test**: Open an owner with seeded visits (`vet_id = NULL`, e.g. Owner 6 / Pet 7 or Pet 8) and verify both Owner Details and the pet's Visits page render those visits cleanly.

**Acceptance Scenario**: Given existing visits stored with `vet_id = NULL`, when viewing Owner Details or the pet's Visits page, then those visits still appear in visit history and never appear under any vet's upcoming visits.

### Edge Cases

- **Today's visits**: Visits dated `today` (`date == today`) count as upcoming (`date >= today`); visits dated yesterday or earlier are excluded.
- **Visits-service unavailable on `/vets`**: `GET /api/gateway/vets` falls back via Resilience4j circuit breaker to empty `upcomingVisits` per vet so the Vets directory still renders.
- **Invalid `vetId` on POST**: Non-positive `vetId` (`< 1`) is rejected with `400 Bad Request`; omitted/null `vetId` remains accepted for API backward compatibility, while the `VisitsPage.js` UI form requires selecting an existing veterinarian.
- **Empty `vetId` list on `GET /vets/visits`**: Returns `{ "items": [] }` with `200 OK`.

## Requirements

- **FR-001**: `visits-service` MUST store an optional nullable `vet_id` on `visits` (both HSQLDB and MySQL schemas) so existing rows remain valid with `vet_id = NULL`.
- **FR-002**: `POST /owners/*/pets/{petId}/visits` MUST persist `vetId` when provided, accept `null`/omitted `vetId` for backward compatibility, and reject `vetId < 1` with `400`.
- **FR-003**: `GET /vets/visits?vetId=...&from=YYYY-MM-DD` MUST return only visits whose `vet_id` is in `vetId` and whose `visit_date >= from` (defaulting `from` to server local today), ordered by `visit_date` ascending then `id` ascending.
- **FR-004**: `api-gateway` MUST expose `GET /api/gateway/vets` composing `vets-service` (`GET /vets`) and `visits-service` (`GET /vets/visits`), with a Resilience4j circuit-breaker fallback returning empty `upcomingVisits`.
- **FR-005**: `VisitsPage.js` MUST load existing veterinarians from `GET /api/vet/vets`, require the owner to select a veterinarian on the form, send `vetId` in the `POST` payload, and display the assigned veterinarian name (or `—` for legacy visits) in the Previous Visits table.
- **FR-006**: `VetsPage.js` MUST display each veterinarian's upcoming visits (`date >= today`, ordered ascending, showing date and description only — no `customers-service` lookup), excluding past visits and other vets' visits, and show a clear empty state (`No upcoming visits`) when a vet has none.
- **FR-007**: Existing visits with `vetId == null` MUST continue to appear in `OwnerDetailsPage.js` and `VisitsPage.js` visit history.

## Success Criteria

- **SC-001**: `./mvnw -pl spring-petclinic-visits-service test` passes with unit/WebMvc coverage for nullable `vetId` create/read, `GET /vets/visits` filtering (past excluded, today included, other vets excluded), and invalid `vetId` rejection.
- **SC-002**: `./mvnw -pl spring-petclinic-api-gateway test` passes with WebFlux tests for `GET /api/gateway/vets` (happy path + circuit-breaker fallback) and `GET /api/gateway/owners/{ownerId}` (with and without `vetId`).
- **SC-003**: Downstream check `./mvnw -pl spring-petclinic-customers-service test` and read-only check `./mvnw -pl spring-petclinic-vets-service test` pass unchanged.
- **SC-004**: End-to-end browser verification through the running gateway confirms booking a visit with a vet, seeing it under that vet on `/vets` (and empty state on other vets), and confirming legacy visits without a vet remain visible in pet history.

## Assumptions

- Veterinarian selection is stored as a scalar `vet_id` in `visits-service` (matching how `pet_id` is stored without a cross-service JPA relation); `visits-service` does not make synchronous calls to `vets-service` to validate existence.
- Date comparisons use calendar dates (`yyyy-MM-dd`) consistent with `Visit.java:41` (`@JsonFormat(pattern = "yyyy-MM-dd")`) and `dates.js:1-3`.
- No authentication, appointment time slots, or double-booking conflict checks are in scope for `NO-458`.
