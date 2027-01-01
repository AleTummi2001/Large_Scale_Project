package it.unipi.deepshelf.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record RatingCreateRequest(
        @NotBlank(message = "L'id del libro è obbligatorio") String bookId,
        @NotNull(message = "Il voto è obbligatorio") Integer rating) {
}
