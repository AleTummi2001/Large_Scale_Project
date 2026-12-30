package it.unipi.deepshelf.repository.mongodb;

import java.util.List;
import java.util.Optional;

import it.unipi.deepshelf.model.mongodb.User;
import it.unipi.deepshelf.model.mongodb.UserPageView;
import it.unipi.deepshelf.model.mongodb.UserRating;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.ArrayOperators;
import org.springframework.data.mongodb.core.aggregation.ConditionalOperators;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Repository;

/** Letture del profilo: MongoDB calcola i conteggi e taglia gli array, senza caricare shelf e voti interi. */
@Repository
public class UserPageRepository {

    private final MongoTemplate mongoTemplate;

    public UserPageRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Dati della pagina utente: conteggi di shelf e amici, gli ultimi {@code ratingsLimit} voti (dal più recente)
     * e i primi {@code sharedLimit} libri condivisi (l'array è già dal più recente).
     */
    public Optional<UserPageView> findPage(String username, int ratingsLimit, int sharedLimit) {
        Aggregation aggregation = Aggregation.newAggregation(User.class,
                Aggregation.match(Criteria.where("username").is(username)),
                Aggregation.project("username", "fullName")
                        .and(ArrayOperators.Size.lengthOfArray(ConditionalOperators.ifNull("shelf").then(List.of()))).as("shelfCount")
                        .and(ArrayOperators.Size.lengthOfArray(ConditionalOperators.ifNull("friends").then(List.of()))).as("friendsCount")
                        .and(ArrayOperators.Slice
                                .sliceArrayOf(ArrayOperators.ReverseArray.reverseArrayOf("ratings"))
                                .itemCount(ratingsLimit)).as("lastRated")
                        .and(ArrayOperators.Slice.sliceArrayOf("lastShared").itemCount(sharedLimit))
                        .as("lastShared"));
        return Optional.ofNullable(
                mongoTemplate.aggregate(aggregation, User.class, UserPageView.class).getUniqueMappedResult());
    }

    /** I voti si aggiungono in fondo all'array: girandolo, i più recenti vengono per primi. Vuoto se l'utente non esiste. */
    public Optional<List<UserRating>> findRatings(String username, int offset, int limit) {
        Aggregation aggregation = Aggregation.newAggregation(User.class,
                Aggregation.match(Criteria.where("username").is(username)),
                Aggregation.project().and(ArrayOperators.Slice
                        .sliceArrayOf(ArrayOperators.ReverseArray.reverseArrayOf("ratings"))
                        .offset(offset)
                        .itemCount(limit)).as("ratings"));
        User user = mongoTemplate.aggregate(aggregation, User.class, User.class).getUniqueMappedResult();
        return Optional.ofNullable(user).map(User::getRatings);
    }
}
