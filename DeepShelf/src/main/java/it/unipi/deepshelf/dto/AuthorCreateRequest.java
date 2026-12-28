package it.unipi.deepshelf.dto;

import java.time.LocalDate;

import io.swagger.v3.oas.annotations.media.Schema;
import it.unipi.deepshelf.util.InputText;
import jakarta.validation.constraints.NotNull;

public record AuthorCreateRequest(
        @Schema(description = "Unico campo obbligatorio", example = "Elena Ferrante")
        @NotNull(message = "Il nome dell'autore è obbligatorio")
        String name,
        String gender,
        String about,
        @Schema(description = "Formato yyyy-MM-dd")
        LocalDate born,
        @Schema(description = "Formato yyyy-MM-dd")
        LocalDate died,
        String website,
        String country) {

    public AuthorCreateRequest {
        name = InputText.clean(name);
        gender = InputText.clean(gender);
        about = InputText.clean(about);
        website = InputText.clean(website);
        country = InputText.clean(country);
    }
}
