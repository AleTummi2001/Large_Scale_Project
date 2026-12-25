package it.unipi.deepshelf.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import it.unipi.deepshelf.dto.BookPreviewDTO;
import it.unipi.deepshelf.dto.BookSearchRequest;
import it.unipi.deepshelf.dto.BookSearchResult;
import it.unipi.deepshelf.dto.BookSort;
import it.unipi.deepshelf.dto.BookType;
import it.unipi.deepshelf.service.BookSearchService;
import it.unipi.deepshelf.service.InvalidSearchException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(BookController.class)
class BookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookSearchService service;

    @Test
    void readsTheFiltersFromTheUrl() throws Exception {
        when(service.search(any())).thenReturn(new BookSearchResult(List.of(new BookPreviewDTO(
                "1", "Hunger Dogs", null, "Jack Kirby", 1985, 0, 0)), true));

        mockMvc.perform(get("/api/v1/books?title=hunger&type=COMICS&yearFrom=1980&sort=RATING&offset=20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.books[0].title").value("Hunger Dogs"))
                .andExpect(jsonPath("$.books[0].coverImage").doesNotExist())
                .andExpect(jsonPath("$.hasMore").value(true));

        verify(service).search(new BookSearchRequest("hunger", null, null, BookType.COMICS, 1980, null,
                null, null, BookSort.RATING, 20));
    }

    @Test
    void answers400ToAnInvalidSearch() throws Exception {
        when(service.search(any())).thenThrow(new InvalidSearchException("Compila almeno un campo oltre al tipo"));

        mockMvc.perform(get("/api/v1/books"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Compila almeno un campo oltre al tipo"));
        mockMvc.perform(get("/api/v1/books?type=MAGAZINE")).andExpect(status().isBadRequest());
    }
}
