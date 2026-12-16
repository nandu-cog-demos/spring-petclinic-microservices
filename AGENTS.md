# PetClinic SDD

Use JDK 17 and run Maven from the repository root. Each story PR must pass the tests for every module it changes. Use the corresponding command:

| Module | Tests |
| --- | --- |
| `vets-service` | `./mvnw -pl spring-petclinic-vets-service test` |
| `visits-service` | `./mvnw -pl spring-petclinic-visits-service test` |
| `api-gateway` | `./mvnw -pl spring-petclinic-api-gateway test` |
| `customers-service` | `./mvnw -pl spring-petclinic-customers-service test` |
| `config-server` | `./mvnw -pl spring-petclinic-config-server test` |
| `discovery-server` | `./mvnw -pl spring-petclinic-discovery-server test` |
| `admin-server` | `./mvnw -pl spring-petclinic-admin-server test` |
| `genai-service` | `./mvnw -pl spring-petclinic-genai-service test` |

Keep changes in the modules named in the approved spec; never edit unrelated modules. The Vue frontend lives in the API gateway. Keep existing API behavior unless the approved spec changes it. Name downstream checks separately from the modules being edited.
