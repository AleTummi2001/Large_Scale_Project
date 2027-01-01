package it.unipi.deepshelf.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import it.unipi.deepshelf.util.InputText;
import jakarta.validation.constraints.NotNull;

public record GenreDTO(
        @Schema(description = "Il nome è anche l'id del genere", example = "Solarpunk")
        @NotNull(message = "Il nome del genere è obbligatorio")
        String name) {

    public GenreDTO {
        name = InputText.clean(name);
    }
}
