package it.unipi.deepshelf.repository.mongodb;

import java.util.Optional;

import it.unipi.deepshelf.model.mongodb.Author;
import org.springframework.data.mongodb.core.MongoTemplate;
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
}
