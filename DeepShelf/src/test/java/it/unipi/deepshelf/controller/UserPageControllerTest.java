package it.unipi.deepshelf.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import it.unipi.deepshelf.dto.RatingsResult;
import it.unipi.deepshelf.dto.UserPageDTO;
import it.unipi.deepshelf.model.mongodb.SharedBook;
import it.unipi.deepshelf.model.mongodb.UserRating;
import it.unipi.deepshelf.service.InvalidOffsetException;
import it.unipi.deepshelf.service.NotFoundException;
import it.unipi.deepshelf.service.UserPageService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(UserPageController.class)
class UserPageControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserPageService userPageService;

    @Test
    void showsThePageWithoutPrivateData() throws Exception {
        when(userPageService.getPage("anna")).thenReturn(new UserPageDTO("anna", "Anna Verdi", 3, 2,
                List.of(new UserRating("1", 9, "Dune", null)), true, List.of(new SharedBook("2", "Emma", "e.jpg"))));

        mockMvc.perform(get("/api/v1/users/anna"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Anna Verdi"))
                .andExpect(jsonPath("$.shelfCount").value(3))
                .andExpect(jsonPath("$.friendsCount").value(2))
                .andExpect(jsonPath("$.lastRated[0].rating").value(9))
                .andExpect(jsonPath("$.lastRated[0].coverImage").doesNotExist())
                .andExpect(jsonPath("$.hasMoreRated").value(true))
                .andExpect(jsonPath("$.lastShared[0].title").value("Emma"))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void answers404ToAMissingUser() throws Exception {
        when(userPageService.getPage("nessuno")).thenThrow(new NotFoundException("Utente non trovato"));

        mockMvc.perform(get("/api/v1/users/nessuno"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Utente non trovato"));
    }

    @Test
    void readsTheOffsetOfTheRatings() throws Exception {
        when(userPageService.getRatings("anna", 0)).thenReturn(
                new RatingsResult(List.of(new UserRating("1", 7, "Dune", null)), true));
        when(userPageService.getRatings("anna", -1)).thenThrow(new InvalidOffsetException());

        mockMvc.perform(get("/api/v1/users/anna/ratings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ratings[0].title").value("Dune"))
                .andExpect(jsonPath("$.hasMore").value(true));
        mockMvc.perform(get("/api/v1/users/anna/ratings?offset=-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("L'offset non può essere negativo"));
    }
}
