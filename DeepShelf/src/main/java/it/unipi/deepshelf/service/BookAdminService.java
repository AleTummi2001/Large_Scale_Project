package it.unipi.deepshelf.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

import it.unipi.deepshelf.dto.BookCreateRequest;
import it.unipi.deepshelf.dto.BookDetailsDTO;
import it.unipi.deepshelf.dto.BookType;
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
        book.setAuthor(findAuthor(request));
        book.setGenres(genresWithType(request));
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

    private void checkType(BookCreateRequest request) {
        if (request.type() == BookType.ALL) {
            throw new InvalidDataException("Il tipo deve essere BOOKS o COMICS");
        }
        boolean hasComicsFields = Stream.of(request.penciler(), request.coverArtist(), request.editor(),
                request.colourist(), request.series()).anyMatch(Objects::nonNull);
        if (request.type() == BookType.BOOKS && hasComicsFields) {
            throw new InvalidDataException(
                    "penciler, coverArtist, editor, colourist e series sono solo per i fumetti");
        }
    }

    /** Nel libro si copiano solo id e nome (G9). Il nome viene dal catalogo, non da chi compila il form. */
    private BookAuthor findAuthor(BookCreateRequest request) {
        boolean unknown = Boolean.TRUE.equals(request.unknownAuthor());
        if (unknown == (request.authorId() != null)) {
            throw new InvalidDataException("L'autore è obbligatorio: indicare authorId oppure unknownAuthor");
        }
        if (unknown) {
            return BookAuthor.unknown();
        }
        return authorRepository.findById(request.authorId())
                .map(author -> new BookAuthor(author.getAuthorId(), author.getName()))
                .orElseThrow(() -> new InvalidDataException("Autore non trovato: aggiungerlo prima del libro"));
    }

    private List<String> genresWithType(BookCreateRequest request) {
        List<String> genres = new ArrayList<>();
        if (request.genres() != null) {
            if (request.genres().contains(Book.TYPE_BOOKS) || request.genres().contains(Book.TYPE_COMICS)) {
                throw new InvalidDataException("Books e Comics si indicano con il tipo, non tra i generi");
            }
            List<String> missing = new ArrayList<>(request.genres());
            missing.removeAll(genreRepository.findExistingNames(request.genres()));
            if (!missing.isEmpty()) {
                throw new InvalidDataException("Generi non presenti nel catalogo: " + String.join(", ", missing));
            }
            genres.addAll(request.genres());
        }
        genres.add(request.type().getGenre());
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
