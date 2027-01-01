package it.unipi.deepshelf.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import it.unipi.deepshelf.dto.BookCreateRequest;
import it.unipi.deepshelf.dto.BookDetailsDTO;
import it.unipi.deepshelf.dto.BookType;
import it.unipi.deepshelf.dto.BookUpdateRequest;
import it.unipi.deepshelf.model.mongodb.Book;
import it.unipi.deepshelf.model.mongodb.BookAuthor;
import it.unipi.deepshelf.model.mongodb.SyncTarget;
import it.unipi.deepshelf.model.neo4j.BookNode;
import it.unipi.deepshelf.repository.mongodb.AuthorRepository;
import it.unipi.deepshelf.repository.mongodb.BookRepository;
import it.unipi.deepshelf.repository.mongodb.GenreRepository;
import it.unipi.deepshelf.repository.neo4j.BookNodeRepository;
import org.neo4j.driver.exceptions.Neo4jException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

@Service
public class BookAdminService {

    private static final Logger log = LoggerFactory.getLogger(BookAdminService.class);
    private static final String COMICS_ONLY =
            "penciler, coverArtist, editor, colourist e series sono solo per i fumetti";
    private static final String UPDATE_BOOK = "UPDATE_BOOK";

    private final BookRepository bookRepository;
    private final AuthorRepository authorRepository;
    private final GenreRepository genreRepository;
    private final BookNodeRepository bookNodeRepository;
    private final SyncLogService syncLogService;

    public BookAdminService(BookRepository bookRepository, AuthorRepository authorRepository,
                            GenreRepository genreRepository, BookNodeRepository bookNodeRepository,
                            SyncLogService syncLogService) {
        this.bookRepository = bookRepository;
        this.authorRepository = authorRepository;
        this.genreRepository = genreRepository;
        this.bookNodeRepository = bookNodeRepository;
        this.syncLogService = syncLogService;
    }

    public BookDetailsDTO addBook(BookCreateRequest request) {
        checkType(request);

        Book book = new Book();
        book.setTitle(request.title());
        book.setAuthor(findAuthor(request.authorId(), request.unknownAuthor()));
        book.setGenres(genresWithType(request.genres(), request.type().getGenre()));
        book.setCoverImage(request.coverImage());
        book.setPublishYear(request.publishYear());
        book.setDescription(request.description());
        book.setLanguage(request.language());
        book.setCharacters(request.characters());
        book.setPages(request.pages());
        book.setPublisher(request.publisher());
        book.setAwards(request.awards());
        book.setSettings(request.settings());
        book.setPrice(request.price());
        book.setPenciler(request.penciler());
        book.setCoverArtist(request.coverArtist());
        book.setEditor(request.editor());
        book.setColourist(request.colourist());
        book.setSeries(request.series());

        bookRepository.insert(book);
        addNode(book);
        return BookDetailsDTO.fromBook(book);
    }

    /** Q31. Prima gli eventi per le copie, poi il libro (6.3). Se non cambia niente non si scrive niente. */
    public BookDetailsDTO updateBook(String bookId, BookUpdateRequest request) {
        Book book = bookRepository.findDetails(bookId)
                .orElseThrow(() -> new NotFoundException("Libro non trovato"));
        FieldChanges changes = findChanges(book, request);
        if (changes.isEmpty()) {
            return BookDetailsDTO.fromBook(book);
        }

        if (changes.touchesAny("author", "genres")) {
            enqueueCounters(book, changes);
        }
        enqueueCopies(bookId, changes);
        Book updated = bookRepository.update(bookId, changes.newValues(), changes.removedFields())
                .orElseThrow(() -> new NotFoundException("Libro non trovato"));
        enqueueCopies(bookId, changes);
        return BookDetailsDTO.fromBook(updated);
    }

    private FieldChanges findChanges(Book book, BookUpdateRequest request) {
        boolean comic = book.getGenres().contains(Book.TYPE_COMICS);
        if (!comic && Stream.of(request.penciler(), request.coverArtist(), request.editor(),
                request.colourist(), request.series()).anyMatch(Objects::nonNull)) {
            throw new InvalidDataException(COMICS_ONLY);
        }

        FieldChanges changes = new FieldChanges(request.remove());
        changes.compareRequired("title", book.getTitle(), request.title());
        changes.compare("coverImage", book.getCoverImage(), request.coverImage());
        changes.compare("publishYear", book.getPublishYear(), request.publishYear());
        changes.compare("description", book.getDescription(), request.description());
        changes.compare("language", book.getLanguage(), request.language());
        changes.compare("characters", book.getCharacters(), request.characters());
        changes.compare("pages", book.getPages(), request.pages());
        changes.compare("publisher", book.getPublisher(), request.publisher());
        changes.compare("awards", book.getAwards(), request.awards());
        changes.compare("settings", book.getSettings(), request.settings());
        changes.compare("price", book.getPrice(), request.price());
        changes.compare("penciler", book.getPenciler(), request.penciler());
        changes.compare("coverArtist", book.getCoverArtist(), request.coverArtist());
        changes.compare("editor", book.getEditor(), request.editor());
        changes.compare("colourist", book.getColourist(), request.colourist());
        changes.compare("series", book.getSeries(), request.series());
        changes.checkRemovedFields();

        if (request.authorId() != null || request.unknownAuthor() != null) {
            BookAuthor author = findAuthor(request.authorId(), request.unknownAuthor());
            if (!Objects.equals(author.getAuthorId(), book.getAuthor().getAuthorId())) {
                changes.set("author", author);
            }
        }
        if (request.genres() != null) {
            List<String> genres = genresWithType(request.genres(), comic ? Book.TYPE_COMICS : Book.TYPE_BOOKS);
            if (!Set.copyOf(genres).equals(Set.copyOf(book.getGenres()))) {
                changes.set("genres", genres);
            }
        }
        return changes;
    }

