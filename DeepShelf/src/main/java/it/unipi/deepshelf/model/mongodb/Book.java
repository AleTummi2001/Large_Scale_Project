package it.unipi.deepshelf.model.mongodb;

import java.util.ArrayList;
import java.util.List;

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
@Getter
@Setter
@NoArgsConstructor
public class Book {
    public static final String TYPE_BOOKS = "Books";
    public static final String TYPE_COMICS = "Comics";
    @Id
    @Setter(AccessLevel.NONE)
    private String bookId;

    @Indexed
    private String title;
    private String coverImage;
    private BookAuthor author;

    @Indexed
    private List<String> genres = new ArrayList<>();

    @Indexed
    private Integer publishYear;

    private int numRating;

    @Indexed(direction = IndexDirection.DESCENDING)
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
}
