package it.unipi.deepshelf.repository.mongodb;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import it.unipi.deepshelf.dto.BookSearchRequest;
import it.unipi.deepshelf.dto.BookSort;
import it.unipi.deepshelf.model.mongodb.Book;
import it.unipi.deepshelf.util.SearchWords;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

@Repository
public class BookSearchRepository {

    // _id alla fine: a parità di titolo o voto l'ordine resta lo stesso a ogni "show more"
    private static final Sort BY_TITLE = Sort.by("title", "_id");
    private static final Sort BY_RATING = Sort.by(Sort.Direction.DESC, "rating").and(BY_TITLE);

    private final MongoTemplate mongoTemplate;

    public BookSearchRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public List<Book> search(BookSearchRequest request, int limit) {
        Query query = buildQuery(request)
                .with(request.sort() == BookSort.RATING ? BY_RATING : BY_TITLE)
                .skip(request.offset())
                .limit(limit);
        query.fields().include("title", "coverImage", "author", "publishYear", "rating", "numRating");
        return mongoTemplate.find(query, Book.class);
    }

    /** Aggiunge una condizione solo per i campi compilati: più condizioni sono in AND. */
    private Query buildQuery(BookSearchRequest request) {
        Query query = new Query();
        addWords(query, "titleWords", request.title());
        addWords(query, "authorWords", request.author());
        addExactName(query, "penciler", request.penciler());
        addExactName(query, "coverArtist", request.coverArtist());

        List<String> genres = Stream.of(request.genre(), request.type().getGenre())
                .filter(genre -> genre != null)
                .toList();
        if (!genres.isEmpty()) {
            query.addCriteria(Criteria.where("genres").all(genres));
        }

        if (request.yearFrom() != null || request.yearTo() != null) {
            Criteria year = Criteria.where("publishYear");
            if (request.yearFrom() != null) {
                year.gte(request.yearFrom());
            }
            if (request.yearTo() != null) {
                year.lte(request.yearTo());
            }
            query.addCriteria(year);
        }
        return query;
    }

    private void addWords(Query query, String field, String text) {
        if (text != null) {
            List<Pattern> prefixes = SearchWords.of(text).stream()
                    .map(word -> Pattern.compile("^" + word))
                    .toList();
            query.addCriteria(Criteria.where(field).all(prefixes));
        }
    }

    /** Su una lista, is() trova i libri in cui almeno un elemento è uguale al nome. */
    private void addExactName(Query query, String field, String name) {
        if (name != null) {
            query.addCriteria(Criteria.where(field).is(name));
        }
    }
}
