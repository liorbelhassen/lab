package org.springframework.samples.petclinic.model;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Tests for the specialty handling business logic of {@link Vet}.
 */
class VetTests {

    @Test
    void specialtiesShouldBeSortedByNameIgnoringCase() {
        Vet vet = new Vet();
        vet.addSpecialty(specialty("surgery"));
        vet.addSpecialty(specialty("Dentistry"));
        vet.addSpecialty(specialty("radiology"));

        assertThat(vet.getSpecialties()).extracting(Specialty::getName)
            .containsExactly("Dentistry", "radiology", "surgery");
        assertThat(vet.getNrOfSpecialties()).isEqualTo(3);
    }

    @Test
    void specialtiesShouldBeEmptyForNewVet() {
        Vet vet = new Vet();

        assertThat(vet.getSpecialties()).isEmpty();
        assertThat(vet.getNrOfSpecialties()).isZero();
    }

    @Test
    void getSpecialtiesShouldReturnUnmodifiableView() {
        Vet vet = new Vet();
        vet.addSpecialty(specialty("surgery"));
        List<Specialty> specialties = vet.getSpecialties();

        assertThatExceptionOfType(UnsupportedOperationException.class)
            .isThrownBy(() -> specialties.add(specialty("radiology")));
    }

    @Test
    void namedEntityShouldUseNameAsStringRepresentation() {
        Specialty specialty = specialty("radiology");

        assertThat(specialty.toString()).isEqualTo("radiology");
        assertThat(specialty.isNew()).isTrue();
        specialty.setId(4);
        assertThat(specialty.isNew()).isFalse();
    }

    private Specialty specialty(String name) {
        Specialty specialty = new Specialty();
        specialty.setName(name);
        return specialty;
    }

}
