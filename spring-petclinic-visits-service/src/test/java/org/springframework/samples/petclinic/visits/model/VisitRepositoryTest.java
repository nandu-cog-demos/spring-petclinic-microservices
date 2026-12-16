package org.springframework.samples.petclinic.visits.model;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static java.util.Arrays.asList;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class VisitRepositoryTest {

    @Autowired
    VisitRepository visitRepository;

    @Test
    void shouldLoadSeedVisitsWithNullVetId() {
        List<Visit> seeded = visitRepository.findAll();
        assertThat(seeded).hasSize(4);
        assertThat(seeded).allSatisfy(visit -> assertThat(visit.getVetId()).isNull());
    }

    @Test
    void shouldFilterUpcomingVisitsByVetIdsAndFromDateOrderedAsc() {
        LocalDate today = LocalDate.of(2026, 12, 16);
        Date yesterdayDate = toStartOfDay(today.minusDays(1));
        Date todayDate = toStartOfDay(today);
        Date tomorrowDate = toStartOfDay(today.plusDays(1));

        visitRepository.save(Visit.VisitBuilder.aVisit()
            .petId(7).vetId(1).date(yesterdayDate).description("Past visit").build());
        Visit todaySecond = visitRepository.save(Visit.VisitBuilder.aVisit()
            .petId(7).vetId(1).date(tomorrowDate).description("Tomorrow vet 1").build());
        Visit todayFirst = visitRepository.save(Visit.VisitBuilder.aVisit()
            .petId(7).vetId(1).date(todayDate).description("Today vet 1 first").build());
        Visit todayVet2 = visitRepository.save(Visit.VisitBuilder.aVisit()
            .petId(8).vetId(2).date(todayDate).description("Today vet 2").build());
        visitRepository.save(Visit.VisitBuilder.aVisit()
            .petId(8).vetId(3).date(tomorrowDate).description("Other vet 3").build());
        visitRepository.save(Visit.VisitBuilder.aVisit()
            .petId(7).vetId(null).date(tomorrowDate).description("Unassigned future").build());

        List<Visit> results = visitRepository
            .findByVetIdInAndDateGreaterThanEqualOrderByDateAscIdAsc(asList(1, 2), todayDate);

        assertThat(results)
            .extracting(Visit::getId)
            .containsExactly(todayFirst.getId(), todayVet2.getId(), todaySecond.getId());
    }

    private static Date toStartOfDay(LocalDate date) {
        return Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }
}
