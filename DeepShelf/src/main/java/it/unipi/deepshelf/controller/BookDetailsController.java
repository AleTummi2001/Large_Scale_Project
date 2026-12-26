package it.unipi.deepshelf.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import it.unipi.deepshelf.dto.BookDetailsDTO;
import it.unipi.deepshelf.service.BookDetailsService;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/books")
@Tag(name = "Libri")
public class BookDetailsController {

    private final BookDetailsService bookDetailsService;

    public BookDetailsController(BookDetailsService bookDetailsService) {
        this.bookDetailsService = bookDetailsService;
    }

    @Operation(summary = "Scheda del libro",
            description = "Tutte le informazioni del libro. I commenti si leggono a parte.")
    @ApiResponse(responseCode = "200", description = "Scheda del libro")
    @ApiResponse(responseCode = "404", description = "Libro non trovato",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/{bookId}")
    public BookDetailsDTO getDetails(@PathVariable String bookId) {
        return bookDetailsService.getDetails(bookId);
    }
}
