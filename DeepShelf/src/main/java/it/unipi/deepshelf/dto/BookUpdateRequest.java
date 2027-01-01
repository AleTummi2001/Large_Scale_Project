package it.unipi.deepshelf.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import it.unipi.deepshelf.util.InputText;
import jakarta.validation.constraints.Positive;

/** Q31. Si indicano solo i campi da cambiare; id e tipo non si cambiano. */
public record BookUpdateRequest(
        String title,
        @Schema(description = "Id del nuovo autore. In alternativa, unknownAuthor")
        String authorId,
        @Schema(description = "true se l'autore non è noto. In alternativa, authorId")
        Boolean unknownAuthor,
        String coverImage,
        @Schema(description = "L'elenco completo dei generi dopo la modifica, senza Books e Comics")
        List<String> genres,
        Integer publishYear,
        String description,
        String language,
        List<String> characters,
        @Positive(message = "Le pagine devono essere più di 0")
        Integer pages,
        String publisher,
        List<String> awards,
        List<String> settings,
        @Positive(message = "Il prezzo deve essere maggiore di 0")
        Double price,
        @Schema(description = "Solo fumetti")
        List<String> penciler,
        @Schema(description = "Solo fumetti")
        List<String> coverArtist,
        @Schema(description = "Solo fumetti")
        List<String> editor,
        @Schema(description = "Solo fumetti")
        List<String> colourist,
        @Schema(description = "Solo fumetti")
        List<String> series,
        @Schema(description = "Nomi dei campi da togliere dal libro", example = "[\"coverImage\"]")
        List<String> remove) {

    public BookUpdateRequest {
        title = InputText.strip(title);
        authorId = InputText.strip(authorId);
        coverImage = InputText.strip(coverImage);
        genres = InputText.strip(genres);
        description = InputText.strip(description);
        language = InputText.strip(language);
        characters = InputText.strip(characters);
        publisher = InputText.strip(publisher);
        awards = InputText.strip(awards);
        settings = InputText.strip(settings);
        penciler = InputText.strip(penciler);
        coverArtist = InputText.strip(coverArtist);
        editor = InputText.strip(editor);
        colourist = InputText.strip(colourist);
        series = InputText.strip(series);
        remove = InputText.clean(remove);
    }
}
