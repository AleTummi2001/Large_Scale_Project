package it.unipi.deepshelf.dataimport;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import it.unipi.deepshelf.model.mongodb.Author;
import it.unipi.deepshelf.model.mongodb.Book;
import it.unipi.deepshelf.model.mongodb.BookAuthor;
import it.unipi.deepshelf.model.mongodb.Genre;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

@Component
@Profile("import")
public class CatalogImporter {

    private static final Logger log = LoggerFactory.getLogger(CatalogImporter.class);
    private static final int BATCH_SIZE = 1000;

    private final MongoTemplate mongoTemplate;
    private final Path datasetDir;

    public CatalogImporter(MongoTemplate mongoTemplate, @Value("${catalog.import.dir}") Path datasetDir) {
        this.mongoTemplate = mongoTemplate;
        this.datasetDir = datasetDir;
    }

    public void importCatalog() throws IOException {
        Path authorsFile = findFile("authors.json");
        Path booksFile = findFile("books.json");

        if (!isCatalogEmpty()) {
            log.warn("Il catalogo contiene già dati: nessuna modifica. Per ricaricarlo, elimina prima "
                    + "le collezioni books, authors e genres.");
            logCounts();
            return;
        }

        Map<String, BookAuthor> authorsByName = importAuthors(authorsFile);
        Set<String> genres = importBooks(booksFile, authorsByName);
        mongoTemplate.insert(genres.stream().map(Genre::new).toList(), Genre.class);

        log.info("Importazione completata.");
        logCounts();
    }

    /** Restituisce, per ogni nome, la copia dell'autore da incorporare nei suoi libri. */
    private Map<String, BookAuthor> importAuthors(Path file) throws IOException {
        List<Author> authors = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(file)) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                authors.add(toAuthor(Document.parse(line)));
            }
        }
        // Dopo l'inserimento ogni Author contiene l'id assegnato
        mongoTemplate.insert(authors, Author.class);

        Map<String, BookAuthor> authorsByName = new HashMap<>();
        for (Author author : authors) {
            authorsByName.put(author.getName(), new BookAuthor(author.getAuthorId(), author.getName()));
        }
        return authorsByName;
    }

    /** Legge i libri riga per riga, li inserisce a blocchi e restituisce i generi incontrati. */
    private Set<String> importBooks(Path file, Map<String, BookAuthor> authorsByName) throws IOException {
        Set<String> genres = new TreeSet<>();
        List<Book> batch = new ArrayList<>(BATCH_SIZE);
        try (BufferedReader reader = Files.newBufferedReader(file)) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                Book book = toBook(Document.parse(line), authorsByName);
                genres.addAll(book.getGenres());
                batch.add(book);
                if (batch.size() == BATCH_SIZE) {
                    mongoTemplate.insert(batch, Book.class);
                    batch.clear();
                }
            }
        }
        if (!batch.isEmpty()) {
            mongoTemplate.insert(batch, Book.class);
        }
        return genres;
    }

    private Author toAuthor(Document source) {
        Author author = new Author();
        author.setName(source.getString("Name"));
        author.setGender(source.getString("Gender"));
        author.setAbout(source.getString("About"));
        author.setBorn(source.getString("Born"));
        author.setDied(source.getString("Died"));
        author.setWebsite(source.getString("Website"));
        author.setCountry(source.getString("Country"));
        return author;
    }

    private Book toBook(Document source, Map<String, BookAuthor> authorsByName) {
        // Embedding: nel file l'autore è solo un nome, nel libro diventa {authorId, fullName}
        BookAuthor author = authorsByName.get(source.getString("Author"));
        if (author == null) {
            throw new IllegalStateException("Autore non presente in authors.json: " + source.getString("Author"));
        }

        Book book = new Book();
        book.setAuthor(author);
        book.setTitle(source.getString("Title"));
        book.setCoverImage(source.getString("CoverImg"));
        book.setGenres(source.getList("Genres", String.class));
        book.setPublishYear(source.getInteger("PublishYear"));
        book.setDescription(source.getString("Description"));
        book.setLanguage(source.getString("Language"));
        book.setCharacters(source.getList("Characters", String.class));
        book.setPages(missingIfZero(source.getInteger("Pages")));
        book.setPublisher(source.getString("Publisher"));
        book.setAwards(source.getList("Awards", String.class));
        book.setSettings(source.getList("Setting", String.class));
        book.setPrice(missingIfZero(source.getDouble("Price")));
        book.setPenciler(source.getList("Pencilers", String.class));
        book.setCoverArtist(source.getList("Cover_Artists", String.class));
        book.setEditor(source.getList("Editors", String.class));
        book.setColourist(source.getList("Colourist", String.class));
        book.setSeries(source.getList("Comic_Series", String.class));
        return book;
    }

    /** Nel dataset 0 indica un dato mancante: con null il campo non viene scritto nel documento. */
    private <T extends Number> T missingIfZero(T value) {
        return value == null || value.doubleValue() == 0 ? null : value;
    }

    /** Cerca anche nella cartella superiore: IntelliJ può avviare il programma dal progetto o dal modulo. */
    private Path findFile(String name) throws FileNotFoundException {
        for (Path dir : List.of(datasetDir, Path.of("..").resolve(datasetDir))) {
            if (Files.exists(dir.resolve(name))) {
                return dir.resolve(name);
            }
        }
        throw new FileNotFoundException(name + " non trovato in " + datasetDir.toAbsolutePath());
    }

    private boolean isCatalogEmpty() {
        return !mongoTemplate.exists(new Query(), Author.class)
                && !mongoTemplate.exists(new Query(), Book.class)
                && !mongoTemplate.exists(new Query(), Genre.class);
    }

    private void logCounts() {
        log.info("Libri: {}, autori: {}, generi: {}",
                mongoTemplate.count(new Query(), Book.class),
                mongoTemplate.count(new Query(), Author.class),
                mongoTemplate.count(new Query(), Genre.class));
    }
}
