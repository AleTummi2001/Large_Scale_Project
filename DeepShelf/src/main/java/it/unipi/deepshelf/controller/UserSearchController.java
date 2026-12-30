package it.unipi.deepshelf.controller;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import it.unipi.deepshelf.dto.UserSearchItemDTO;
import it.unipi.deepshelf.service.UserSearchService;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/users")
@Tag(name = "Utenti")
public class UserSearchController {

    private final UserSearchService userSearchService;

    public UserSearchController(UserSearchService userSearchService) {
        this.userSearchService = userSearchService;
    }

    @Operation(summary = "Cerca utenti",
            description = "Con @ all'inizio cerca per username (inizio), altrimenti per nome e cognome. Massimo 20 risultati.")
    @ApiResponse(responseCode = "200", description = "Gli utenti trovati (al massimo 20)")
    @ApiResponse(responseCode = "400", description = "Testo di ricerca vuoto o non valido",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Chi cerca non esiste",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping
    public List<UserSearchItemDTO> search(
            @Parameter(description = "Esempi: @luc oppure luca ross", example = "@luc")
            @RequestParam(required = false) String search,
            @Parameter(description = "Chi cerca: i suoi amici sono segnalati e lui non compare. Facoltativo")
            @RequestParam(required = false) String username) {
        return userSearchService.search(search, username);
    }
}
