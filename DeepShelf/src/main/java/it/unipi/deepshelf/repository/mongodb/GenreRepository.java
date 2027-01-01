package it.unipi.deepshelf.repository.mongodb;

import java.util.List;

import it.unipi.deepshelf.model.mongodb.Genre;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

@Repository
public class GenreRepository {

    private final MongoTemplate mongoTemplate;

    public GenreRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /** Il nome è l'_id del genere: si leggono solo i generi richiesti. */
    public List<String> findExistingNames(List<String> names) {
        Query query = Query.query(Criteria.where("_id").in(names));
        return mongoTemplate.find(query, Genre.class).stream().map(Genre::getName).toList();
    }

    /** Se il nome esiste già l'inserimento fallisce, perché _id è unico: non serve cercarlo prima. */
    public Genre insert(Genre genre) {
        return mongoTemplate.insert(genre);
    }
}
