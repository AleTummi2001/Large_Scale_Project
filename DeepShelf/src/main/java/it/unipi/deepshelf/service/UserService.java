package it.unipi.deepshelf.service;

import java.time.Instant;
import java.util.Locale;
import java.util.regex.Pattern;

import it.unipi.deepshelf.dto.LoginRequest;
import it.unipi.deepshelf.dto.UserProfileDTO;
import it.unipi.deepshelf.dto.UserRegistrationRequest;
import it.unipi.deepshelf.model.mongodb.User;
import it.unipi.deepshelf.model.neo4j.UserNode;
import it.unipi.deepshelf.repository.mongodb.UserRepository;
import it.unipi.deepshelf.repository.neo4j.UserNodeRepository;
import it.unipi.deepshelf.util.PasswordHasher;
import org.neo4j.driver.exceptions.Neo4jException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    private static final Pattern USERNAME = Pattern.compile("^[a-z0-9._-]{3,30}$");
    /** Serve a far durare uguale il login con uno username che non esiste: non si capisce se l'utente c'è. */
    private static final String DUMMY_HASH = PasswordHasher.hash("password-inesistente");

    private final UserRepository userRepository;
    private final UserNodeRepository userNodeRepository;

    public UserService(UserRepository userRepository, UserNodeRepository userNodeRepository) {
        this.userRepository = userRepository;
        this.userNodeRepository = userNodeRepository;
    }

    public UserProfileDTO register(UserRegistrationRequest request) {
        String username = request.username().toLowerCase(Locale.ROOT);
        if (!USERNAME.matcher(username).matches()) {
            throw new InvalidDataException("Lo username deve avere da 3 a 30 caratteri: "
                    + "lettere, numeri, punto, trattino e trattino basso");
        }
        if (userRepository.existsByUsername(username)) {
            throw new UsernameTakenException(username);
        }

        User user = new User();
        user.setUsername(username);
        user.setFullName(request.fullName());
        user.setBirthDate(request.birthDate().toString());
        user.setEmail(request.email().toLowerCase(Locale.ROOT));
        user.setPasswordHash(PasswordHasher.hash(request.password()));
        user.setRegistrationDate(Instant.now());
        user.setRole(User.ROLE_USER);

        User saved;
        try {
            saved = userRepository.insert(user);
        } catch (DuplicateKeyException exception) {
            // Due registrazioni con lo stesso username nello stesso momento: vince la prima
            throw new UsernameTakenException(username);
        }
        addNode(saved);
        return UserProfileDTO.fromUser(saved);
    }

    /** Solo verifica delle credenziali: non c'è sessione né token. Gli altri indirizzi ricevono lo username. */
    public UserProfileDTO login(LoginRequest request) {
        String username = request.username().strip().toLowerCase(Locale.ROOT);
        User user = userRepository.findByUsername(username).orElse(null);
        String storedHash = user == null ? DUMMY_HASH : user.getPasswordHash();
        boolean correct = PasswordHasher.matches(request.password(), storedHash);
        if (user == null || !correct) {
            throw new InvalidCredentialsException();
        }
        return UserProfileDTO.fromUser(user);
    }

    /** MongoDB è la fonte: se Neo4j non risponde l'utente resta, e il nodo si crea dopo. */
    private void addNode(User user) {
        try {
            userNodeRepository.save(new UserNode(user.getUsername(), user.getFullName()));
        } catch (DataAccessException | Neo4jException exception) {
            // Qui andrà registrato l'evento in sync_log, target NEO4J_USER
            log.warn("Nodo User non creato per l'utente {}: {}", user.getUsername(), exception.getMessage());
        }
    }
}
