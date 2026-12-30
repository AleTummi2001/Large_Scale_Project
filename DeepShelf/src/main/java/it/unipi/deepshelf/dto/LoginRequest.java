package it.unipi.deepshelf.dto;

import jakarta.validation.constraints.NotNull;

public record LoginRequest(
        @NotNull(message = "Lo username è obbligatorio")
        String username,
        @NotNull(message = "La password è obbligatoria")
        String password) {
}
