package org.springframework.samples.petclinic.model;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Tests for the pet handling business logic of {@link Owner}.
 */
class OwnerTests {

    @Test
    void addPetShouldRegisterOwnerOnPet() {
        Owner owner = new Owner();
        Pet pet = new Pet();
        pet.setName("Leo");

        owner.addPet(pet);

        assertThat(pet.getOwner()).isSameAs(owner);
        assertThat(owner.getPets()).containsExactly(pet);
    }

    @Test
    void getPetsShouldBeSortedByNameIgnoringCase() {
        Owner owner = new Owner();
        owner.addPet(petNamed("zoe"));
        owner.addPet(petNamed("Basil"));
        owner.addPet(petNamed("max"));

        assertThat(owner.getPets()).extracting(Pet::getName).containsExactly("Basil", "max", "zoe");
    }

    @Test
    void getPetsShouldReturnUnmodifiableView() {
        Owner owner = new Owner();
        owner.addPet(petNamed("Leo"));
        List<Pet> pets = owner.getPets();

        assertThatExceptionOfType(UnsupportedOperationException.class)
            .isThrownBy(() -> pets.add(petNamed("Basil")));
    }

    @Test
    void getPetShouldMatchNameIgnoringCase() {
        Owner owner = new Owner();
        Pet leo = petNamed("Leo");
        owner.addPet(leo);

        assertThat(owner.getPet("leo")).isSameAs(leo);
        assertThat(owner.getPet("LEO")).isSameAs(leo);
        assertThat(owner.getPet("Basil")).isNull();
    }

    @Test
    void getPetIgnoringNewShouldSkipUnsavedPets() {
        Owner owner = new Owner();
        Pet unsaved = petNamed("Leo");
        owner.addPet(unsaved);

        assertThat(owner.getPet("Leo", true)).isNull();
        assertThat(owner.getPet("Leo", false)).isSameAs(unsaved);

        unsaved.setId(7);
        assertThat(owner.getPet("Leo", true)).isSameAs(unsaved);
    }

    @Test
    void toStringShouldExposeIdentifyingProperties() {
        Owner owner = new Owner();
        owner.setId(1);
        owner.setFirstName("George");
        owner.setLastName("Franklin");
        owner.setAddress("110 W. Liberty St.");
        owner.setCity("Madison");
        owner.setTelephone("6085551023");

        assertThat(owner.toString())
            .contains("id = 1")
            .contains("new = false")
            .contains("lastName = 'Franklin'")
            .contains("firstName = 'George'")
            .contains("address = '110 W. Liberty St.'")
            .contains("city = 'Madison'")
            .contains("telephone = '6085551023'");
    }

    private Pet petNamed(String name) {
        Pet pet = new Pet();
        pet.setName(name);
        return pet;
    }

}
