package it.unipi.deepshelf.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import it.unipi.deepshelf.dto.PasswordChangeRequest;
import it.unipi.deepshelf.dto.UserProfileDTO;
import it.unipi.deepshelf.dto.UserUpdateRequest;
import it.unipi.deepshelf.service.UserAccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/users/{username}")
@Tag(name = "Utenti")
public class UserAccountController {

    private final UserAccountService userAccountService;

    public UserAccountController(UserAccountService userAccountService) {
        this.userAccountService = userAccountService;
    }

    @Operation(summary = "Modifica data di nascita o email",
            description = "Si indicano solo i campi da cambiare (almeno uno). Username e nome non si possono cambiare.")
    @ApiResponse(responseCode = "200", description = "Modificato: restituisce il profilo")
    @ApiResponse(responseCode = "400", description = "Dati non validi",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Utente non trovato",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @PatchMapping
    public UserProfileDTO updateDetails(@PathVariable String username, @Valid @RequestBody UserUpdateRequest request) {
        return userAccountService.updateDetails(username, request);
    }

    @Operation(summary = "Cambia la password",
            description = "Si manda la password attuale e la nuova. Non c'è la conferma via mail.")
    @ApiResponse(responseCode = "204", description = "Password cambiata")
    @ApiResponse(responseCode = "400", description = "Nuova password non valida",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "La password attuale non è giusta",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Utente non trovato",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@PathVariable String username, @Valid @RequestBody PasswordChangeRequest request) {
        userAccountService.changePassword(username, request);
    }
}
