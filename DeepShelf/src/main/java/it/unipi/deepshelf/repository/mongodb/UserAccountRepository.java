package it.unipi.deepshelf.repository.mongodb;

import java.util.Optional;

import it.unipi.deepshelf.model.mongodb.User;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

/** Modifiche ai dati personali dell'utente (Q5): solo MongoDB, nessun'altra copia da aggiornare. */
@Repository
public class UserAccountRepository {

    private final MongoTemplate mongoTemplate;

    public UserAccountRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Cambia solo i campi non null (almeno uno) e restituisce l'utente aggiornato, senza shelf, voti, amici e password.
     * Vuoto se l'utente non esiste.
     */
    public Optional<User> updateDetails(String username, String birthDate, String email) {
        Update update = new Update();
        if (birthDate != null) {
            update.set("birthDate", birthDate);
        }
        if (email != null) {
            update.set("email", email);
        }
        Query query = Query.query(Criteria.where("username").is(username));
        query.fields().exclude("shelf", "ratings", "friends", "passwordHash");
        return Optional.ofNullable(mongoTemplate.findAndModify(
                query, update, FindAndModifyOptions.options().returnNew(true), User.class));
    }

    /**
     * Sostituisce l'hash solo se è ancora quello letto prima (oldHash): se nel frattempo la password è cambiata
     * non scrive niente e restituisce false.
     */
    public boolean replacePasswordHash(String username, String oldHash, String newHash) {
        Query query = Query.query(Criteria.where("username").is(username).and("passwordHash").is(oldHash));
        return mongoTemplate.updateFirst(query, Update.update("passwordHash", newHash), User.class)
                .getMatchedCount() == 1;
    }
}
