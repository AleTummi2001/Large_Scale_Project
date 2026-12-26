package it.unipi.deepshelf.dto;

import it.unipi.deepshelf.model.mongodb.Author;

public record AuthorDTO(
        String authorId,
        String name,
        String gender,
        String about,
        String born,
        String died,
        String website,
        String country,
        long shelfInstance) {

    public static AuthorDTO fromAuthor(Author author) {
        return new AuthorDTO(author.getAuthorId(), author.getName(), author.getGender(), author.getAbout(),
                author.getBorn(), author.getDied(), author.getWebsite(), author.getCountry(),
                author.getShelfInstance());
    }
}
