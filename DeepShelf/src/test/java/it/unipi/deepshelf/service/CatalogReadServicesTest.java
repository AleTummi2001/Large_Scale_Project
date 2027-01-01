package it.unipi.deepshelf.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import java.util.List;

import it.unipi.deepshelf.dto.AuthorDTO;
import it.unipi.deepshelf.dto.BookDetailsDTO;
import it.unipi.deepshelf.dto.CommentsResult;
import it.unipi.deepshelf.model.mongodb.Author;
import it.unipi.deepshelf.model.mongodb.Book;
import it.unipi.deepshelf.model.mongodb.BookAuthor;
import it.unipi.deepshelf.model.mongodb.Comment;
import it.unipi.deepshelf.model.mongodb.User;
import it.unipi.deepshelf.repository.mongodb.AuthorRepository;
import it.unipi.deepshelf.repository.mongodb.BookRepository;
import it.unipi.deepshelf.repository.mongodb.UserRatingRepository;
import it.unipi.deepshelf.repository.mongodb.UserRepository;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** Richiede MongoDB su localhost:27017. Usa il database deepshelf_test, non quello dell'applicazione. */
@DataMongoTest(properties = "spring.mongodb.uri=mongodb://localhost:27017/deepshelf_test")
@Import({BookDetailsService.class, CommentService.class, AuthorService.class,
        BookRepository.class, AuthorRepository.class, UserRepository.class,
        UserRatingService.class, UserRatingRepository.class})
class CatalogReadServicesTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private BookDetailsService bookDetailsService;

    @MockitoBean
    private HistBookService histBookService;

    @Autowired
    private UserRatingService userRatingService;

    @MockitoSpyBean
    private UserRatingRepository userRatingRepository;

    @Autowired
    private CommentService commentService;

    @Autowired
    private AuthorService authorService;

    @BeforeEach
    void emptyCollections() {
        mongoTemplate.remove(new Query(), Book.class);
        mongoTemplate.remove(new Query(), Author.class);
        mongoTemplate.remove(new Query(), User.class);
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

    @Test
    void aNewCommentIsTheLastOfTheArrayAndTheFirstShown() {
        user("anna");
        String bookId = book(BookAuthor.unknown(), 2).getBookId();

        Comment added = commentService.addComment(bookId, " Anna ", "  Bellissimo!  ");

        Comment shown = commentService.getComments(bookId, 0).comments().getFirst();
        assertThat(shown.getCommentId()).isEqualTo(added.getCommentId());
        assertThat(shown.getUsername()).isEqualTo("anna");
        assertThat(shown.getText()).isEqualTo("Bellissimo!");

        List<Document> stored = mongoTemplate.getCollection("books").find().first()
                .getList("comments", Document.class);
        assertThat(stored).hasSize(3);
        assertThat(stored.getLast()).containsOnlyKeys("commentId", "username", "text")
                .containsEntry("commentId", new ObjectId(added.getCommentId()));
    }

    @Test
    void theSameUserCanCommentTwice() {
        user("anna");
        String bookId = book(BookAuthor.unknown(), 0).getBookId();

        commentService.addComment(bookId, "anna", "uno");
        commentService.addComment(bookId, "anna", "due");

        assertThat(texts(commentService.getComments(bookId, 0))).containsExactly("due", "uno");
    }

    @Test
    void rejectsACommentWithAMissingUserOrBook() {
        user("anna");
        String bookId = book(BookAuthor.unknown(), 0).getBookId();

        assertThatThrownBy(() -> commentService.addComment(bookId, "nessuno", "Ciao"))
                .isInstanceOf(NotFoundException.class).hasMessage("Utente non trovato");
        for (String id : List.of(new ObjectId().toHexString(), "unknown")) {
            assertThatThrownBy(() -> commentService.addComment(id, "anna", "Ciao"))
                    .isInstanceOf(NotFoundException.class).hasMessage("Libro non trovato");
        }
        assertThat(commentService.getComments(bookId, 0).comments()).isEmpty();
    }

    @Test
    void openingABookUpdatesTheOldCopyInTheVoteOfThatUserOnly() {
        user("anna");
        user("bruno");
        String bookId = book(BookAuthor.unknown(), 0).getBookId();
        String otherId = new ObjectId().toHexString();
        for (String username : List.of("anna", "bruno")) {
            userRatingService.addRating(username, otherId, 4, "Altro", "altro.jpg");
            userRatingService.addRating(username, bookId, 8, "Titolo vecchio", "vecchia.jpg");
        }

        bookDetailsService.getDetails(bookId);
        assertThat(votes("anna").get(1)).containsEntry("title", "Titolo vecchio");

        bookDetailsService.openDetails(bookId, "Anna");

        assertThat(votes("anna").get(0)).containsEntry("title", "Altro").containsEntry("coverImage", "altro.jpg");
        assertThat(votes("anna").get(1)).containsOnlyKeys("bookId", "rating", "title")
                .containsEntry("title", "Hunger Dogs").containsEntry("rating", 8);
        assertThat(votes("bruno").get(1)).containsEntry("title", "Titolo vecchio");
    }

    @Test
    void theCopyIsWrittenOnlyWhenItIsDifferent() {
        user("anna");
        ObjectId bookId = new ObjectId();
        assertThat(userRatingRepository.refreshBookCopy("anna", bookId, "Dune", null)).isFalse();
        userRatingService.addRating("anna", bookId.toHexString(), 8, "Dune", null);

        assertThat(userRatingRepository.refreshBookCopy("anna", bookId, "Dune", null)).isFalse();
        assertThat(userRatingRepository.refreshBookCopy("anna", bookId, "Dune", "nuova.jpg")).isTrue();
        assertThat(userRatingRepository.refreshBookCopy("anna", bookId, "Dune", "nuova.jpg")).isFalse();
        assertThat(votes("anna").getFirst()).containsEntry("coverImage", "nuova.jpg");
    }

    @Test
    void theBookOpensEvenIfTheCopyCannotBeUpdated() {
        String bookId = book(BookAuthor.unknown(), 0).getBookId();
        doThrow(new DataAccessResourceFailureException("giù"))
                .when(userRatingRepository).refreshBookCopy(any(), any(), any(), any());

        assertThat(bookDetailsService.openDetails(bookId, "anna").title()).isEqualTo("Hunger Dogs");
        assertThat(bookDetailsService.openDetails(bookId, "nessuno").title()).isEqualTo("Hunger Dogs");
    }

    private List<Document> votes(String username) {
        return mongoTemplate.getCollection("users").find(new Document("username", username)).first()
                .getList("ratings", Document.class);
    }

    private void user(String username) {
        User user = new User();
        user.setUsername(username);
        mongoTemplate.insert(user);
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
