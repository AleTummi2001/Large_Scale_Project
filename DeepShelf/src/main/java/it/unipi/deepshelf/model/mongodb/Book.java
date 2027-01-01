package it.unipi.deepshelf.model.mongodb;

import java.util.ArrayList;
import java.util.List;

import it.unipi.deepshelf.util.SearchWords;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.IndexDirection;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "books")
@CompoundIndex(name = "author.fullName", def = "{'author.fullName': 1}")
// Lo stesso ordine della ricerca per voto: vedi docs/indice-rating.md
@CompoundIndex(name = "rating_title_id", def = "{'rating': -1, 'title': 1, '_id': 1}")
@Getter
@Setter
@NoArgsConstructor
public class Book {
    public static final String TYPE_BOOKS = "Books";
    public static final String TYPE_COMICS = "Comics";
    @Id
    @Setter(AccessLevel.NONE)
    private String bookId;

    private String title;

    @Indexed
    @Setter(AccessLevel.NONE)
    private List<String> titleWords;

    private String coverImage;
    private BookAuthor author;

    @Indexed
    @Setter(AccessLevel.NONE)
    private List<String> authorWords;

    @Indexed
    private List<String> genres = new ArrayList<>();

    @Indexed
    private Integer publishYear;

    private int numRating;

    private double rating;

    private List<Comment> comments = new ArrayList<>();

    @Indexed(direction = IndexDirection.DESCENDING)
    private long shelfInstance;

    private String description;
    private String language;
    private List<String> characters;
    private Integer pages;
    private String publisher;
    private List<String> awards;
    private List<String> settings;
    private Double price;

    @Indexed(partialFilter = "{'penciler': {'$exists': true}}")
    private List<String> penciler;

    @Indexed(partialFilter = "{'coverArtist': {'$exists': true}}")
    private List<String> coverArtist;

    private List<String> editor;
    private List<String> colourist;
    private List<String> series;

    public void setTitle(String title) {
        this.title = title;
        this.titleWords = SearchWords.of(title);
    }

    public void setAuthor(BookAuthor author) {
        this.author = author;
        this.authorWords = author == null ? List.of() : SearchWords.of(author.getFullName());
    }
}
