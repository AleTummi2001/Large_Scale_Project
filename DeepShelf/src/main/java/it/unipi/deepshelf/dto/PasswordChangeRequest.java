package it.unipi.deepshelf.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Cambio di password: si manda la password attuale insieme alla nuova. */
public record PasswordChangeRequest(
        @NotNull(message = "La password attuale è obbligatoria")
        String oldPassword,
        @Schema(description = "Almeno 8 caratteri")
        @NotNull(message = "La nuova password è obbligatoria")
        @Size(min = 8, max = 100, message = "La password deve avere da 8 a 100 caratteri")
        String newPassword) {
}
