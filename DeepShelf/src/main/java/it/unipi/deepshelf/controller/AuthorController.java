package it.unipi.deepshelf.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import it.unipi.deepshelf.dto.AuthorDTO;
import it.unipi.deepshelf.service.AuthorService;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/authors")
@Tag(name = "Autori")
public class AuthorController {

    private final AuthorService authorService;

    public AuthorController(AuthorService authorService) {
        this.authorService = authorService;
    }

    @Operation(summary = "Informazioni sull'autore",
            description = "L'authorId si trova nella scheda del libro. L'autore unknown non lo ha.")
    @ApiResponse(responseCode = "200", description = "Informazioni sull'autore")
    @ApiResponse(responseCode = "404", description = "Autore non trovato",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/{authorId}")
    public AuthorDTO getAuthor(@PathVariable String authorId) {
        return authorService.getAuthor(authorId);
    }
}
