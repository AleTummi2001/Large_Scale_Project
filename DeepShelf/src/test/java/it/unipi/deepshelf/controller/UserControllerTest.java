package it.unipi.deepshelf.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import it.unipi.deepshelf.dto.UserProfileDTO;
import it.unipi.deepshelf.service.InvalidCredentialsException;
import it.unipi.deepshelf.service.UserService;
import it.unipi.deepshelf.service.UsernameTakenException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(UserController.class)
class UserControllerTest {

    private static final String VALID = """
            {"username": "ginevra", "fullName": "Ginevra Guidi", "birthDate": "2003-05-14",
             "email": "ginevra@example.com", "password": "segreta123"}""";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @Test
    void registersAndReturnsTheProfileWithoutThePassword() throws Exception {
        when(userService.register(any())).thenReturn(profile());

        send("/api/v1/users", VALID)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/users/ginevra"))
                .andExpect(jsonPath("$.username").value("ginevra"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void explainsWhichFieldsAreWrong() throws Exception {
        send("/api/v1/users", """
                {"username": "ginevra", "fullName": "Ginevra", "birthDate": "2999-01-01",
                 "email": "non-una-email", "password": "corta"}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("L'email non è valida; "
                        + "La data di nascita deve essere nel passato; "
                        + "La password deve avere da 8 a 100 caratteri"));
        send("/api/v1/users", "{}").andExpect(status().isBadRequest());
        verifyNoInteractions(userService);
    }

    @Test
    void answers409WhenTheUsernameIsTaken() throws Exception {
        when(userService.register(any())).thenThrow(new UsernameTakenException("ginevra"));

        send("/api/v1/users", VALID)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Lo username «ginevra» è già in uso"));
    }

    @Test
    void logsIn() throws Exception {
        when(userService.login(any())).thenReturn(profile());

        send("/api/v1/users/login", "{\"username\": \"ginevra\", \"password\": \"segreta123\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Ginevra Guidi"));
    }

    @Test
    void answers401WithWrongCredentials() throws Exception {
        when(userService.login(any())).thenThrow(new InvalidCredentialsException());

        send("/api/v1/users/login", "{\"username\": \"ginevra\", \"password\": \"sbagliata\"}")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Username o password non corretti"));
        send("/api/v1/users/login", "{\"username\": \"ginevra\"}").andExpect(status().isBadRequest());
    }

    private static UserProfileDTO profile() {
        return new UserProfileDTO("ginevra", "Ginevra Guidi", "2003-05-14", "ginevra@example.com",
                Instant.parse("2026-12-30T09:00:00Z"), "USER");
    }

    private ResultActions send(String address, String body) throws Exception {
        return mockMvc.perform(post(address).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