    /** L'evento contiene solo l'id. Si registra prima e dopo la scrittura: il perché è in docs/modifica-catalogo.md. */
    private void enqueueCopies(String bookId, FieldChanges changes) {
        if (changes.touchesAny("title", "coverImage")) {
            syncLogService.enqueue(SyncTarget.NEO4J_BOOK, bookId, UPDATE_BOOK, Map.of());
        }
        if (changes.touchesAny("title", "coverImage", "author", "genres")) {
            syncLogService.enqueue(SyncTarget.MONGO_SHELF_COPIES, bookId, UPDATE_BOOK, Map.of());
        }
    }

    /** Dopo la scrittura autore e generi vecchi non si possono più leggere: servono a spostare shelfInstance (7). */
    private void enqueueCounters(Book book, FieldChanges changes) {
        BookAuthor newAuthor = (BookAuthor) changes.newValues().getOrDefault("author", book.getAuthor());
        Object newGenres = changes.newValues().getOrDefault("genres", book.getGenres());
        syncLogService.enqueueChange(SyncTarget.MONGO_SHELF_COUNTERS, book.getBookId(), UPDATE_BOOK,
                countedIn(book.getAuthor(), book.getGenres()), countedIn(newAuthor, newGenres));
    }

    private static Map<String, Object> countedIn(BookAuthor author, Object genres) {
        Map<String, Object> counted = new HashMap<>();
        if (author.getAuthorId() != null) {
            counted.put("authorId", author.getAuthorId());
        }
        counted.put("genres", genres);
        return counted;
    }

    private void checkType(BookCreateRequest request) {
        if (request.type() == BookType.ALL) {
            throw new InvalidDataException("Il tipo deve essere BOOKS o COMICS");
        }
        boolean hasComicsFields = Stream.of(request.penciler(), request.coverArtist(), request.editor(),
                request.colourist(), request.series()).anyMatch(Objects::nonNull);
        if (request.type() == BookType.BOOKS && hasComicsFields) {
            throw new InvalidDataException(COMICS_ONLY);
        }
    }

    /** Nel libro si copiano solo id e nome (G9). Il nome viene dal catalogo, non da chi compila il form. */
    private BookAuthor findAuthor(String authorId, Boolean unknownAuthor) {
        boolean unknown = Boolean.TRUE.equals(unknownAuthor);
        if (unknown == (authorId != null)) {
            throw new InvalidDataException("L'autore è obbligatorio: indicare authorId oppure unknownAuthor");
        }
        if (unknown) {
            return BookAuthor.unknown();
        }
        return authorRepository.findById(authorId)
                .map(author -> new BookAuthor(author.getAuthorId(), author.getName()))
                .orElseThrow(() -> new InvalidDataException("Autore non trovato: aggiungerlo prima del libro"));
    }

    private List<String> genresWithType(List<String> requested, String type) {
        List<String> genres = new ArrayList<>();
        if (requested != null && !requested.isEmpty()) {
            if (requested.contains(Book.TYPE_BOOKS) || requested.contains(Book.TYPE_COMICS)) {
                throw new InvalidDataException("Books e Comics si indicano con il tipo, non tra i generi");
            }
            List<String> missing = new ArrayList<>(requested);
            missing.removeAll(genreRepository.findExistingNames(requested));
            if (!missing.isEmpty()) {
                throw new InvalidDataException("Generi non presenti nel catalogo: " + String.join(", ", missing));
            }
            genres.addAll(requested);
        }
        genres.add(type);
        return genres;
    }

    /** MongoDB è la fonte: se Neo4j non risponde il libro resta, e l'evento nel log dice quale nodo creare. */
    private void addNode(Book book) {
        BookNode node = new BookNode(book.getBookId(), book.getTitle(), book.getCoverImage());
        try {
            bookNodeRepository.save(node);
        } catch (DataAccessException | Neo4jException exception) {
            log.warn("Nodo Book non creato per il libro {}: {}", node.bookId(), exception.getMessage());
            enqueueNode(node);
        }
    }

    private void enqueueNode(BookNode node) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("bookId", node.bookId());
        payload.put("title", node.title());
        if (node.cover() != null) {
            payload.put("cover", node.cover());
        }
        try {
            syncLogService.enqueue(SyncTarget.NEO4J_BOOK, node.bookId(), "CREATE_BOOK", payload);
        } catch (DataAccessException exception) {
            log.error("Evento NEO4J_BOOK non registrato per il libro {}: {}", node.bookId(), exception.getMessage());
        }
    }
}
