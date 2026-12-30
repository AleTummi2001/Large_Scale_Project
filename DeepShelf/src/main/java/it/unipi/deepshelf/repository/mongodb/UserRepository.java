package it.unipi.deepshelf.repository.mongodb;

import java.util.List;
import java.util.Optional;

import it.unipi.deepshelf.model.mongodb.User;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {

    private final MongoTemplate mongoTemplate;

    public UserRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public Optional<User> findByUsername(String username) {
        return Optional.ofNullable(mongoTemplate.findOne(byUsername(username), User.class));
    }

    /** Solo la lista degli amici (copia di lettura). Vuoto se l'utente non esiste. */
    public Optional<List<String>> findFriends(String username) {
        Query query = byUsername(username);
        query.fields().include("friends");
        return Optional.ofNullable(mongoTemplate.findOne(query, User.class)).map(User::getFriends);
    }

    public boolean existsByUsername(String username) {
        return mongoTemplate.exists(byUsername(username), User.class);
    }

    /** Dopo l'inserimento l'utente contiene l'id assegnato. Se lo username esiste già lancia DuplicateKeyException. */
    public User insert(User user) {
        return mongoTemplate.insert(user);
    }

    private static Query byUsername(String username) {
        return Query.query(Criteria.where("username").is(username));
    }
}
