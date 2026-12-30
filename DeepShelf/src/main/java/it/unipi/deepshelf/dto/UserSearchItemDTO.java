package it.unipi.deepshelf.dto;

/** Un risultato della ricerca utenti. friend = true se è già tra gli amici di chi cerca: niente bottone «Invia richiesta». */
public record UserSearchItemDTO(String username, String fullName, boolean friend) {
}
