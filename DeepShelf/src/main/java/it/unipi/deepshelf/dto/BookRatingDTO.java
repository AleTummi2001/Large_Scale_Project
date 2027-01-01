package it.unipi.deepshelf.dto;

/** userRating manca dopo la cancellazione; rating e numRating mancano se la media si aggiornerà dal log. */
public record BookRatingDTO(String bookId, Integer userRating, Double rating, Integer numRating) {
}
