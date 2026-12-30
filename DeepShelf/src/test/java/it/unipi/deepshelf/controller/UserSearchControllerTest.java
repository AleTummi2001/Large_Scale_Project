package it.unipi.deepshelf.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import it.unipi.deepshelf.dto.UserSearchItemDTO;
import it.unipi.deepshelf.service.InvalidDataException;
import it.unipi.deepshelf.service.UserSearchService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(UserSearchController.class)
class UserSearchControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserSearchService userSearchService;

    @Test
    void passesTheTextAndWhoIsSearching() throws Exception {
        when(userSearchService.search("@luc", "anna")).thenReturn(List.of(
                new UserSearchItemDTO("luca", "Luca Rossi", true), new UserSearchItemDTO("lucia", "Lucia Neri", false)));

        mockMvc.perform(get("/api/v1/users?search=@luc&username=anna"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].username").value("luca"))
                .andExpect(jsonPath("$[0].friend").value(true))
                .andExpect(jsonPath("$[1].friend").value(false));
        verify(userSearchService).search("@luc", "anna");
    }

    @Test
    void answers400ToAnInvalidSearch() throws Exception {
        when(userSearchService.search(null, null)).thenThrow(new InvalidDataException("Scrivi un nome"));

        mockMvc.perform(get("/api/v1/users"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Scrivi un nome"));
    }
}
