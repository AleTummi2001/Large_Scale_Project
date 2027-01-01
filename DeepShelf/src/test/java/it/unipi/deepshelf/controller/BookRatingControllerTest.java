package it.unipi.deepshelf.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.unipi.deepshelf.dto.BookRatingDTO;
import it.unipi.deepshelf.service.BookRatingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(BookRatingController.class)
class BookRatingControllerTest {

    private static final String BOOK = "665f1c2e8a1b2c3d4e5f6a7b";
    private static final String RATINGS = "/api/v1/users/anna/ratings";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookRatingService bookRatingService;

    @Test
    void answersWithTheNewAverage() throws Exception {
        when(bookRatingService.addRating("anna", BOOK, 8)).thenReturn(new BookRatingDTO(BOOK, 8, 8.0, 1));
        when(bookRatingService.changeRating("anna", BOOK, 6)).thenReturn(new BookRatingDTO(BOOK, 6, 6.0, 1));
        when(bookRatingService.removeRating("anna", BOOK)).thenReturn(new BookRatingDTO(BOOK, null, 0.0, 0));

        mockMvc.perform(post(RATINGS).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\": \"" + BOOK + "\", \"rating\": 8}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numRating").value(1));
        mockMvc.perform(put(RATINGS + "/" + BOOK).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\": 6}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rating").value(6.0));
        mockMvc.perform(delete(RATINGS + "/" + BOOK))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numRating").value(0))
                .andExpect(jsonPath("$.userRating").doesNotExist());
    }

    @Test
    void rejectsMissingAndDecimalVotes() throws Exception {
        for (String body : new String[] {"{}", "{\"rating\": 7.5}", "{\"rating\": \"otto\"}"}) {
            mockMvc.perform(put(RATINGS + "/" + BOOK).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(bookRatingService);
    }
}
