package it.unipi.deepshelf.repository.mongodb;

import java.util.Optional;

import it.unipi.deepshelf.model.mongodb.User;
import it.unipi.deepshelf.model.mongodb.UserRating;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

/**
 * La parte dei voti che sta nel documento utente (array ratings). Aggiornare la media del libro non è qui:
 * lo fa il codice dei libri, usando il vecchio voto che questi metodi restituiscono.
 */
@Repository
public class UserRatingRepository {

    private final MongoTemplate mongoTemplate;

    public UserRatingRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /** Aggiunge il voto in fondo all'array, solo se l'utente non ha già votato quel libro. false se non l'ha scritto. */
    public boolean addRating(String username, UserRating rating) {
        Query query = Query.query(Criteria.where("username").is(username)
                .and("ratings.bookId").ne(new ObjectId(rating.getBookId())));
        return mongoTemplate.updateFirst(query, new Update().push("ratings", rating), User.class)
                .getModifiedCount() == 1;
    }

    /** Cambia il valore del voto e restituisce il VECCHIO valore. Vuoto se l'utente non ha votato quel libro. */
    public Optional<Integer> changeRating(String username, ObjectId bookId, int newRating) {
        User before = mongoTemplate.findAndModify(
                ratedQuery(username, bookId), new Update().set("ratings.$.rating", newRating), User.class);
        return Optional.ofNullable(before).flatMap(user -> ratingOf(user, bookId));
    }

    /** Toglie il voto e restituisce il VECCHIO valore. Vuoto se l'utente non ha votato quel libro. */
    public Optional<Integer> removeRating(String username, ObjectId bookId) {
        User before = mongoTemplate.findAndModify(
                ratedQuery(username, bookId), new Update().pull("ratings", new Document("bookId", bookId)),
                User.class);
        return Optional.ofNullable(before).flatMap(user -> ratingOf(user, bookId));
    }

    /**
     * Allinea titolo e copertina copiati nel voto a quelli del libro. Scrive solo se il voto c'è e la copia è diversa.
     * Se il libro non ha copertina, il campo si toglie anche dalla copia.
     */
    public boolean refreshBookCopy(String username, ObjectId bookId, String title, String coverImage) {
        Query query = Query.query(Criteria.where("username").is(username)
                .and("ratings").elemMatch(Criteria.where("bookId").is(bookId).orOperator(
                        Criteria.where("title").ne(title), Criteria.where("coverImage").ne(coverImage))));
        Update update = new Update().set("ratings.$.title", title);
        if (coverImage == null) {
            update.unset("ratings.$.coverImage");
        } else {
            update.set("ratings.$.coverImage", coverImage);
        }
        return mongoTemplate.updateFirst(query, update, User.class).getModifiedCount() == 1;
    }

    /** L'utente con quello username, che ha un voto per quel libro. Si legge solo l'array dei voti. */
    private static Query ratedQuery(String username, ObjectId bookId) {
        Query query = Query.query(Criteria.where("username").is(username)
                .and("ratings").elemMatch(Criteria.where("bookId").is(bookId)));
        query.fields().include("ratings");
        return query;
    }

    private static Optional<Integer> ratingOf(User user, ObjectId bookId) {
        return user.getRatings().stream()
                .filter(rating -> bookId.toHexString().equals(rating.getBookId()))
                .findFirst()
                .map(UserRating::getRating);
    }
}
