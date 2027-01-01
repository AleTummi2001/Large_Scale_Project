package it.unipi.deepshelf.controller;

import java.net.URI;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import it.unipi.deepshelf.dto.AuthorCreateRequest;
import it.unipi.deepshelf.dto.AuthorDTO;
import it.unipi.deepshelf.dto.AuthorUpdateRequest;
import it.unipi.deepshelf.service.AuthorAdminService;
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
@RequestMapping("/authors")
@Tag(name = "Admin")
public class AuthorAdminController {

    private final AuthorAdminService authorAdminService;

    public AuthorAdminController(AuthorAdminService authorAdminService) {
        this.authorAdminService = authorAdminService;
    }

    @Operation(summary = "Aggiungi un autore",
            description = "Obbligatorio solo il nome.")
    @ApiResponse(responseCode = "201", description = "Aggiunto, con l'id assegnato")
    @ApiResponse(responseCode = "400", description = "Dati non validi",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping
    public ResponseEntity<AuthorDTO> addAuthor(@Valid @RequestBody AuthorCreateRequest request) {
        AuthorDTO created = authorAdminService.addAuthor(request);
        URI address = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").build(created.authorId());
        return ResponseEntity.created(address).body(created);
    }

    @Operation(summary = "Modifica un autore",
            description = "Si indicano solo i campi da cambiare. Il nome nuovo arriva ai suoi libri tramite sync_log.")
    @ApiResponse(responseCode = "200", description = "Modificato: restituisce i dati nuovi")
    @ApiResponse(responseCode = "400", description = "Dati non validi",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Autore non trovato",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @PatchMapping("/{authorId}")
    public AuthorDTO updateAuthor(@PathVariable String authorId, @Valid @RequestBody AuthorUpdateRequest request) {
        return authorAdminService.updateAuthor(authorId, request);
    }
}
