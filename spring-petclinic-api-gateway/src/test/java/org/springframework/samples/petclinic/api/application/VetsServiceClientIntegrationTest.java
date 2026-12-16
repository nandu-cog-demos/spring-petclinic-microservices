package org.springframework.samples.petclinic.api.application;

import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.samples.petclinic.api.dto.VetDetails;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VetsServiceClientIntegrationTest {

    private VetsServiceClient vetsServiceClient;

    private MockWebServer server;

    @BeforeEach
    void setUp() {
        server = new MockWebServer();
        vetsServiceClient = new VetsServiceClient(WebClient.builder());
        vetsServiceClient.setHostname(server.url("/").toString());
    }

    @AfterEach
    void shutdown() throws IOException {
        this.server.close();
    }

    @Test
    void getVets_withAvailableVetsService() throws InterruptedException {
        MockResponse response = new MockResponse.Builder()
            .addHeader("Content-Type", "application/json")
            .body("[{\"id\":1,\"firstName\":\"James\",\"lastName\":\"Carter\",\"specialties\":[],\"nrOfSpecialties\":0},"
                + "{\"id\":2,\"firstName\":\"Helen\",\"lastName\":\"Leary\",\"specialties\":[{\"id\":1,\"name\":\"radiology\"}],\"nrOfSpecialties\":1}]")
            .build();
        server.enqueue(response);

        List<VetDetails> vets = vetsServiceClient.getVets().block();

        assertNotNull(vets);
        assertEquals(2, vets.size());
        assertEquals(1, vets.get(0).id());
        assertEquals("James", vets.get(0).firstName());
        assertEquals("Carter", vets.get(0).lastName());
        assertTrue(vets.get(0).specialties().isEmpty());
        assertTrue(vets.get(0).upcomingVisits().isEmpty());

        assertEquals(2, vets.get(1).id());
        assertEquals("Helen", vets.get(1).firstName());
        assertEquals(1, vets.get(1).specialties().size());
        assertEquals("radiology", vets.get(1).specialties().get(0).name());
        assertTrue(vets.get(1).upcomingVisits().isEmpty());

        RecordedRequest recordedRequest = server.takeRequest();
        assertEquals("GET", recordedRequest.getMethod());
        assertEquals("/vets", recordedRequest.getPath());
    }
}
