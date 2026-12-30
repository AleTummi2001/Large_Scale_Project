package it.unipi.deepshelf.controller;

import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import it.unipi.deepshelf.dto.UserSearchItemDTO;
import it.unipi.deepshelf.service.UserSearchService;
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
    @GetMapping
    public List<UserSearchItemDTO> search(
            @Parameter(description = "Esempi: @luc oppure luca ross", example = "@luc")
            @RequestParam(required = false) String search,
            @Parameter(description = "Chi cerca: i suoi amici sono segnalati e lui non compare. Facoltativo")
            @RequestParam(required = false) String username) {
        return userSearchService.search(search, username);
    }
}
