package it.unipi.deepshelf.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import it.unipi.deepshelf.dto.BookPreviewDTO;
import it.unipi.deepshelf.dto.BookSearchRequest;
import it.unipi.deepshelf.dto.BookSearchResult;
import it.unipi.deepshelf.dto.BookSort;
import it.unipi.deepshelf.dto.BookType;
import it.unipi.deepshelf.model.mongodb.Book;
import it.unipi.deepshelf.model.mongodb.BookAuthor;
import it.unipi.deepshelf.repository.mongodb.BookSearchRepository;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

/** Richiede MongoDB su localhost:27017. Usa il database deepshelf_test, non quello dell'applicazione. */
@DataMongoTest(properties = "spring.mongodb.uri=mongodb://localhost:27017/deepshelf_test")
@Import({BookSearchService.class, BookSearchRepository.class})
class BookSearchServiceTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private BookSearchService service;

    @BeforeEach
    void prepare() {
        mongoTemplate.remove(new Query(), Book.class);
        save("The Hunger Games", "Suzanne Collins", 2008, 4.5, "Dystopia", "Books");
        save("Catching Fire", "Suzanne Collins", 2009, 3.0, "Dystopia", "Books");
        save("What Is Art? (Essays)", "Leo Tolstoy", 1897, 0, "Philosophy", "Books");

        Book comic = book("Hunger Dogs", "Jack Kirby", 1985, 5.0, "Dystopia", "Comics");
        comic.setPenciler(List.of("Jack Kirby", "Greg Theakston"));
        comic.setCoverArtist(List.of("Jack Kirby"));
        mongoTemplate.insert(comic);
    }

    @Test
    void findsBooksByWordOrBeginningOfAWord() {
        assertThat(titles(title("HUNGER"))).containsExactly("Hunger Dogs", "The Hunger Games");
        assertThat(titles(title("hung"))).containsExactly("Hunger Dogs", "The Hunger Games");
        assertThat(titles(author("collins"))).containsExactly("Catching Fire", "The Hunger Games");
        assertThat(titles(title("unger"))).isEmpty();
    }

    @Test
    void requiresAllTheWordsInAnyOrder() {
        assertThat(titles(title("games hunger"))).containsExactly("The Hunger Games");
        assertThat(titles(author("Collins, Suzanne"))).containsExactly("Catching Fire", "The Hunger Games");
        assertThat(titles(title("hunger fire"))).isEmpty();
    }

    @Test
    void ignoresPunctuation() {
        assertThat(titles(title("art? ("))).containsExactly("What Is Art? (Essays)");
        assertInvalid(title(".*"));
        assertInvalid(author("?"));
    }

    @Test
    void combinesGenreAndType() {
        assertThat(titles(genre("Dystopia", BookType.ALL))).hasSize(3);
        assertThat(titles(genre("Dystopia", BookType.COMICS))).containsExactly("Hunger Dogs");
        assertThat(titles(genre("Dystopia", BookType.BOOKS))).containsExactly("Catching Fire", "The Hunger Games");
    }

    @Test
    void combinesAllTheFilledFields() {
        assertThat(titles(new BookSearchRequest("hunger", "collins", "Dystopia", BookType.BOOKS, 2008, 2008,
                null, null, null, null))).containsExactly("The Hunger Games");
        assertThat(titles(new BookSearchRequest("hunger", "tolstoy", null, null, null, null,
                null, null, null, null))).isEmpty();
    }

    @Test
    void acceptsAnOpenYearInterval() {
        assertThat(titles(years(2008, null))).containsExactly("Catching Fire", "The Hunger Games");
        assertThat(titles(years(null, 1985))).containsExactly("Hunger Dogs", "What Is Art? (Essays)");
        assertThat(titles(years(1985, 2008))).containsExactly("Hunger Dogs", "The Hunger Games");
    }

    @Test
    void searchesTheComicsFieldsByExactName() {
        assertThat(titles(comicFields(BookType.ALL, "Greg Theakston", null))).containsExactly("Hunger Dogs");
        assertThat(titles(comicFields(BookType.COMICS, null, "Jack Kirby"))).containsExactly("Hunger Dogs");
        assertThat(titles(comicFields(BookType.COMICS, "Greg Theakston", "Gene Colan"))).isEmpty();
        assertThat(titles(comicFields(BookType.ALL, "Theakston", null))).isEmpty();
        assertThat(titles(comicFields(BookType.ALL, null, "Kirby"))).isEmpty();
    }

    @Test
    void sortsByRatingFromTheHighest() {
        assertThat(titles(new BookSearchRequest(null, null, "Dystopia", null, null, null, null, null,
                BookSort.RATING, null))).containsExactly("Hunger Dogs", "The Hunger Games", "Catching Fire");
    }

    @Test
    void showsTwentyBooksAtATimeWithoutRepeatingThem() {
        List<Book> sameTitle = new ArrayList<>();
        for (int i = 0; i < 45; i++) {
            sameTitle.add(book("Annual #1", "unknown", 1990, 0, "Superhero", "Comics"));
        }
        mongoTemplate.insert(sameTitle, Book.class);

        for (BookSort sort : BookSort.values()) {
            BookSearchResult first = service.search(annual(sort, 0));
            BookSearchResult second = service.search(annual(sort, 20));
            BookSearchResult third = service.search(annual(sort, 40));

            assertThat(first.books()).hasSize(20);
            assertThat(second.books()).hasSize(20);
            assertThat(third.books()).hasSize(5);
            assertThat(List.of(first.hasMore(), second.hasMore(), third.hasMore()))
                    .containsExactly(true, true, false);

            List<BookPreviewDTO> shown = new ArrayList<>(first.books());
            shown.addAll(second.books());
            shown.addAll(third.books());
            assertThat(shown).extracting(BookPreviewDTO::bookId).doesNotHaveDuplicates();
        }
    }

    @Test
    void hasNoMoreWhenTheLastPageIsFull() {
        List<Book> books = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            books.add(book("Annual #" + i, "unknown", 1990, 0, "Superhero", "Comics"));
        }
        mongoTemplate.insert(books, Book.class);

        BookSearchResult result = service.search(annual(BookSort.TITLE, 0));
        assertThat(result.books()).hasSize(20);
        assertThat(result.hasMore()).isFalse();
    }

    @Test
    void rejectsInvalidSearches() {
        assertInvalid(genre(null, BookType.COMICS));
        assertInvalid(title("   "));
        assertInvalid(genre("Comics", BookType.ALL));
        assertInvalid(comicFields(BookType.BOOKS, "kirby", null));
        assertInvalid(years(2010, 2000));
        assertInvalid(annual(BookSort.TITLE, -1));
    }

    private void assertInvalid(BookSearchRequest request) {
        assertThatThrownBy(() -> service.search(request)).isInstanceOf(InvalidSearchException.class);
    }

    private List<String> titles(BookSearchRequest request) {
        return service.search(request).books().stream().map(BookPreviewDTO::title).toList();
    }

    private BookSearchRequest title(String title) {
        return new BookSearchRequest(title, null, null, null, null, null, null, null, null, null);
    }

    private BookSearchRequest author(String author) {
        return new BookSearchRequest(null, author, null, null, null, null, null, null, null, null);
    }

    private BookSearchRequest genre(String genre, BookType type) {
        return new BookSearchRequest(null, null, genre, type, null, null, null, null, null, null);
    }

    private BookSearchRequest years(Integer from, Integer to) {
        return new BookSearchRequest(null, null, null, null, from, to, null, null, null, null);
    }

    private BookSearchRequest comicFields(BookType type, String penciler, String coverArtist) {
        return new BookSearchRequest(null, null, null, type, null, null, penciler, coverArtist, null, null);
    }

    private BookSearchRequest annual(BookSort sort, int offset) {
        return new BookSearchRequest("annual", null, null, null, null, null, null, null, sort, offset);
    }

    private void save(String title, String author, int year, double rating, String... genres) {
        mongoTemplate.insert(book(title, author, year, rating, genres));
    }

    private Book book(String title, String author, int year, double rating, String... genres) {
        Book book = new Book();
        book.setTitle(title);
        book.setAuthor(new BookAuthor(new ObjectId().toHexString(), author));
        book.setPublishYear(year);
        book.setRating(rating);
        book.setGenres(List.of(genres));
        return book;
    }
}
