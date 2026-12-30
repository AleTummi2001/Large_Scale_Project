package it.unipi.deepshelf.dto;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import it.unipi.deepshelf.util.InputText;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Past;

/** Dati personali modificabili (Q5). Si indicano solo i campi da cambiare; username e nome non si cambiano mai. */
public record UserUpdateRequest(
        @Schema(description = "Formato yyyy-MM-dd. Facoltativa", example = "2003-05-14")
        @Past(message = "La data di nascita deve essere nel passato")
        LocalDate birthDate,
        @Schema(description = "Facoltativa")
        @Email(message = "L'email non è valida")
        String email) {

    public UserUpdateRequest {
        email = InputText.clean(email);
    }
}
