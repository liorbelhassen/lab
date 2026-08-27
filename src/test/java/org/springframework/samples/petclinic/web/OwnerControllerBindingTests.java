package org.springframework.samples.petclinic.web;

import java.util.Arrays;
import java.util.Collections;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.samples.petclinic.model.Owner;
import org.springframework.samples.petclinic.service.ClinicService;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Tests for what {@link OwnerController} persists and searches for, complementing the view oriented
 * {@link OwnerControllerTests}.
 */
@ExtendWith(MockitoExtension.class)
class OwnerControllerBindingTests {

    private static final int TEST_OWNER_ID = 1;

    @Mock
    private ClinicService clinicService;

    @Captor
    private ArgumentCaptor<Owner> ownerCaptor;

    @Captor
    private ArgumentCaptor<String> lastNameCaptor;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        this.mockMvc = MockMvcBuilders.standaloneSetup(new OwnerController(clinicService)).build();
    }

    @Test
    void shouldNotBindIdWhenCreatingOwner() throws Exception {
        mockMvc.perform(post("/owners/new")
            .param("id", "99")
            .param("firstName", "Joe")
            .param("lastName", "Bloggs")
            .param("address", "123 Caramel Street")
            .param("city", "London")
            .param("telephone", "0131676163"))
            .andExpect(status().is3xxRedirection());

        verify(this.clinicService).saveOwner(ownerCaptor.capture());
        Owner saved = ownerCaptor.getValue();
        assertThat(saved.getId()).isNull();
        assertThat(saved.getFirstName()).isEqualTo("Joe");
        assertThat(saved.getTelephone()).isEqualTo("0131676163");
    }

    @Test
    void shouldTakeOwnerIdFromPathWhenUpdating() throws Exception {
        mockMvc.perform(post("/owners/{ownerId}/edit", TEST_OWNER_ID)
            .param("id", "99")
            .param("firstName", "Joe")
            .param("lastName", "Bloggs")
            .param("address", "123 Caramel Street")
            .param("city", "London")
            .param("telephone", "0161629158"))
            .andExpect(status().is3xxRedirection())
            .andExpect(view().name("redirect:/owners/{ownerId}"));

        verify(this.clinicService).saveOwner(ownerCaptor.capture());
        assertThat(ownerCaptor.getValue().getId()).isEqualTo(TEST_OWNER_ID);
    }

    @Test
    void shouldNotSaveInvalidOwner() throws Exception {
        mockMvc.perform(post("/owners/new")
            .param("firstName", "Joe")
            .param("lastName", "Bloggs")
            .param("city", "London"))
            .andExpect(status().isOk())
            .andExpect(view().name("owners/createOrUpdateOwnerForm"));

        verify(this.clinicService, never()).saveOwner(any());
    }

    @Test
    void shouldSearchWithEmptyLastNameWhenNoneSubmitted() throws Exception {
        Owner george = new Owner();
        george.setId(TEST_OWNER_ID);
        given(this.clinicService.findOwnerByLastName("")).willReturn(Arrays.asList(george, new Owner()));

        mockMvc.perform(get("/owners"))
            .andExpect(status().isOk())
            .andExpect(model().attribute("selections", hasSize(2)))
            .andExpect(view().name("owners/ownersList"));

        verify(this.clinicService).findOwnerByLastName(lastNameCaptor.capture());
        assertThat(lastNameCaptor.getValue()).isEmpty();
    }

    @Test
    void shouldRedirectToTheSingleMatchingOwner() throws Exception {
        Owner george = new Owner();
        george.setId(42);
        george.setLastName("Franklin");
        given(this.clinicService.findOwnerByLastName("Franklin")).willReturn(Collections.singletonList(george));

        mockMvc.perform(get("/owners").param("lastName", "Franklin"))
            .andExpect(status().is3xxRedirection())
            .andExpect(view().name("redirect:/owners/42"));
    }

}
