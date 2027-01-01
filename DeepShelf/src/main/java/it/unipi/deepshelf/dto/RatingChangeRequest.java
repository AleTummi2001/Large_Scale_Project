package it.unipi.deepshelf.dto;

import jakarta.validation.constraints.NotNull;

public record RatingChangeRequest(@NotNull(message = "Il voto è obbligatorio") Integer rating) {
}
