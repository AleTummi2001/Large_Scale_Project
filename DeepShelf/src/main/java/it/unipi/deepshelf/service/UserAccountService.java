package it.unipi.deepshelf.service;

import java.util.Locale;

import it.unipi.deepshelf.dto.PasswordChangeRequest;
import it.unipi.deepshelf.dto.UserProfileDTO;
import it.unipi.deepshelf.dto.UserUpdateRequest;
import it.unipi.deepshelf.model.mongodb.User;
import it.unipi.deepshelf.repository.mongodb.UserAccountRepository;
import it.unipi.deepshelf.repository.mongodb.UserRepository;
import it.unipi.deepshelf.util.PasswordHasher;
import org.springframework.stereotype.Service;

/** Modifica dei dati personali (Q5): data di nascita, email e password. Username e nome non si cambiano. */
@Service
public class UserAccountService {

    private final UserAccountRepository userAccountRepository;
    private final UserRepository userRepository;

    public UserAccountService(UserAccountRepository userAccountRepository, UserRepository userRepository) {
        this.userAccountRepository = userAccountRepository;
        this.userRepository = userRepository;
    }

    public UserProfileDTO updateDetails(String username, UserUpdateRequest request) {
        if (request.birthDate() == null && request.email() == null) {
            throw new InvalidDataException("Indica almeno un campo da modificare: data di nascita o email");
        }
        String birthDate = request.birthDate() == null ? null : request.birthDate().toString();
        String email = request.email() == null ? null : request.email().toLowerCase(Locale.ROOT);
        return userAccountRepository.updateDetails(normalize(username), birthDate, email)
                .map(UserProfileDTO::fromUser)
                .orElseThrow(() -> new NotFoundException("Utente non trovato"));
    }

    /** La password attuale deve essere giusta. Non c'è la conferma via mail: vedi la documentazione. */
    public void changePassword(String username, PasswordChangeRequest request) {
        String name = normalize(username);
        User user = userRepository.findByUsername(name)
                .orElseThrow(() -> new NotFoundException("Utente non trovato"));
        if (!PasswordHasher.matches(request.oldPassword(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        if (request.oldPassword().equals(request.newPassword())) {
            throw new InvalidDataException("La nuova password deve essere diversa da quella attuale");
        }
        boolean changed = userAccountRepository.replacePasswordHash(
                name, user.getPasswordHash(), PasswordHasher.hash(request.newPassword()));
        if (!changed) {
            throw new InvalidDataException("La password è stata cambiata nel frattempo: riprova");
        }
    }

    private static String normalize(String username) {
        return username.strip().toLowerCase(Locale.ROOT);
    }
}
