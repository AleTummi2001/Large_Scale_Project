package it.unipi.deepshelf.dto;

import java.time.LocalDate;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import it.unipi.deepshelf.util.InputText;

/** Q33. Si indicano solo i campi da cambiare; l'id non si cambia. */
public record AuthorUpdateRequest(
        @Schema(example = "Elena Ferrante")
        String name,
        String gender,
        String about,
        @Schema(description = "Formato yyyy-MM-dd")
        LocalDate born,
        @Schema(description = "Formato yyyy-MM-dd")
        LocalDate died,
        String website,
        String country,
        @Schema(description = "Nomi dei campi da togliere dall'autore", example = "[\"website\"]")
        List<String> remove) {

    public AuthorUpdateRequest {
        name = InputText.strip(name);
        gender = InputText.strip(gender);
        about = InputText.strip(about);
        website = InputText.strip(website);
        country = InputText.strip(country);
        remove = InputText.clean(remove);
    }
}
