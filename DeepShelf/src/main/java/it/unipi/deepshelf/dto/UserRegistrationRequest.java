package it.unipi.deepshelf.dto;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import it.unipi.deepshelf.util.InputText;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

public record UserRegistrationRequest(
        @Schema(description = "Da 3 a 30 caratteri: lettere, numeri, punto, trattino e trattino basso. Si salva in minuscolo",
                example = "ginevra.guidi")
        @NotNull(message = "Lo username è obbligatorio")
        String username,
        @Schema(example = "Ginevra Guidi")
        @NotNull(message = "Il nome e cognome sono obbligatori")
        String fullName,
        @Schema(description = "Formato yyyy-MM-dd", example = "2003-05-14")
        @NotNull(message = "La data di nascita è obbligatoria")
        @Past(message = "La data di nascita deve essere nel passato")
        LocalDate birthDate,
        @NotNull(message = "L'email è obbligatoria")
        @Email(message = "L'email non è valida")
        String email,
        @Schema(description = "Almeno 8 caratteri")
        @NotNull(message = "La password è obbligatoria")
        @Size(min = 8, max = 100, message = "La password deve avere da 8 a 100 caratteri")
        String password) {

    public UserRegistrationRequest {
        username = InputText.clean(username);
        fullName = InputText.clean(fullName);
        email = InputText.clean(email);
    }
}
