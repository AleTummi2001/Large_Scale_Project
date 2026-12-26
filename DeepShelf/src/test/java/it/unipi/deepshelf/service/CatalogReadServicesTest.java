package it.unipi.deepshelf.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import it.unipi.deepshelf.dto.AuthorDTO;
import it.unipi.deepshelf.dto.BookDetailsDTO;
import it.unipi.deepshelf.dto.CommentsResult;
import it.unipi.deepshelf.model.mongodb.Author;
import it.unipi.deepshelf.model.mongodb.Book;
import it.unipi.deepshelf.model.mongodb.BookAuthor;
import it.unipi.deepshelf.model.mongodb.Comment;
import it.unipi.deepshelf.repository.mongodb.AuthorRepository;
import it.unipi.deepshelf.repository.mongodb.BookRepository;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Richiede MongoDB su localhost:27017. Usa il database deepshelf_test, non quello dell'applicazione. */
@DataMongoTest(properties = "spring.mongodb.uri=mongodb://localhost:27017/deepshelf_test")
@Import({BookDetailsService.class, CommentService.class, AuthorService.class,
        BookRepository.class, AuthorRepository.class})
class CatalogReadServicesTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private BookDetailsService bookDetailsService;

    @MockitoBean
    private HistBookService histBookService;

    @Autowired
    private CommentService commentService;

    @Autowired
    private AuthorService authorService;

    @BeforeEach
    void emptyCollections() {
        mongoTemplate.remove(new Query(), Book.class);
        mongoTemplate.remove(new Query(), Author.class);
    }

    @Test
    void readsTheBookAndItsAuthor() {
        Author author = new Author();
        author.setName("Jack Kirby");
        author.setCountry("United States");
        mongoTemplate.insert(author);
        Book comic = book(new BookAuthor(author.getAuthorId(), author.getName()), 0);

        BookDetailsDTO details = bookDetailsService.getDetails(comic.getBookId());
        assertThat(details.title()).isEqualTo("Hunger Dogs");
        assertThat(details.penciler()).containsExactly("Greg Theakston");
        assertThat(details.pages()).isNull();

        AuthorDTO read = authorService.getAuthor(details.author().getAuthorId());
        assertThat(read.name()).isEqualTo("Jack Kirby");
        assertThat(read.country()).isEqualTo("United States");
    }

    @Test
    void anUnknownAuthorHasNoId() {
        Book comic = book(BookAuthor.unknown(), 0);

        assertThat(bookDetailsService.getDetails(comic.getBookId()).author().getAuthorId()).isNull();
    }

    @Test
    void readsTheCommentsFromTheNewestTwentyAtATime() {
        String bookId = book(BookAuthor.unknown(), 45).getBookId();

        CommentsResult first = commentService.getComments(bookId, 0);
        assertThat(texts(first)).hasSize(20).startsWith("45", "44").endsWith("26");
        assertThat(first.hasMore()).isTrue();
        assertThat(first.comments().getFirst().getCommentId()).isNotBlank();

        CommentsResult last = commentService.getComments(bookId, 40);
        assertThat(texts(last)).containsExactly("5", "4", "3", "2", "1");
        assertThat(last.hasMore()).isFalse();

        assertThat(commentService.getComments(bookId, 60).comments()).isEmpty();
    }

    @Test
    void hasNoMoreCommentsAfterExactlyTwenty() {
        CommentsResult result = commentService.getComments(book(BookAuthor.unknown(), 20).getBookId(), 0);

        assertThat(result.comments()).hasSize(20);
        assertThat(result.hasMore()).isFalse();
    }

    @Test
    void aBookWithoutCommentsHasAnEmptyList() {
        CommentsResult result = commentService.getComments(book(BookAuthor.unknown(), 0).getBookId(), 0);

        assertThat(result.comments()).isEmpty();
        assertThat(result.hasMore()).isFalse();
    }

    @Test
    void rejectsMissingIdsAndNegativeOffsets() {
        for (String id : List.of(new ObjectId().toHexString(), "unknown")) {
            assertThatThrownBy(() -> bookDetailsService.getDetails(id)).isInstanceOf(NotFoundException.class);
            assertThatThrownBy(() -> commentService.getComments(id, 0)).isInstanceOf(NotFoundException.class);
            assertThatThrownBy(() -> authorService.getAuthor(id)).isInstanceOf(NotFoundException.class);
        }
        assertThatThrownBy(() -> commentService.getComments(new ObjectId().toHexString(), -1))
                .isInstanceOf(InvalidOffsetException.class);
    }

    private Book book(BookAuthor author, int comments) {
        Book book = new Book();
        book.setTitle("Hunger Dogs");
        book.setAuthor(author);
        book.setGenres(List.of(Book.TYPE_COMICS));
        book.setPenciler(List.of("Greg Theakston"));
        for (int i = 1; i <= comments; i++) {
            book.getComments().add(new Comment("anna", String.valueOf(i)));
        }
        return mongoTemplate.insert(book);
    }

    private List<String> texts(CommentsResult result) {
        return result.comments().stream().map(Comment::getText).toList();
    }
}
