package it.unipi.deepshelf.dto;

import java.util.List;

import it.unipi.deepshelf.model.mongodb.SharedBook;
import it.unipi.deepshelf.model.mongodb.UserRating;

/** La pagina di un utente (Q3). Niente email, data di nascita né password: sono dati privati. */
public record UserPageDTO(
        String username,
        String fullName,
        int shelfCount,
        int friendsCount,
        List<UserRating> lastRated,
        boolean hasMoreRated,
        List<SharedBook> lastShared) {
}
