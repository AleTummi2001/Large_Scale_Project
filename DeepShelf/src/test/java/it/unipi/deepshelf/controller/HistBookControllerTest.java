package it.unipi.deepshelf.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import it.unipi.deepshelf.model.redis.HistBookEntry;
import it.unipi.deepshelf.service.HistBookService;
import it.unipi.deepshelf.service.HistBookUnavailableException;
import it.unipi.deepshelf.service.InvalidUsernameException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(HistBookController.class)
class HistBookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private HistBookService histBookService;

    @Test
    void showsTheBooksWithoutMissingCovers() throws Exception {
        when(histBookService.getHistBook("anna")).thenReturn(List.of(
                new HistBookEntry("2", "Second", null), new HistBookEntry("1", "First", "first.jpg")));

        mockMvc.perform(get("/api/v1/users/anna/histbook"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Second"))
                .andExpect(jsonPath("$[0].coverImage").doesNotExist())
                .andExpect(jsonPath("$[1].coverImage").value("first.jpg"));
    }

    @Test
    void explainsTheErrors() throws Exception {
        when(histBookService.getHistBook("a:b")).thenThrow(new InvalidUsernameException());
        when(histBookService.getHistBook("anna")).thenThrow(new HistBookUnavailableException());

        mockMvc.perform(get("/api/v1/users/a:b/histbook")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/users/anna/histbook")).andExpect(status().isServiceUnavailable());
    }
}
