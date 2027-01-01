package it.unipi.deepshelf.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import it.unipi.deepshelf.dto.GenreDTO;
import it.unipi.deepshelf.service.GenreAdminService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/genres")
@Tag(name = "Admin")
public class GenreAdminController {

    private final GenreAdminService genreAdminService;

    public GenreAdminController(GenreAdminService genreAdminService) {
        this.genreAdminService = genreAdminService;
    }

    @Operation(summary = "Aggiungi un genere",
            description = "Poi si può assegnare ai libri. Un genere non si rinomina e non si elimina dall'elenco.")
    @ApiResponse(responseCode = "201", description = "Aggiunto")
    @ApiResponse(responseCode = "400", description = "Nome mancante",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Il genere esiste già",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GenreDTO addGenre(@Valid @RequestBody GenreDTO request) {
        return genreAdminService.addGenre(request);
    }
}
