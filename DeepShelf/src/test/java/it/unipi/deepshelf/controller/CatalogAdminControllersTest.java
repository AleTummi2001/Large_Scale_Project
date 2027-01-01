package it.unipi.deepshelf.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import it.unipi.deepshelf.dto.AuthorDTO;
import it.unipi.deepshelf.service.AuthorAdminService;
import it.unipi.deepshelf.service.BookAdminService;
import it.unipi.deepshelf.service.ConflictException;
import it.unipi.deepshelf.service.GenreAdminService;
import it.unipi.deepshelf.service.InvalidDataException;
import it.unipi.deepshelf.service.NotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest({BookAdminController.class, AuthorAdminController.class, GenreAdminController.class})
class CatalogAdminControllersTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookAdminService bookAdminService;

    @MockitoBean
    private AuthorAdminService authorAdminService;

    @MockitoBean
    private GenreAdminService genreAdminService;

    @Test
    void returnsTheAddressOfTheNewAuthor() throws Exception {
        when(authorAdminService.addAuthor(any()))
                .thenReturn(new AuthorDTO("1", "Elena Ferrante", null, null, null, null, null, null, 0));

        send("/api/v1/authors", "{\"name\": \"Elena Ferrante\"}")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/authors/1"))
                .andExpect(jsonPath("$.authorId").value("1"))
                .andExpect(jsonPath("$.country").doesNotExist());
    }

    @Test
    void explainsWhichFieldsAreMissing() throws Exception {
        send("/api/v1/authors", "{\"name\": \"  \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Il nome dell'autore è obbligatorio"));
        send("/api/v1/books", "{\"pages\": 0}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Il tipo è obbligatorio: BOOKS o COMICS; "
                        + "Il titolo è obbligatorio; Le pagine devono essere più di 0"));
        verifyNoInteractions(authorAdminService, bookAdminService);
    }

    @Test
    void rejectsUnreadableValuesAndInvalidData() throws Exception {
        when(bookAdminService.addBook(any())).thenThrow(new InvalidDataException("Autore non trovato"));

        send("/api/v1/authors", "{\"name\": \"A\", \"born\": \"ieri\"}").andExpect(status().isBadRequest());
        send("/api/v1/books", "{\"title\": \"A\", \"type\": \"MANGA\"}").andExpect(status().isBadRequest());
        send("/api/v1/books", "{\"title\": \"A\", \"type\": \"BOOKS\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Autore non trovato"));
    }

    @Test
    void updatesAnAuthorAndExplainsErrors() throws Exception {
        when(authorAdminService.updateAuthor(eq("1"), any()))
                .thenReturn(new AuthorDTO("1", "Nuovo", null, null, null, null, null, null, 0));
        when(bookAdminService.updateBook(eq("2"), any())).thenThrow(new NotFoundException("Libro non trovato"));

        mockMvc.perform(patch("/api/v1/authors/1").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Nuovo\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Nuovo"));
        mockMvc.perform(patch("/api/v1/books/2").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"A\"}"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.detail").value("Libro non trovato"));
        mockMvc.perform(patch("/api/v1/books/1").contentType(MediaType.APPLICATION_JSON).content("{\"pages\": 0}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void addsAGenreOrReportsThatItExists() throws Exception {
        when(genreAdminService.addGenre(any())).thenAnswer(call -> call.getArgument(0))
                .thenThrow(new ConflictException("Il genere esiste già: Solarpunk"));

        send("/api/v1/genres", "{\"name\": \"Solarpunk\"}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("Solarpunk"));
        send("/api/v1/genres", "{\"name\": \"Solarpunk\"}").andExpect(status().isConflict());
        send("/api/v1/genres", "{}").andExpect(status().isBadRequest());
    }

    private ResultActions send(String address, String body) throws Exception {
        return mockMvc.perform(post(address).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
