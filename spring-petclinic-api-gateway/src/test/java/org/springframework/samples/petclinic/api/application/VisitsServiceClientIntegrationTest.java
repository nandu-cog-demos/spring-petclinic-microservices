package org.springframework.samples.petclinic.api.application;

import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.samples.petclinic.api.dto.Visits;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VisitsServiceClientIntegrationTest {

    private static final Integer PET_ID = 1;

    private VisitsServiceClient visitsServiceClient;

    private MockWebServer server;

    @BeforeEach
    void setUp() {
        server = new MockWebServer();
        visitsServiceClient = new VisitsServiceClient(WebClient.builder());
        visitsServiceClient.setHostname(server.url("/").toString());
    }

    @AfterEach
    void shutdown() throws IOException {
        this.server.close();
    }

    @Test
    void getVisitsForPets_withAvailableVisitsService() {
        prepareResponse("{\"items\":[{\"id\":5,\"date\":\"2018-11-15\",\"description\":\"test visit\",\"petId\":1}]}");

        Mono<Visits> visits = visitsServiceClient.getVisitsForPets(Collections.singletonList(1));

        Visits result = visits.block();
        assertVisitDescriptionEquals(result, PET_ID, "test visit");
        assertNull(result.items().get(0).vetId());
    }

    @Test
    void getUpcomingVisitsForVets_withAvailableVisitsService() throws InterruptedException {
        prepareResponse("{\"items\":[{\"id\":5,\"date\":\"2026-12-20\",\"description\":\"Annual checkup\",\"petId\":7,\"vetId\":2}]}");

        Visits result = visitsServiceClient
            .getUpcomingVisitsForVets(List.of(1, 2), LocalDate.of(2026, 12, 16))
            .block();

        assertNotNull(result);
        assertEquals(1, result.items().size());
        assertEquals(5, result.items().get(0).id());
        assertEquals(7, result.items().get(0).petId());
        assertEquals("2026-12-20", result.items().get(0).date());
        assertEquals("Annual checkup", result.items().get(0).description());
        assertEquals(2, result.items().get(0).vetId());

        RecordedRequest recordedRequest = server.takeRequest();
        assertEquals("GET", recordedRequest.getMethod());
        assertEquals("/vets/visits", recordedRequest.getRequestUrl().encodedPath());
        assertEquals("1,2", recordedRequest.getRequestUrl().queryParameter("vetId"));
        assertEquals("2026-12-16", recordedRequest.getRequestUrl().queryParameter("from"));
    }

    @Test
    void getUpcomingVisitsForVets_withEmptyVetIds() {
        Visits result = visitsServiceClient
            .getUpcomingVisitsForVets(List.of(), LocalDate.of(2026, 12, 16))
            .block();

        assertNotNull(result);
        assertTrue(result.items().isEmpty());
        assertEquals(0, server.getRequestCount());
    }

    private void assertVisitDescriptionEquals(Visits visits, int petId, String description) {
        assertEquals(1, visits.items().size());
        assertNotNull(visits.items().get(0));
        assertEquals(petId, visits.items().get(0).petId());
        assertEquals(description, visits.items().get(0).description());
    }

    private void prepareResponse(String body) {
        MockResponse response = new MockResponse.Builder()
            .addHeader("Content-Type", "application/json")
            .body(body)
            .build();
        this.server.enqueue(response);
    }

}
