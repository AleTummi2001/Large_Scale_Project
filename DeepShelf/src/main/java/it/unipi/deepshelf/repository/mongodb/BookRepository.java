package it.unipi.deepshelf.repository.mongodb;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import it.unipi.deepshelf.model.mongodb.Book;
import it.unipi.deepshelf.model.mongodb.BookAuthor;
import it.unipi.deepshelf.model.mongodb.Comment;
import it.unipi.deepshelf.util.SearchWords;
import org.springframework.data.mongodb.MongoExpression;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationExpression;
import org.springframework.data.mongodb.core.aggregation.AggregationUpdate;
import org.springframework.data.mongodb.core.aggregation.ArrayOperators;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

@Repository
public class BookRepository {

    private final MongoTemplate mongoTemplate;

    public BookRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public Optional<Book> findDetails(String bookId) {
        Query query = Query.query(Criteria.where("_id").is(bookId));
        query.fields().exclude("comments", "titleWords", "authorWords");
        return Optional.ofNullable(mongoTemplate.findOne(query, Book.class));
    }

    /** Solo titolo e copertina, da copiare nel voto dell'utente. */
    public Optional<Book> findTitleAndCover(String bookId) {
        Query query = Query.query(Criteria.where("_id").is(bookId));
        query.fields().include("title", "coverImage");
        return Optional.ofNullable(mongoTemplate.findOne(query, Book.class));
    }

    /**
     * Media e numero dei voti in una sola scrittura atomica: nuova media = (media · n + sumDelta) / (n + countDelta).
     * Nuovo voto: (voto, +1). Modifica: (nuovo - vecchio, 0). Cancellazione: (-vecchio, -1).
     * media · n si arrotonda perché è una somma di voti interi. Restituisce il libro con i soli valori nuovi.
     */
    public Optional<Book> updateRating(String bookId, int sumDelta, int countDelta) {
        AggregationExpression rating = AggregationExpression.from(MongoExpression.create("""
                { $cond: [
                    { $lte: [ { $add: [ '$numRating', ?1 ] }, 0 ] },
                    0.0,
                    { $divide: [
                        { $add: [ { $round: [ { $multiply: [ '$rating', '$numRating' ] }, 0 ] }, ?0 ] },
                        { $add: [ '$numRating', ?1 ] }
                    ] }
                ] }
                """, sumDelta, countDelta));
        AggregationExpression numRating = AggregationExpression.from(MongoExpression.create(
                "{ $max: [ { $add: [ '$numRating', ?0 ] }, 0 ] }", countDelta));
        Query query = Query.query(Criteria.where("_id").is(bookId));
        query.fields().include("rating", "numRating");
        return Optional.ofNullable(mongoTemplate.findAndModify(query,
                AggregationUpdate.update().set("rating").toValue(rating).set("numRating").toValue(numRating),
                FindAndModifyOptions.options().returnNew(true), Book.class));
    }

    /** Dopo l'inserimento il libro contiene l'id assegnato. */
    public Book insert(Book book) {
        return mongoTemplate.insert(book);
    }

    /** Scrive solo i campi cambiati: voti, commenti e contatore del libro non si toccano. Restituisce il libro nuovo. */
    public Optional<Book> update(String bookId, Map<String, Object> newValues, Set<String> removedFields) {
        Update update = new Update();
        newValues.forEach(update::set);
        removedFields.forEach(update::unset);
        if (newValues.get("title") instanceof String title) {
            update.set("titleWords", SearchWords.of(title));
        }
        if (newValues.get("author") instanceof BookAuthor author) {
            update.set("authorWords", SearchWords.of(author.getFullName()));
        }
        Query query = Query.query(Criteria.where("_id").is(bookId));
        query.fields().exclude("comments", "titleWords", "authorWords");
        return Optional.ofNullable(mongoTemplate.findAndModify(
                query, update, FindAndModifyOptions.options().returnNew(true), Book.class));
    }

    /** Aggiunge il commento in fondo all'array con una sola scrittura atomica. false se il libro non esiste. */
    public boolean addComment(String bookId, Comment comment) {
        return mongoTemplate.updateFirst(Query.query(Criteria.where("_id").is(bookId)),
                new Update().push("comments", comment), Book.class).getMatchedCount() == 1;
    }

    /** I commenti nuovi si aggiungono in fondo all'array: girandolo, i più recenti vengono per primi. */
    public Optional<List<Comment>> findComments(String bookId, int offset, int limit) {
        Aggregation aggregation = Aggregation.newAggregation(Book.class,
                Aggregation.match(Criteria.where("_id").is(bookId)),
                Aggregation.project().and(ArrayOperators.Slice
                        .sliceArrayOf(ArrayOperators.ReverseArray.reverseArrayOf("comments"))
                        .offset(offset)
                        .itemCount(limit)).as("comments"));
        Book book = mongoTemplate.aggregate(aggregation, Book.class, Book.class).getUniqueMappedResult();
        return Optional.ofNullable(book).map(Book::getComments);
    }
}
