package it.unipi.deepshelf.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import it.unipi.deepshelf.dto.AuthorDTO;
import it.unipi.deepshelf.dto.BookDetailsDTO;
import it.unipi.deepshelf.dto.CommentsResult;
import it.unipi.deepshelf.model.mongodb.Book;
import it.unipi.deepshelf.model.mongodb.BookAuthor;
import it.unipi.deepshelf.model.mongodb.Comment;
import it.unipi.deepshelf.service.AuthorService;
import it.unipi.deepshelf.service.BookDetailsService;
import it.unipi.deepshelf.service.CommentService;
import it.unipi.deepshelf.service.InvalidOffsetException;
import it.unipi.deepshelf.service.NotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({BookDetailsController.class, CommentController.class, AuthorController.class})
class CatalogReadControllersTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookDetailsService bookDetailsService;

    @MockitoBean
    private CommentService commentService;

    @MockitoBean
    private AuthorService authorService;

    @Test
    void omitsTheMissingFieldsOfABook() throws Exception {
        Book book = new Book();
        book.setTitle("Strange Tales");
        book.setAuthor(BookAuthor.unknown());
        when(bookDetailsService.getDetails("1")).thenReturn(BookDetailsDTO.fromBook(book));

        mockMvc.perform(get("/api/v1/books/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.author.fullName").value("unknown"))
                .andExpect(jsonPath("$.author.authorId").doesNotExist())
                .andExpect(jsonPath("$.penciler").doesNotExist())
                .andExpect(jsonPath("$.comments").doesNotExist());
    }

    @Test
    void readsTheOffsetOfTheComments() throws Exception {
        when(commentService.getComments("1", 0))
                .thenReturn(new CommentsResult(List.of(new Comment("anna", "Bellissimo")), true));
        when(commentService.getComments("1", 20)).thenReturn(new CommentsResult(List.of(), false));
        when(commentService.getComments("1", -1)).thenThrow(new InvalidOffsetException());

        mockMvc.perform(get("/api/v1/books/1/comments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comments[0].username").value("anna"))
                .andExpect(jsonPath("$.hasMore").value(true));
        mockMvc.perform(get("/api/v1/books/1/comments?offset=20"))
                .andExpect(jsonPath("$.hasMore").value(false));
        mockMvc.perform(get("/api/v1/books/1/comments?offset=-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("L'offset non può essere negativo"));
    }

    @Test
    void addsAComment() throws Exception {
        when(commentService.addComment("1", "anna", "Bellissimo!")).thenReturn(new Comment("anna", "Bellissimo!"));

        mockMvc.perform(post("/api/v1/books/1/comments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"anna\", \"text\": \"Bellissimo!\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.commentId").isNotEmpty())
                .andExpect(jsonPath("$.username").value("anna"))
                .andExpect(jsonPath("$.text").value("Bellissimo!"));
    }

    @Test
    void rejectsACommentWithoutTextOrTooLong() throws Exception {
        when(commentService.addComment("1", "anna", "a".repeat(1000))).thenReturn(new Comment("anna", "a"));

        mockMvc.perform(post("/api/v1/books/1/comments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\": \" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail")
                        .value("Il testo del commento è obbligatorio; Lo username è obbligatorio"));
        mockMvc.perform(post("/api/v1/books/1/comments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"anna\", \"text\": \"" + "a".repeat(1001) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Il commento può avere al massimo 1000 caratteri"));
        mockMvc.perform(post("/api/v1/books/1/comments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\": \"anna\", \"text\": \"" + "a".repeat(1000) + "\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void answers404ToAMissingAuthor() throws Exception {
        when(authorService.getAuthor("1"))
                .thenReturn(new AuthorDTO("1", "Jack Kirby", null, null, null, null, null, null, 0));
        when(authorService.getAuthor("2")).thenThrow(new NotFoundException("Autore non trovato"));

        mockMvc.perform(get("/api/v1/authors/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Jack Kirby"));
        mockMvc.perform(get("/api/v1/authors/2"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Autore non trovato"));
    }
}
