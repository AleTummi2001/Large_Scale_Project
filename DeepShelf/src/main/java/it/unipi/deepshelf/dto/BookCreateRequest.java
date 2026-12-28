package it.unipi.deepshelf.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import it.unipi.deepshelf.util.InputText;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record BookCreateRequest(
        @Schema(description = "Obbligatorio", example = "L'amica geniale")
        @NotNull(message = "Il titolo è obbligatorio")
        String title,
        @Schema(description = "Obbligatorio: BOOKS o COMICS", allowableValues = {"BOOKS", "COMICS"})
        @NotNull(message = "Il tipo è obbligatorio: BOOKS o COMICS")
        BookType type,
        @Schema(description = "Id di un autore del catalogo. In alternativa, unknownAuthor")
        String authorId,
        @Schema(description = "true se l'autore non è noto. In alternativa, authorId")
        Boolean unknownAuthor,
        String coverImage,
        @Schema(description = "Generi già presenti nel catalogo, senza Books e Comics")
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
        @Schema(description = "Solo COMICS")
        List<String> penciler,
        @Schema(description = "Solo COMICS")
        List<String> coverArtist,
        @Schema(description = "Solo COMICS")
        List<String> editor,
        @Schema(description = "Solo COMICS")
        List<String> colourist,
        @Schema(description = "Solo COMICS")
        List<String> series) {

    public BookCreateRequest {
        title = InputText.clean(title);
        authorId = InputText.clean(authorId);
        coverImage = InputText.clean(coverImage);
        genres = InputText.clean(genres);
        description = InputText.clean(description);
        language = InputText.clean(language);
        characters = InputText.clean(characters);
        publisher = InputText.clean(publisher);
        awards = InputText.clean(awards);
        settings = InputText.clean(settings);
        penciler = InputText.clean(penciler);
        coverArtist = InputText.clean(coverArtist);
        editor = InputText.clean(editor);
        colourist = InputText.clean(colourist);
        series = InputText.clean(series);
    }
}
