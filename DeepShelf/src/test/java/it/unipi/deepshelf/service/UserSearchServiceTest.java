package it.unipi.deepshelf.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import it.unipi.deepshelf.dto.UserSearchItemDTO;
import it.unipi.deepshelf.model.mongodb.User;
import it.unipi.deepshelf.repository.mongodb.UserRepository;
import it.unipi.deepshelf.repository.mongodb.UserSearchRepository;
import org.junit.jupiter.api.Test;

class UserSearchServiceTest {

    private final UserSearchRepository searchRepository = mock(UserSearchRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final UserSearchService service = new UserSearchService(searchRepository, userRepository);

    @Test
    void anAtSignSearchesTheUsernamePrefix() {
        when(searchRepository.searchByUsernamePrefix("luc", null, 20))
                .thenReturn(List.of(user("luca", "Luca Rossi"), user("lucia", "Lucia Neri")));

        List<UserSearchItemDTO> result = service.search("@Luc", null);

        assertThat(result).extracting(UserSearchItemDTO::username).containsExactly("luca", "lucia");
        assertThat(result).extracting(UserSearchItemDTO::friend).containsOnly(false);
        verifyNoInteractions(userRepository);
    }

    @Test
    void withoutAtSignItSearchesTheWordsOfTheName() {
        when(searchRepository.searchByWords(List.of("luca", "ross"), null, 20))
                .thenReturn(List.of(user("luca", "Luca Rossi")));

        assertThat(service.search("Luca, Ross", null)).extracting(UserSearchItemDTO::username)
                .containsExactly("luca");
    }

    @Test
    void marksTheFriendsOfWhoIsSearchingAndExcludesHim() {
        when(userRepository.findFriends("anna")).thenReturn(Optional.of(List.of("luca")));
        when(searchRepository.searchByUsernamePrefix("lu", "anna", 20))
                .thenReturn(List.of(user("luca", "Luca Rossi"), user("lucia", "Lucia Neri")));

        List<UserSearchItemDTO> result = service.search("@lu", " Anna");

        assertThat(result).extracting(UserSearchItemDTO::friend).containsExactly(true, false);
        verify(searchRepository).searchByUsernamePrefix("lu", "anna", 20);
    }

    @Test
    void aMissingSearcherIsNotFound() {
        when(userRepository.findFriends("nessuno")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.search("@lu", "nessuno")).isInstanceOf(NotFoundException.class);
    }

    @Test
    void rejectsSearchesThatCannotWork() {
        for (String text : new String[] {null, "", "   ", "@", "@ ", "@lu ca", "@lu*", "?!"}) {
            assertThatThrownBy(() -> service.search(text, null)).isInstanceOf(InvalidDataException.class);
        }
        verifyNoInteractions(searchRepository);
    }

    private static User user(String username, String fullName) {
        User user = new User();
        user.setUsername(username);
        user.setFullName(fullName);
        return user;
    }
}
