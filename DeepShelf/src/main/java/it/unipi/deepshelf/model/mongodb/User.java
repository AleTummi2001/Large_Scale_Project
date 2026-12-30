package it.unipi.deepshelf.model.mongodb;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import it.unipi.deepshelf.util.SearchWords;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Documento utente (sezione 3 del documento delle decisioni). Lo condividono Ginevra (profilo, friends),
 * Nicola (shelf, analytics della shelf) e Alessandro (ratings).
 */
@Document(collection = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {
    public static final String ROLE_USER = "USER";
    public static final String ROLE_ADMIN = "ADMIN";

    @Id
    @Setter(AccessLevel.NONE)
    private String id;

    /** Unico e immutabile, sempre in minuscolo. */
    @Indexed(unique = true)
    private String username;

    /** Nome e cognome insieme, immutabile. */
    private String fullName;

    /** Le parole del fullName, per la ricerca utenti (M7). */
    @Indexed
    @Setter(AccessLevel.NONE)
    private List<String> fullNameWords = new ArrayList<>();

    /** Formato yyyy-MM-dd. */
    private String birthDate;

    private String email;

    /** Mai la password in chiaro: vedi PasswordHasher. */
    private String passwordHash;

    private Instant registrationDate;
    private String role = ROLE_USER;

    /** Copia in ritardo della lista amici (solo username). La fonte vera dell'amicizia è Neo4j. */
    private List<String> friends = new ArrayList<>();

    private List<ShelfBook> shelf = new ArrayList<>();
    private List<UserRating> ratings = new ArrayList<>();

    /**
     * Copia degli ultimi libri condivisi, dal più recente (profilo, Q3). La mantiene Nicola con sync_log:
     * qui è solo il campo. Gli utenti creati prima di questo campo non lo hanno.
     */
    private List<SharedBook> lastShared = new ArrayList<>();

    /** Commenti rimossi dall'admin; non conta le semplici segnalazioni. */
    private int removedComments;

    public void setFullName(String fullName) {
        this.fullName = fullName;
        this.fullNameWords = SearchWords.of(fullName);
    }
}
