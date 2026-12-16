# Contract: `api-gateway` Composition & DTOs

**Module**: `spring-petclinic-api-gateway`  
**Controller**: `ApiGatewayController` (`/api/gateway`)

## 1. New Endpoint: `GET /api/gateway/vets`

Aggregates the veterinarian directory from `vets-service` (`GET http://vets-service/vets`) with upcoming visits from `visits-service` (`GET http://visits-service/vets/visits?vetId=...&from=YYYY-MM-DD`).

**Example Request**:
```http
GET /api/gateway/vets
```

**Example Response (`200 OK`)**:
```json
[
  {
    "id": 1,
    "firstName": "James",
    "lastName": "Carter",
    "specialties": [],
    "upcomingVisits": []
  },
  {
    "id": 2,
    "firstName": "Helen",
    "lastName": "Leary",
    "specialties": [
      { "id": 1, "name": "radiology" }
    ],
    "upcomingVisits": [
      {
        "id": 5,
        "petId": 7,
        "date": "2026-12-20",
        "description": "Annual checkup",
        "vetId": 2
      }
    ]
  }
]
```

**Resilience / Fallback**:
- Wrapped in Resilience4j `ReactiveCircuitBreaker` (`getVets`).
- If `visits-service` fails or times out, each vet is still returned with `"upcomingVisits": []` and HTTP `200 OK`.
- If `vets-service` returns an empty list, `visits-service` is not called and `[]` is returned.

## 2. Extended DTO: `VisitDetails`

Used by both `GET /api/gateway/owners/{ownerId}` and `GET /api/gateway/vets`.

```java
public record VisitDetails(
    Integer id,
    Integer petId,
    String date,
    String description,
    Integer vetId) {
}
```

- **Compatibility**: `vetId` is nullable (`null` for legacy visits saved without a veterinarian). Existing `GET /api/gateway/owners/{ownerId}` consumers continue to receive `id`, `petId`, `date`, `description` plus the additive `vetId` field.
