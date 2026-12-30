package it.unipi.deepshelf.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import it.unipi.deepshelf.dto.RatingsResult;
import it.unipi.deepshelf.dto.UserPageDTO;
import it.unipi.deepshelf.model.mongodb.SharedBook;
import it.unipi.deepshelf.model.mongodb.UserPageView;
import it.unipi.deepshelf.model.mongodb.UserRating;
import it.unipi.deepshelf.repository.mongodb.UserPageRepository;
import org.junit.jupiter.api.Test;

class UserPageServiceTest {

    private final UserPageRepository repository = mock(UserPageRepository.class);
    private final UserPageService service = new UserPageService(repository);

    @Test
    void showsTwentyRatingsAndSaysThereAreMore() {
        when(repository.findPage("anna", 21, 20)).thenReturn(Optional.of(new UserPageView(
                "anna", "Anna Verdi", 3, 2, ratings(21), List.of(new SharedBook("1", "Dune", null)))));

        UserPageDTO page = service.getPage(" ANNA ");

        assertThat(page.lastRated()).hasSize(20);
        assertThat(page.hasMoreRated()).isTrue();
        assertThat(page.shelfCount()).isEqualTo(3);
        assertThat(page.friendsCount()).isEqualTo(2);
        assertThat(page.lastShared()).extracting(SharedBook::getTitle).containsExactly("Dune");
    }

    @Test
    void hasNoMoreWhenTheRatingsAreExactlyTwenty() {
        when(repository.findPage("anna", 21, 20))
                .thenReturn(Optional.of(new UserPageView("anna", "Anna Verdi", 0, 0, ratings(20), List.of())));

        UserPageDTO page = service.getPage("anna");

        assertThat(page.lastRated()).hasSize(20);
        assertThat(page.hasMoreRated()).isFalse();
    }

    @Test
    void anOldUserWithoutTheListsGetsEmptyLists() {
        when(repository.findPage("anna", 21, 20))
                .thenReturn(Optional.of(new UserPageView("anna", "Anna Verdi", 0, 0, null, null)));

        UserPageDTO page = service.getPage("anna");

        assertThat(page.lastRated()).isEmpty();
        assertThat(page.lastShared()).isEmpty();
    }

    @Test
    void answersNotFoundForAMissingUser() {
        when(repository.findPage("nessuno", 21, 20)).thenReturn(Optional.empty());
        when(repository.findRatings("nessuno", 0, 21)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getPage("nessuno")).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.getRatings("nessuno", 0)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void readsTheNextPageOfRatings() {
        when(repository.findRatings("anna", 20, 21)).thenReturn(Optional.of(ratings(5)));

        RatingsResult result = service.getRatings("Anna", 20);

        assertThat(result.ratings()).hasSize(5);
        assertThat(result.hasMore()).isFalse();
        verify(repository).findRatings("anna", 20, 21);
    }

    @Test
    void rejectsANegativeOffset() {
        assertThatThrownBy(() -> service.getRatings("anna", -1)).isInstanceOf(InvalidOffsetException.class);
        verifyNoInteractions(repository);
    }

    private static List<UserRating> ratings(int count) {
        List<UserRating> list = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            list.add(new UserRating(String.valueOf(i), 8, "Libro " + i, null));
        }
        return list;
    }
}
