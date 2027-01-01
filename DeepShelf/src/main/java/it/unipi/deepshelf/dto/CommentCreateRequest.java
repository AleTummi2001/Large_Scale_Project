package it.unipi.deepshelf.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CommentCreateRequest(
        @NotBlank(message = "Lo username è obbligatorio") String username,
        @NotBlank(message = "Il testo del commento è obbligatorio")
        @Size(max = 1000, message = "Il commento può avere al massimo 1000 caratteri") String text) {
}
