package it.unipi.deepshelf.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;

import it.unipi.deepshelf.dto.LoginRequest;
import it.unipi.deepshelf.dto.UserProfileDTO;
import it.unipi.deepshelf.dto.UserRegistrationRequest;
import it.unipi.deepshelf.model.mongodb.User;
import it.unipi.deepshelf.model.neo4j.UserNode;
import it.unipi.deepshelf.repository.mongodb.UserRepository;
import it.unipi.deepshelf.repository.neo4j.UserNodeRepository;
import it.unipi.deepshelf.util.PasswordHasher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.neo4j.driver.exceptions.ServiceUnavailableException;
import org.springframework.dao.DuplicateKeyException;

/** Non servono i database: i repository sono simulati. */
class UserServiceTest {

    private UserRepository userRepository;
    private UserNodeRepository userNodeRepository;
    private UserService userService;

    @BeforeEach
    void prepare() {
        userRepository = mock(UserRepository.class);
        userNodeRepository = mock(UserNodeRepository.class);
        userService = new UserService(userRepository, userNodeRepository);
        when(userRepository.insert(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void registersTheUserWithLowercaseUsernameAndHashedPassword() {
        UserProfileDTO profile = userService.register(request("Ginevra.Guidi", "segreta123"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).insert(saved.capture());
        User user = saved.getValue();
        assertThat(user.getUsername()).isEqualTo("ginevra.guidi");
        assertThat(user.getFullName()).isEqualTo("Ginevra Guidi");
        assertThat(user.getFullNameWords()).containsExactly("ginevra", "guidi");
        assertThat(user.getBirthDate()).isEqualTo("2003-05-14");
        assertThat(user.getRole()).isEqualTo(User.ROLE_USER);
        assertThat(user.getRegistrationDate()).isNotNull();
        assertThat(user.getFriends()).isEmpty();
        assertThat(user.getPasswordHash()).doesNotContain("segreta123");
        assertThat(PasswordHasher.matches("segreta123", user.getPasswordHash())).isTrue();
        assertThat(profile.username()).isEqualTo("ginevra.guidi");
    }

    @Test
    void createsTheUserNodeInNeo4j() {
        userService.register(request("ginevra", "segreta123"));

        verify(userNodeRepository).save(new UserNode("ginevra", "Ginevra Guidi"));
    }

    @Test
    void keepsTheUserWhenNeo4jIsDown() {
        doThrow(new ServiceUnavailableException("spento")).when(userNodeRepository).save(any());

        UserProfileDTO profile = userService.register(request("ginevra", "segreta123"));

        assertThat(profile.username()).isEqualTo("ginevra");
        verify(userRepository).insert(any());
    }

    @Test
    void refusesAUsernameAlreadyTaken() {
        when(userRepository.existsByUsername("ginevra")).thenReturn(true);

        assertThatThrownBy(() -> userService.register(request("Ginevra", "segreta123")))
                .isInstanceOf(UsernameTakenException.class);
        verify(userRepository, never()).insert(any());
        verify(userNodeRepository, never()).save(any());
    }

    @Test
    void refusesAUsernameTakenInTheSameMoment() {
        when(userRepository.insert(any())).thenThrow(new DuplicateKeyException("duplicato"));

        assertThatThrownBy(() -> userService.register(request("ginevra", "segreta123")))
                .isInstanceOf(UsernameTakenException.class);
        verify(userNodeRepository, never()).save(any());
    }

    @Test
    void refusesUsernamesThatWouldBreakTheKeys() {
        for (String username : new String[] {"ab", "con spazio", "due:punti", "gra{ffe}", "a".repeat(31)}) {
            assertThatThrownBy(() -> userService.register(request(username, "segreta123")))
                    .as(username).isInstanceOf(InvalidDataException.class);
        }
        verify(userRepository, never()).insert(any());
    }

    @Test
    void logsInWithTheRightCredentials() {
        when(userRepository.findByUsername("ginevra")).thenReturn(Optional.of(storedUser("segreta123")));

        UserProfileDTO profile = userService.login(new LoginRequest(" Ginevra ", "segreta123"));

        assertThat(profile.username()).isEqualTo("ginevra");
        assertThat(profile.fullName()).isEqualTo("Ginevra Guidi");
    }

    @Test
    void rejectsAWrongPasswordAndAnUnknownUserInTheSameWay() {
        when(userRepository.findByUsername("ginevra")).thenReturn(Optional.of(storedUser("segreta123")));
        when(userRepository.findByUsername("nessuno")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.login(new LoginRequest("ginevra", "sbagliata")))
                .isInstanceOf(InvalidCredentialsException.class).hasMessage("Username o password non corretti");
        assertThatThrownBy(() -> userService.login(new LoginRequest("nessuno", "segreta123")))
                .isInstanceOf(InvalidCredentialsException.class).hasMessage("Username o password non corretti");
    }

    private static UserRegistrationRequest request(String username, String password) {
        return new UserRegistrationRequest(username, "Ginevra Guidi", LocalDate.of(2003, 5, 14),
                "Ginevra@Example.com", password);
    }

    private static User storedUser(String password) {
        User user = new User();
        user.setUsername("ginevra");
        user.setFullName("Ginevra Guidi");
        user.setPasswordHash(PasswordHasher.hash(password));
        return user;
    }
}
