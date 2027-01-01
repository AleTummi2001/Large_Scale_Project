package it.unipi.deepshelf.service;

import java.time.LocalDate;
import java.util.Map;

import it.unipi.deepshelf.dto.AuthorCreateRequest;
import it.unipi.deepshelf.dto.AuthorDTO;
import it.unipi.deepshelf.dto.AuthorUpdateRequest;
import it.unipi.deepshelf.model.mongodb.Author;
import it.unipi.deepshelf.model.mongodb.BookAuthor;
import it.unipi.deepshelf.model.mongodb.SyncTarget;
import it.unipi.deepshelf.repository.mongodb.AuthorRepository;
import org.springframework.stereotype.Service;

@Service
public class AuthorAdminService {

    private static final String UPDATE_AUTHOR = "UPDATE_AUTHOR";

    private final AuthorRepository authorRepository;
    private final SyncLogService syncLogService;

    public AuthorAdminService(AuthorRepository authorRepository, SyncLogService syncLogService) {
        this.authorRepository = authorRepository;
        this.syncLogService = syncLogService;
    }

    public AuthorDTO addAuthor(AuthorCreateRequest request) {
        checkName(request.name());
        checkDates(toText(request.born()), toText(request.died()));

        Author author = new Author();
        author.setName(request.name());
        author.setGender(request.gender());
        author.setAbout(request.about());
        author.setBorn(toText(request.born()));
        author.setDied(toText(request.died()));
        author.setWebsite(request.website());
        author.setCountry(request.country());
        return AuthorDTO.fromAuthor(authorRepository.insert(author));
    }

    /** Q33. Il nome è copiato nei libri e nelle shelf: se cambia, le copie si aggiornano tramite sync_log. */
    public AuthorDTO updateAuthor(String authorId, AuthorUpdateRequest request) {
        Author author = authorRepository.findById(authorId)
                .orElseThrow(() -> new NotFoundException("Autore non trovato"));
        FieldChanges changes = findChanges(author, request);
        if (changes.isEmpty()) {
            return AuthorDTO.fromAuthor(author);
        }

        boolean nameChanged = changes.touchesAny("name");
        if (nameChanged) {
            enqueueName(authorId);
        }
        Author updated = authorRepository.update(authorId, changes.newValues(), changes.removedFields())
                .orElseThrow(() -> new NotFoundException("Autore non trovato"));
        if (nameChanged) {
            enqueueName(authorId);
        }
        return AuthorDTO.fromAuthor(updated);
    }

    private FieldChanges findChanges(Author author, AuthorUpdateRequest request) {
        FieldChanges changes = new FieldChanges(request.remove());
        changes.compareRequired("name", author.getName(), request.name());
        changes.compare("gender", author.getGender(), request.gender());
        changes.compare("about", author.getAbout(), request.about());
        changes.compare("born", author.getBorn(), toText(request.born()));
        changes.compare("died", author.getDied(), toText(request.died()));
        changes.compare("website", author.getWebsite(), request.website());
        changes.compare("country", author.getCountry(), request.country());
        changes.checkRemovedFields();

        checkName(request.name());
        if (changes.touchesAny("born", "died")) {
            checkDates(valueAfter(changes, "born", author.getBorn()), valueAfter(changes, "died", author.getDied()));
        }
        return changes;
    }

    /** L'evento contiene solo l'id. Si registra prima e dopo la scrittura: il perché è in docs/modifica-catalogo.md. */
    private void enqueueName(String authorId) {
        syncLogService.enqueue(SyncTarget.MONGO_BOOK_AUTHOR, authorId, UPDATE_AUTHOR, Map.of());
        syncLogService.enqueue(SyncTarget.MONGO_SHELF_COPIES, authorId, UPDATE_AUTHOR, Map.of());
    }

    private static String valueAfter(FieldChanges changes, String field, String current) {
        return changes.removedFields().contains(field) ? null
                : (String) changes.newValues().getOrDefault(field, current);
    }

    private static void checkName(String name) {
        if (BookAuthor.UNKNOWN.equalsIgnoreCase(name)) {
            throw new InvalidDataException("«unknown» indica un autore non noto: non si può usare come nome");
        }
    }

    /** Nel formato yyyy-MM-dd l'ordine alfabetico è quello delle date. */
    private static void checkDates(String born, String died) {
        if (born != null && died != null && died.compareTo(born) < 0) {
            throw new InvalidDataException("La data di morte non può precedere la data di nascita");
        }
    }

    private static String toText(LocalDate date) {
        return date == null ? null : date.toString();
    }
}
