package it.unipi.deepshelf.repository.mongodb;

import java.util.List;
import java.util.regex.Pattern;

import it.unipi.deepshelf.model.mongodb.User;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

/** Ricerca utenti (Q7): per inizio dello username o per parole del nome. Restituisce solo username e fullName. */
@Repository
public class UserSearchRepository {

    private static final Sort BY_USERNAME = Sort.by("username");

    private final MongoTemplate mongoTemplate;

    public UserSearchRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Username che cominciano con {@code prefix}. Il prefisso contiene solo lettere minuscole, numeri, punto,
     * trattino e trattino basso (lo controlla il service): l'unico carattere speciale per le espressioni regolari è il punto.
     */
    public List<User> searchByUsernamePrefix(String prefix, String excludedUsername, int limit) {
        Criteria username = Criteria.where("username").regex("^" + prefix.replace(".", "\\."));
        if (excludedUsername != null) {
            // Nella stessa condizione: MongoDB non ammette due condizioni separate sullo stesso campo
            username = username.ne(excludedUsername);
        }
        return find(new Query(username), limit);
    }

    /** Utenti il cui nome contiene, per ogni parola cercata, una parola che comincia così (in qualunque ordine). */
    public List<User> searchByWords(List<String> words, String excludedUsername, int limit) {
        List<Pattern> prefixes = words.stream().map(word -> Pattern.compile("^" + word)).toList();
        Query query = new Query(Criteria.where("fullNameWords").all(prefixes));
        if (excludedUsername != null) {
            query.addCriteria(Criteria.where("username").ne(excludedUsername));
        }
        return find(query, limit);
    }

    private List<User> find(Query query, int limit) {
        query.fields().include("username", "fullName");
        return mongoTemplate.find(query.with(BY_USERNAME).limit(limit), User.class);
    }
}
