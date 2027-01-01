package it.unipi.deepshelf.controller;

import java.net.URI;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import it.unipi.deepshelf.dto.BookCreateRequest;
import it.unipi.deepshelf.dto.BookDetailsDTO;
import it.unipi.deepshelf.dto.BookUpdateRequest;
import it.unipi.deepshelf.service.BookAdminService;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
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

    @Operation(summary = "Modifica un libro",
            description = "Si indicano solo i campi da cambiare. Id e tipo non si cambiano. In genres va l'elenco completo.")
    @ApiResponse(responseCode = "200", description = "Modificato: restituisce i dati nuovi")
    @ApiResponse(responseCode = "400", description = "Dati non validi",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Libro non trovato",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @PatchMapping("/{bookId}")
    public BookDetailsDTO updateBook(@PathVariable String bookId, @Valid @RequestBody BookUpdateRequest request) {
        return bookAdminService.updateBook(bookId, request);
    }
}
