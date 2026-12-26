package it.unipi.deepshelf.controller;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import it.unipi.deepshelf.model.redis.HistBookEntry;
import it.unipi.deepshelf.service.HistBookService;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/users/{username}/histbook")
@Tag(name = "Cronologia")
public class HistBookController {

    private final HistBookService histBookService;

    public HistBookController(HistBookService histBookService) {
        this.histBookService = histBookService;
    }

    @Operation(summary = "Ultimi libri visti",
            description = "Al massimo 20 libri, dall'ultimo aperto. Vuota se l'utente non ne ha aperti.")
    @ApiResponse(responseCode = "200", description = "Ultimi libri visti")
    @ApiResponse(responseCode = "400", description = "Username non valido",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "503", description = "Redis non risponde",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping
    public List<HistBookEntry> getHistBook(@PathVariable String username) {
        return histBookService.getHistBook(username);
    }
}
