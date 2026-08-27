package org.springframework.samples.petclinic.web;

import java.time.LocalDate;
import java.util.Collections;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.format.support.DefaultFormattingConversionService;
import org.springframework.samples.petclinic.model.Owner;
import org.springframework.samples.petclinic.model.Pet;
import org.springframework.samples.petclinic.model.PetType;
import org.springframework.samples.petclinic.service.ClinicService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Tests for the form processing behaviour of {@link PetController}: duplicate detection, what actually gets
 * persisted and the fields the controller refuses to bind.
 */
@ExtendWith(MockitoExtension.class)
class PetControllerBindingTests {

    private static final int TEST_OWNER_ID = 1;

    private static final int TEST_PET_ID = 5;

    @Mock
    private ClinicService clinicService;

    @Captor
    private ArgumentCaptor<Pet> petCaptor;

    private Owner george;

    private PetType hamster;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        george = new Owner();
        george.setId(TEST_OWNER_ID);
        george.setFirstName("George");
        george.setLastName("Franklin");

        hamster = new PetType();
        hamster.setId(3);
        hamster.setName("hamster");

        DefaultFormattingConversionService conversionService = new DefaultFormattingConversionService();
        conversionService.addFormatter(new PetTypeFormatter(clinicService));

        this.mockMvc = MockMvcBuilders.standaloneSetup(new PetController(clinicService))
            .setConversionService(conversionService)
            .build();
    }

    @Test
    void shouldRejectPetNameAlreadyUsedByTheSameOwner() throws Exception {
        Pet existing = new Pet();
        existing.setId(TEST_PET_ID);
        existing.setName("Betty");
        george.addPet(existing);
        given(this.clinicService.findOwnerById(TEST_OWNER_ID)).willReturn(george);
        given(this.clinicService.findPetTypes()).willReturn(Collections.singletonList(hamster));

        mockMvc.perform(post("/owners/{ownerId}/pets/new", TEST_OWNER_ID)
            .param("name", "betty")
            .param("type", "hamster")
            .param("birthDate", "2015/02/12"))
            .andExpect(status().isOk())
            .andExpect(model().attributeHasFieldErrorCode("pet", "name", "duplicate"))
            .andExpect(view().name("pets/createOrUpdatePetForm"));

        verify(this.clinicService, never()).savePet(any());
    }

    @Test
    void shouldSaveNewPetAttachedToItsOwner() throws Exception {
        given(this.clinicService.findOwnerById(TEST_OWNER_ID)).willReturn(george);
        given(this.clinicService.findPetTypes()).willReturn(Collections.singletonList(hamster));

        mockMvc.perform(post("/owners/{ownerId}/pets/new", TEST_OWNER_ID)
            .param("name", "Betty")
            .param("type", "hamster")
            .param("birthDate", "2015/02/12"))
            .andExpect(status().is3xxRedirection());

        verify(this.clinicService).savePet(petCaptor.capture());
        Pet saved = petCaptor.getValue();
        assertThat(saved.getName()).isEqualTo("Betty");
        assertThat(saved.getType().getName()).isEqualTo("hamster");
        assertThat(saved.getBirthDate()).isEqualTo(LocalDate.of(2015, 2, 12));
        assertThat(saved.getOwner()).isSameAs(george);
        assertThat(george.getPet("Betty")).isSameAs(saved);
    }

    @Test
    void shouldNotBindOwnerIdFromRequestParameters() throws Exception {
        given(this.clinicService.findOwnerById(TEST_OWNER_ID)).willReturn(george);
        given(this.clinicService.findPetTypes()).willReturn(Collections.singletonList(hamster));

        mockMvc.perform(post("/owners/{ownerId}/pets/new", TEST_OWNER_ID)
            .param("id", "99")
            .param("name", "Betty")
            .param("type", "hamster")
            .param("birthDate", "2015/02/12"))
            .andExpect(status().is3xxRedirection());

        verify(this.clinicService).savePet(petCaptor.capture());
        assertThat(petCaptor.getValue().getOwner().getId()).isEqualTo(TEST_OWNER_ID);
    }

    @Test
    void shouldSaveUpdatedPetAttachedToItsOwner() throws Exception {
        given(this.clinicService.findOwnerById(TEST_OWNER_ID)).willReturn(george);
        given(this.clinicService.findPetTypes()).willReturn(Collections.singletonList(hamster));

        mockMvc.perform(post("/owners/{ownerId}/pets/{petId}/edit", TEST_OWNER_ID, TEST_PET_ID)
            .param("name", "Betty")
            .param("type", "hamster")
            .param("birthDate", "2015/02/12"))
            .andExpect(status().is3xxRedirection())
            .andExpect(view().name("redirect:/owners/{ownerId}"));

        verify(this.clinicService).savePet(petCaptor.capture());
        assertThat(petCaptor.getValue().getOwner()).isSameAs(george);
    }

}
