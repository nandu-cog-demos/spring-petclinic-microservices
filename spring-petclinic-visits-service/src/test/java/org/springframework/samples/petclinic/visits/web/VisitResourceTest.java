package org.springframework.samples.petclinic.visits.web;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.samples.petclinic.visits.model.Visit;
import org.springframework.samples.petclinic.visits.model.VisitRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static java.util.Arrays.asList;
import static java.util.Collections.singletonList;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(VisitResource.class)
@ActiveProfiles("test")
class VisitResourceTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    VisitRepository visitRepository;

    @Test
    void shouldFetchVisits() throws Exception {
        given(visitRepository.findByPetIdIn(asList(111, 222)))
            .willReturn(
                asList(
                    Visit.VisitBuilder.aVisit()
                        .id(1)
                        .petId(111)
                        .build(),
                    Visit.VisitBuilder.aVisit()
                        .id(2)
                        .petId(222)
                        .vetId(3)
                        .build(),
                    Visit.VisitBuilder.aVisit()
                        .id(3)
                        .petId(222)
                        .build()
                )
            );

        mvc.perform(get("/pets/visits?petId=111,222"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].id").value(1))
            .andExpect(jsonPath("$.items[1].id").value(2))
            .andExpect(jsonPath("$.items[2].id").value(3))
            .andExpect(jsonPath("$.items[0].petId").value(111))
            .andExpect(jsonPath("$.items[0].vetId").value(nullValue()))
            .andExpect(jsonPath("$.items[1].petId").value(222))
            .andExpect(jsonPath("$.items[1].vetId").value(3))
            .andExpect(jsonPath("$.items[2].petId").value(222));
    }

    @Test
    void shouldCreateVisitWithVetId() throws Exception {
        Date visitDate = toStartOfDay(LocalDate.of(2026, 12, 20));
        given(visitRepository.save(any(Visit.class))).willReturn(
            Visit.VisitBuilder.aVisit()
                .id(5)
                .petId(7)
                .vetId(2)
                .date(visitDate)
                .description("Annual checkup")
                .build()
        );

        mvc.perform(post("/owners/6/pets/7/visits")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "date": "2026-12-20",
                      "description": "Annual checkup",
                      "vetId": 2
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(5))
            .andExpect(jsonPath("$.petId").value(7))
            .andExpect(jsonPath("$.vetId").value(2))
            .andExpect(jsonPath("$.description").value("Annual checkup"));

        ArgumentCaptor<Visit> captor = ArgumentCaptor.forClass(Visit.class);
        verify(visitRepository).save(captor.capture());
        assertThat(captor.getValue().getPetId()).isEqualTo(7);
        assertThat(captor.getValue().getVetId()).isEqualTo(2);
    }

    @Test
    void shouldCreateVisitWithoutVetId() throws Exception {
        Date visitDate = toStartOfDay(LocalDate.of(2026, 12, 20));
        given(visitRepository.save(any(Visit.class))).willReturn(
            Visit.VisitBuilder.aVisit()
                .id(6)
                .petId(7)
                .date(visitDate)
                .description("Legacy checkup")
                .build()
        );

        mvc.perform(post("/owners/6/pets/7/visits")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "date": "2026-12-20",
                      "description": "Legacy checkup"
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value(6))
            .andExpect(jsonPath("$.petId").value(7))
            .andExpect(jsonPath("$.vetId").value(nullValue()));

        ArgumentCaptor<Visit> captor = ArgumentCaptor.forClass(Visit.class);
        verify(visitRepository).save(captor.capture());
        assertThat(captor.getValue().getPetId()).isEqualTo(7);
        assertThat(captor.getValue().getVetId()).isNull();
    }

    @Test
    void shouldRejectVisitWithZeroVetId() throws Exception {
        mvc.perform(post("/owners/6/pets/7/visits")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "date": "2026-12-20",
                      "description": "Invalid vet",
                      "vetId": 0
                    }
                    """))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(visitRepository);
    }

    @Test
    void shouldRejectVisitWithNegativeVetId() throws Exception {
        mvc.perform(post("/owners/6/pets/7/visits")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "date": "2026-12-20",
                      "description": "Invalid vet",
                      "vetId": -1
                    }
                    """))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(visitRepository);
    }

    @Test
    void shouldFetchUpcomingVisitsForVetsWithFromDate() throws Exception {
        LocalDate from = LocalDate.of(2026, 12, 16);
        Date fromDate = toStartOfDay(from);
        given(visitRepository.findByVetIdInAndDateGreaterThanEqualOrderByDateAscIdAsc(asList(1, 2), fromDate))
            .willReturn(
                asList(
                    Visit.VisitBuilder.aVisit()
                        .id(10)
                        .petId(7)
                        .vetId(1)
                        .date(fromDate)
                        .description("Same day checkup")
                        .build(),
                    Visit.VisitBuilder.aVisit()
                        .id(11)
                        .petId(8)
                        .vetId(2)
                        .date(toStartOfDay(LocalDate.of(2026, 12, 20)))
                        .description("Future vaccination")
                        .build()
                )
            );

        mvc.perform(get("/vets/visits?vetId=1,2&from=2026-12-16"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(2)))
            .andExpect(jsonPath("$.items[0].id").value(10))
            .andExpect(jsonPath("$.items[0].vetId").value(1))
            .andExpect(jsonPath("$.items[0].description").value("Same day checkup"))
            .andExpect(jsonPath("$.items[1].id").value(11))
            .andExpect(jsonPath("$.items[1].vetId").value(2));
    }

    @Test
    void shouldDefaultFromDateToTodayWhenOmitted() throws Exception {
        Date today = toStartOfDay(LocalDate.now());
        given(visitRepository.findByVetIdInAndDateGreaterThanEqualOrderByDateAscIdAsc(singletonList(2), today))
            .willReturn(
                singletonList(
                    Visit.VisitBuilder.aVisit()
                        .id(12)
                        .petId(7)
                        .vetId(2)
                        .date(today)
                        .description("Today visit")
                        .build()
                )
            );

        mvc.perform(get("/vets/visits?vetId=2"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(1)))
            .andExpect(jsonPath("$.items[0].id").value(12))
            .andExpect(jsonPath("$.items[0].vetId").value(2));

        verify(visitRepository).findByVetIdInAndDateGreaterThanEqualOrderByDateAscIdAsc(singletonList(2), today);
    }

    @Test
    void shouldReturnEmptyListWhenVetIdListIsEmpty() throws Exception {
        mvc.perform(get("/vets/visits?vetId="))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items", hasSize(0)));

        verifyNoInteractions(visitRepository);
    }

    private static Date toStartOfDay(LocalDate date) {
        return Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }
}
