package it.unipi.deepshelf.repository.mongodb;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import it.unipi.deepshelf.model.mongodb.Author;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

@Repository
public class AuthorRepository {

    private final MongoTemplate mongoTemplate;

    public AuthorRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public Optional<Author> findById(String authorId) {
        return Optional.ofNullable(mongoTemplate.findById(authorId, Author.class));
    }

    /** Dopo l'inserimento l'autore contiene l'id assegnato. */
    public Author insert(Author author) {
        return mongoTemplate.insert(author);
    }

    /** Scrive solo i campi cambiati e restituisce l'autore nuovo. */
    public Optional<Author> update(String authorId, Map<String, Object> newValues, Set<String> removedFields) {
        Update update = new Update();
        newValues.forEach(update::set);
        removedFields.forEach(update::unset);
        return Optional.ofNullable(mongoTemplate.findAndModify(Query.query(Criteria.where("_id").is(authorId)),
                update, FindAndModifyOptions.options().returnNew(true), Author.class));
    }
}
