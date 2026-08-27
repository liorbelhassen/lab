package org.springframework.samples.petclinic.web;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.samples.petclinic.model.Owner;
import org.springframework.samples.petclinic.model.Pet;
import org.springframework.samples.petclinic.model.PetType;
import org.springframework.samples.petclinic.model.Visit;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.Errors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link PetValidator}.
 */
class PetValidatorTests {

    private final PetValidator validator = new PetValidator();

    @Test
    void shouldSupportPetsOnly() {
        assertThat(validator.supports(Pet.class)).isTrue();
        assertThat(validator.supports(Owner.class)).isFalse();
        assertThat(validator.supports(Visit.class)).isFalse();
    }

    @Test
    void shouldAcceptFullyPopulatedNewPet() {
        Errors errors = validate(pet("Leo", petType("dog"), LocalDate.of(2020, 1, 1)));

        assertThat(errors.hasErrors()).isFalse();
    }

    @Test
    void shouldRejectMissingName() {
        Errors errors = validate(pet("", petType("dog"), LocalDate.of(2020, 1, 1)));

        assertThat(errors.getFieldError("name")).isNotNull();
        assertThat(errors.getFieldError("name").getCode()).isEqualTo("required");
        assertThat(errors.getErrorCount()).isEqualTo(1);
    }

    @Test
    void shouldRejectMissingTypeForNewPet() {
        Errors errors = validate(pet("Leo", null, LocalDate.of(2020, 1, 1)));

        assertThat(errors.getFieldError("type")).isNotNull();
        assertThat(errors.getFieldError("type").getCode()).isEqualTo("required");
    }

    @Test
    void shouldAllowMissingTypeForExistingPet() {
        Pet pet = pet("Leo", null, LocalDate.of(2020, 1, 1));
        pet.setId(7);

        assertThat(validate(pet).hasErrors()).isFalse();
    }

    @Test
    void shouldRejectMissingBirthDate() {
        Errors errors = validate(pet("Leo", petType("dog"), null));

        assertThat(errors.getFieldError("birthDate")).isNotNull();
        assertThat(errors.getFieldError("birthDate").getCode()).isEqualTo("required");
    }

    @Test
    void shouldReportAllMissingFieldsAtOnce() {
        Errors errors = validate(pet(null, null, null));

        assertThat(errors.getErrorCount()).isEqualTo(3);
        assertThat(errors.getFieldErrors()).extracting("field")
            .containsExactlyInAnyOrder("name", "type", "birthDate");
    }

    private Errors validate(Pet pet) {
        Errors errors = new BeanPropertyBindingResult(pet, "pet");
        validator.validate(pet, errors);
        return errors;
    }

    private Pet pet(String name, PetType type, LocalDate birthDate) {
        Pet pet = new Pet();
        pet.setName(name);
        pet.setType(type);
        pet.setBirthDate(birthDate);
        return pet;
    }

    private PetType petType(String name) {
        PetType petType = new PetType();
        petType.setName(name);
        return petType;
    }

}
