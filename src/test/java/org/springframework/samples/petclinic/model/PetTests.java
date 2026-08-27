package org.springframework.samples.petclinic.model;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Tests for the visit handling business logic of {@link Pet}.
 */
class PetTests {

    @Test
    void addVisitShouldRegisterPetOnVisit() {
        Pet pet = new Pet();
        Visit visit = new Visit();

        pet.addVisit(visit);

        assertThat(visit.getPet()).isSameAs(pet);
        assertThat(pet.getVisits()).containsExactly(visit);
    }

    @Test
    void getVisitsShouldBeSortedByDateDescending() {
        Pet pet = new Pet();
        Visit older = visitOn(LocalDate.of(2020, 1, 1), "checkup");
        Visit newer = visitOn(LocalDate.of(2021, 6, 15), "vaccination");
        Visit newest = visitOn(LocalDate.of(2022, 3, 4), "surgery");
        pet.addVisit(older);
        pet.addVisit(newest);
        pet.addVisit(newer);

        assertThat(pet.getVisits()).containsExactly(newest, newer, older);
    }

    @Test
    void getVisitsShouldReturnUnmodifiableView() {
        Pet pet = new Pet();
        pet.addVisit(visitOn(LocalDate.of(2020, 1, 1), "checkup"));
        List<Visit> visits = pet.getVisits();

        assertThatExceptionOfType(UnsupportedOperationException.class)
            .isThrownBy(() -> visits.add(new Visit()));
    }

    @Test
    void newVisitShouldDefaultToToday() {
        assertThat(new Visit().getDate()).isEqualTo(LocalDate.now());
    }

    private Visit visitOn(LocalDate date, String description) {
        Visit visit = new Visit();
        visit.setDate(date);
        visit.setDescription(description);
        return visit;
    }

}
