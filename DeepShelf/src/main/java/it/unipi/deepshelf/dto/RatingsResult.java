package it.unipi.deepshelf.dto;

import java.util.List;

import it.unipi.deepshelf.model.mongodb.UserRating;

/** Una pagina di voti («show more» degli ultimi votati) e hasMore: ce ne sono altri? */
public record RatingsResult(List<UserRating> ratings, boolean hasMore) {
}
