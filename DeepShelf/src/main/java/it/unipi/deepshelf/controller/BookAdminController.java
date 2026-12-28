package it.unipi.deepshelf.controller;

import java.net.URI;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import it.unipi.deepshelf.dto.BookCreateRequest;
import it.unipi.deepshelf.dto.BookDetailsDTO;
import it.unipi.deepshelf.service.BookAdminService;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/books")
@Tag(name = "Admin")
public class BookAdminController {

    private final BookAdminService bookAdminService;

    public BookAdminController(BookAdminService bookAdminService) {
        this.bookAdminService = bookAdminService;
    }

    @Operation(summary = "Aggiungi un libro o un fumetto",
            description = "Obbligatori titolo, tipo e autore (authorId oppure unknownAuthor).")
    @ApiResponse(responseCode = "201", description = "Aggiunto, con l'id assegnato")
    @ApiResponse(responseCode = "400", description = "Dati non validi",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping
    public ResponseEntity<BookDetailsDTO> addBook(@Valid @RequestBody BookCreateRequest request) {
        BookDetailsDTO created = bookAdminService.addBook(request);
        URI address = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").build(created.bookId());
        return ResponseEntity.created(address).body(created);
    }
}
