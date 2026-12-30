package it.unipi.deepshelf.model.mongodb;

import java.util.List;

/** Risultato della lettura del profilo: solo i campi che servono alla pagina, con i conteggi già calcolati da MongoDB. */
public record UserPageView(
        String username,
        String fullName,
        int shelfCount,
        int friendsCount,
        List<UserRating> lastRated,
        List<SharedBook> lastShared) {
}
