package it.unipi.deepshelf.repository.mongodb;

import java.util.List;
import java.util.Optional;

import it.unipi.deepshelf.model.mongodb.Book;
import it.unipi.deepshelf.model.mongodb.Comment;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.ArrayOperators;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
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

    /** Dopo l'inserimento il libro contiene l'id assegnato. */
    public Book insert(Book book) {
        return mongoTemplate.insert(book);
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
