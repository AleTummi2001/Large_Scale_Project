package it.unipi.deepshelf.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;

import it.unipi.deepshelf.model.mongodb.UserRating;
import it.unipi.deepshelf.repository.mongodb.UserRatingRepository;
import it.unipi.deepshelf.repository.mongodb.UserRepository;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class UserRatingServiceTest {

    private static final String BOOK = "665f1c2e8a1b2c3d4e5f6a7b";

    private final UserRatingRepository ratingRepository = mock(UserRatingRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final UserRatingService service = new UserRatingService(ratingRepository, userRepository);

    @Test
    void addsAVoteBetween1And10() {
        when(userRepository.existsByUsername("anna")).thenReturn(true);
        when(ratingRepository.addRating(any(), any())).thenReturn(true);

        service.addRating(" Anna", BOOK, 1, "Dune", null);
        service.addRating("anna", BOOK, 10, "Dune", "dune.jpg");

        // UserRating non ha equals: si controllano i campi dell'ultimo voto passato al repository
        ArgumentCaptor<UserRating> saved = ArgumentCaptor.forClass(UserRating.class);
        verify(ratingRepository, times(2)).addRating(eq("anna"), saved.capture());
        UserRating last = saved.getValue();
        assertThat(last.getBookId()).isEqualTo(BOOK);
        assertThat(last.getRating()).isEqualTo(10);
        assertThat(last.getTitle()).isEqualTo("Dune");
        assertThat(last.getCoverImage()).isEqualTo("dune.jpg");
    }

    @Test
    void rejectsVotesOutsideTheScaleAndInvalidBookIds() {
        for (int rating : new int[] {0, 11, -3}) {
            assertThatThrownBy(() -> service.addRating("anna", BOOK, rating, "Dune", null))
                    .isInstanceOf(InvalidDataException.class);
            assertThatThrownBy(() -> service.changeRating("anna", BOOK, rating))
                    .isInstanceOf(InvalidDataException.class);
        }
        for (String bookId : new String[] {null, "", "non-un-id", "123"}) {
            assertThatThrownBy(() -> service.addRating("anna", bookId, 5, "Dune", null))
                    .isInstanceOf(InvalidDataException.class);
            assertThatThrownBy(() -> service.removeRating("anna", bookId)).isInstanceOf(InvalidDataException.class);
        }
        verifyNoInteractions(ratingRepository, userRepository);
    }

    @Test
    void aMissingUserIsNotFoundAndAnExistingVoteIsRefused() {
        when(userRepository.existsByUsername("nessuno")).thenReturn(false);
        when(userRepository.existsByUsername("anna")).thenReturn(true);
        when(ratingRepository.addRating(any(), any())).thenReturn(false);

        assertThatThrownBy(() -> service.addRating("nessuno", BOOK, 5, "Dune", null))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.addRating("anna", BOOK, 5, "Dune", null))
                .isInstanceOf(InvalidDataException.class)
                .hasMessageContaining("già stato votato");
    }

    @Test
    void changingAndRemovingReturnTheOldVote() {
        when(ratingRepository.changeRating("anna", new ObjectId(BOOK), 3)).thenReturn(Optional.of(8));
        when(ratingRepository.removeRating("anna", new ObjectId(BOOK))).thenReturn(Optional.of(3));

        assertThat(service.changeRating("Anna", BOOK, 3)).isEqualTo(8);
        assertThat(service.removeRating("anna", BOOK)).isEqualTo(3);
    }

    @Test
    void aMissingVoteIsNotFound() {
        when(ratingRepository.changeRating(any(), any(), anyInt()))
                .thenReturn(Optional.empty());
        when(ratingRepository.removeRating(any(), any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.changeRating("anna", BOOK, 5)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.removeRating("anna", BOOK)).isInstanceOf(NotFoundException.class);
    }
}
