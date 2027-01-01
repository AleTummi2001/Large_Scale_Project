package it.unipi.deepshelf.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import it.unipi.deepshelf.dto.BookRatingDTO;
import it.unipi.deepshelf.dto.RatingChangeRequest;
import it.unipi.deepshelf.dto.RatingCreateRequest;
import it.unipi.deepshelf.service.BookRatingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/users/{username}/ratings")
@Tag(name = "Voti")
public class BookRatingController {

    private final BookRatingService bookRatingService;

    public BookRatingController(BookRatingService bookRatingService) {
        this.bookRatingService = bookRatingService;
    }

    @Operation(summary = "Vota un libro", description = "Voto intero da 1 a 10, uno solo per libro.")
    @ApiResponse(responseCode = "201", description = "Votato, con la nuova media del libro")
    @ApiResponse(responseCode = "400", description = "Voto non valido o libro già votato",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Utente o libro non trovato",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookRatingDTO addRating(@PathVariable String username, @Valid @RequestBody RatingCreateRequest request) {
        return bookRatingService.addRating(username, request.bookId(), request.rating());
    }

    @Operation(summary = "Modifica un voto")
    @ApiResponse(responseCode = "200", description = "Modificato, con la nuova media del libro")
    @ApiResponse(responseCode = "400", description = "Voto o id del libro non valido",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Voto non trovato",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @PutMapping("/{bookId}")
    public BookRatingDTO changeRating(@PathVariable String username, @PathVariable String bookId,
                                      @Valid @RequestBody RatingChangeRequest request) {
        return bookRatingService.changeRating(username, bookId, request.rating());
    }

    @Operation(summary = "Cancella un voto")
    @ApiResponse(responseCode = "200", description = "Cancellato, con la nuova media del libro")
    @ApiResponse(responseCode = "400", description = "Id del libro non valido",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Voto non trovato",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @DeleteMapping("/{bookId}")
    public BookRatingDTO removeRating(@PathVariable String username, @PathVariable String bookId) {
        return bookRatingService.removeRating(username, bookId);
    }
}
