package it.unipi.deepshelf.controller;

import java.net.URI;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import it.unipi.deepshelf.dto.LoginRequest;
import it.unipi.deepshelf.dto.UserProfileDTO;
import it.unipi.deepshelf.dto.UserRegistrationRequest;
import it.unipi.deepshelf.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/users")
@Tag(name = "Utenti")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @Operation(summary = "Registra un utente",
            description = "Username, nome e cognome, data di nascita, email e password sono obbligatori.")
    @ApiResponse(responseCode = "201", description = "Registrato: restituisce il profilo, senza la password")
    @ApiResponse(responseCode = "400", description = "Dati non validi",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Username già in uso",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping
    public ResponseEntity<UserProfileDTO> register(@Valid @RequestBody UserRegistrationRequest request) {
        UserProfileDTO created = userService.register(request);
        URI address = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{username}").build(created.username());
        return ResponseEntity.created(address).body(created);
    }

    @Operation(summary = "Accedi",
            description = "Controlla username e password e restituisce il profilo. Non c'è sessione né token.")
    @ApiResponse(responseCode = "200", description = "Credenziali corrette")
    @ApiResponse(responseCode = "401", description = "Username o password non corretti",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping("/login")
    public UserProfileDTO login(@Valid @RequestBody LoginRequest request) {
        return userService.login(request);
    }
}
