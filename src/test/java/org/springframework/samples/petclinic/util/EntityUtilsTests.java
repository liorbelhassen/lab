package org.springframework.samples.petclinic.util;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.springframework.orm.ObjectRetrievalFailureException;
import org.springframework.samples.petclinic.model.NamedEntity;
import org.springframework.samples.petclinic.model.PetType;
import org.springframework.samples.petclinic.model.Specialty;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Tests for {@link EntityUtils}.
 */
class EntityUtilsTests {

    @Test
    void shouldReturnEntityWithMatchingId() {
        PetType dog = petType(1, "dog");
        PetType cat = petType(2, "cat");
        Collection<PetType> types = new ArrayList<>();
        types.add(dog);
        types.add(cat);

        assertThat(EntityUtils.getById(types, PetType.class, 2)).isSameAs(cat);
    }

    @Test
    void shouldFailWhenIdIsUnknown() {
        Collection<PetType> types = Collections.singletonList(petType(1, "dog"));

        assertThatExceptionOfType(ObjectRetrievalFailureException.class)
            .isThrownBy(() -> EntityUtils.getById(types, PetType.class, 99))
            .withMessageContaining("99");
    }

    @Test
    void shouldFailWhenIdMatchesButTypeDoesNot() {
        Collection<NamedEntity> entities = new ArrayList<>();
        Specialty surgery = new Specialty();
        surgery.setId(1);
        surgery.setName("surgery");
        entities.add(surgery);

        @SuppressWarnings({"unchecked", "rawtypes"})
        Collection<PetType> asPetTypes = (Collection) entities;

        assertThatExceptionOfType(ObjectRetrievalFailureException.class)
            .isThrownBy(() -> EntityUtils.getById(asPetTypes, PetType.class, 1));
    }

    @Test
    void shouldFailOnEmptyCollection() {
        assertThatExceptionOfType(ObjectRetrievalFailureException.class)
            .isThrownBy(() -> EntityUtils.getById(Collections.<PetType>emptyList(), PetType.class, 1));
    }

    private PetType petType(int id, String name) {
        PetType petType = new PetType();
        petType.setId(id);
        petType.setName(name);
        return petType;
    }

}
