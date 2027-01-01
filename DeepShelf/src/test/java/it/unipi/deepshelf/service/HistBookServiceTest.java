package it.unipi.deepshelf.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import it.unipi.deepshelf.model.mongodb.Book;
import it.unipi.deepshelf.model.redis.HistBookEntry;
import it.unipi.deepshelf.repository.mongodb.BookRepository;
import it.unipi.deepshelf.repository.redis.HistBookRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;

class HistBookServiceTest {

    private final BookRepository bookRepository = mock(BookRepository.class);
    private final HistBookRepository histBookRepository = mock(HistBookRepository.class);
    private final HistBookService histBookService = new HistBookService(histBookRepository);
    private final BookDetailsService bookDetailsService = new BookDetailsService(bookRepository, histBookService,
            mock(UserRatingService.class));

    @Test
    void openingABookSavesTheVisitWithALowercaseUsername() {
        bookExists();

        bookDetailsService.openDetails("1", "Anna");

        verify(histBookRepository).save(eq("anna"), eq(new HistBookEntry(null, "Hunger Dogs", null)), anyLong());
    }

    @Test
    void theBookOpensEvenWhenRedisIsDown() {
        bookExists();
        doThrow(new RedisConnectionFailureException("down")).when(histBookRepository)
                .save(any(), any(), anyLong());

        assertThat(bookDetailsService.openDetails("1", "anna").title()).isEqualTo("Hunger Dogs");
    }

    @Test
    void aMissingBookOrAnonymousReadingSavesNothing() {
        assertThatThrownBy(() -> bookDetailsService.openDetails("2", "anna")).isInstanceOf(NotFoundException.class);
        bookExists();
        bookDetailsService.getDetails("1");

        verifyNoInteractions(histBookRepository);
    }

    @Test
    void rejectsUsernamesThatWouldChangeTheKey() {
        for (String username : new String[] {"", " ", "anna:histbook", "{anna}", "anna rossi"}) {
            assertThatThrownBy(() -> histBookService.getHistBook(username))
                    .isInstanceOf(InvalidUsernameException.class);
            assertThatThrownBy(() -> bookDetailsService.openDetails("1", username))
                    .isInstanceOf(InvalidUsernameException.class);
        }
        verifyNoInteractions(bookRepository, histBookRepository);
    }

    @Test
    void readingTheHistoryFailsWhenRedisIsDown() {
        when(histBookRepository.findAll("anna")).thenThrow(new RedisConnectionFailureException("down"));

        assertThatThrownBy(() -> histBookService.getHistBook("anna"))
                .isInstanceOf(HistBookUnavailableException.class);
    }

    private void bookExists() {
        Book book = new Book();
        book.setTitle("Hunger Dogs");
        when(bookRepository.findDetails("1")).thenReturn(Optional.of(book));
    }
}
