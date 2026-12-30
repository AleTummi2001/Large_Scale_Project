package it.unipi.deepshelf.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import it.unipi.deepshelf.dto.UserProfileDTO;
import it.unipi.deepshelf.service.InvalidCredentialsException;
import it.unipi.deepshelf.service.InvalidDataException;
import it.unipi.deepshelf.service.UserAccountService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(UserAccountController.class)
class UserAccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserAccountService userAccountService;

    @Test
    void updatesTheDetailsAndReturnsTheProfile() throws Exception {
        when(userAccountService.updateDetails(any(), any())).thenReturn(new UserProfileDTO(
                "anna", "Anna Verdi", "2000-01-02", "nuova@example.com", Instant.parse("2026-12-30T10:00:00Z"), "USER"));

        send(patch("/api/v1/users/anna"), "{\"email\": \"nuova@example.com\", \"birthDate\": \"2000-01-02\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("nuova@example.com"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void explainsWhichFieldsAreWrong() throws Exception {
        send(patch("/api/v1/users/anna"), "{\"email\": \"non-una-email\", \"birthDate\": \"2999-01-01\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("L'email non è valida; La data di nascita deve essere nel passato"));
        verifyNoInteractions(userAccountService);
    }

    @Test
    void answers400WhenNothingIsToBeChanged() throws Exception {
        when(userAccountService.updateDetails(any(), any()))
                .thenThrow(new InvalidDataException("Indica almeno un campo da modificare"));

        send(patch("/api/v1/users/anna"), "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Indica almeno un campo da modificare"));
    }

    @Test
    void changesThePassword() throws Exception {
        send(put("/api/v1/users/anna/password"), "{\"oldPassword\": \"vecchiapassword\", \"newPassword\": \"nuovapassword\"}")
                .andExpect(status().isNoContent());
    }

    @Test
    void refusesAShortNewPasswordAndAWrongOldOne() throws Exception {
        send(put("/api/v1/users/anna/password"), "{\"oldPassword\": \"vecchiapassword\", \"newPassword\": \"corta\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La password deve avere da 8 a 100 caratteri"));
        send(put("/api/v1/users/anna/password"), "{}").andExpect(status().isBadRequest());

        doThrow(new InvalidCredentialsException()).when(userAccountService).changePassword(any(), any());
        send(put("/api/v1/users/anna/password"), "{\"oldPassword\": \"sbagliata\", \"newPassword\": \"nuovapassword\"}")
                .andExpect(status().isUnauthorized());
    }

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
            String body) throws Exception {
        return mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
