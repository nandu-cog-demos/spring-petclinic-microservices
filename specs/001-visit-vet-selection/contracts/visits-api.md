# Contract: `visits-service` REST API & Schema

**Module**: `spring-petclinic-visits-service`  
**Gateway Prefix**: `/api/visit/**` (`StripPrefix=2`)

## 1. Storage Schema Change

### HSQLDB (`db/hsqldb/schema.sql`)
```sql
CREATE TABLE visits (
  id          INTEGER IDENTITY PRIMARY KEY,
  pet_id      INTEGER NOT NULL,
  vet_id      INTEGER,
  visit_date  DATE,
  description VARCHAR(8192)
);

CREATE INDEX visits_pet_id ON visits (pet_id);
CREATE INDEX visits_vet_id ON visits (vet_id);
```

### MySQL (`db/mysql/schema.sql`)
```sql
CREATE TABLE IF NOT EXISTS visits (
  id INT(4) UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  pet_id INT(4) UNSIGNED NOT NULL,
  vet_id INT(4) UNSIGNED NULL,
  visit_date DATE,
  description VARCHAR(8192),
  FOREIGN KEY (pet_id) REFERENCES pets(id)
) engine=InnoDB;
```

- **Compatibility**: `vet_id` is nullable; existing rows in `data.sql` and production data remain `NULL` without migration failure.

## 2. Updated Endpoint: `POST /owners/*/pets/{petId}/visits`

Creates a visit for `petId`. `vetId` is optional (`null` or integer `>= 1`).

**Request (`application/json`)**:
```json
{
  "date": "2026-12-20",
  "description": "Annual checkup",
  "vetId": 2
}
```

**Response (`201 Created`)**:
```json
{
  "id": 5,
  "date": "2026-12-20",
  "description": "Annual checkup",
  "petId": 7,
  "vetId": 2
}
```

- Legacy request without `vetId` returns `"vetId": null` and `201 Created`.
- Request with `vetId < 1` returns `400 Bad Request`.

## 3. Existing Read Endpoints (Backward-Compatible Extension)

- `GET /owners/*/pets/{petId}/visits` -> returns `List<Visit>` with nullable `vetId`.
- `GET /pets/visits?petId=7,8` -> returns `{ "items": [ ... ] }` with nullable `vetId`.

## 4. New Endpoint: `GET /vets/visits`

Returns upcoming visits for the requested veterinarian IDs.

**Query Parameters**:
- `vetId` (required): comma-separated list of integer vet IDs (e.g., `vetId=1,2,3`). If empty, returns `{ "items": [] }`.
- `from` (optional): ISO date `yyyy-MM-dd` (inclusive lower bound). Defaults to server local `LocalDate.now()` at `00:00:00`.

**Example Request**:
```http
GET /vets/visits?vetId=1,2&from=2026-12-16
```

**Example Response (`200 OK`)**:
```json
{
  "items": [
    {
      "id": 5,
      "date": "2026-12-20",
      "description": "Annual checkup",
      "petId": 7,
      "vetId": 2
    }
  ]
}
```

- **Excludes**: visits with `visit_date < from`, visits with `vet_id IS NULL`, and visits assigned to vets not in `vetId`.
- **Ordering**: `visit_date ASC, id ASC`.
