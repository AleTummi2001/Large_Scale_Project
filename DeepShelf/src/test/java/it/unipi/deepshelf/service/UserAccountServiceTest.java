package it.unipi.deepshelf.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;

import it.unipi.deepshelf.dto.PasswordChangeRequest;
import it.unipi.deepshelf.dto.UserProfileDTO;
import it.unipi.deepshelf.dto.UserUpdateRequest;
import it.unipi.deepshelf.model.mongodb.User;
import it.unipi.deepshelf.repository.mongodb.UserAccountRepository;
import it.unipi.deepshelf.repository.mongodb.UserRepository;
import it.unipi.deepshelf.util.PasswordHasher;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class UserAccountServiceTest {

    private final UserAccountRepository accountRepository = mock(UserAccountRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final UserAccountService service = new UserAccountService(accountRepository, userRepository);

    @Test
    void changesOnlyTheFieldsThatAreGiven() {
        when(accountRepository.updateDetails("anna", "2000-01-02", null)).thenReturn(Optional.of(user("anna")));

        UserProfileDTO profile = service.updateDetails(" Anna ",
                new UserUpdateRequest(LocalDate.of(2000, 1, 2), null));

        assertThat(profile.username()).isEqualTo("anna");
        verify(accountRepository).updateDetails("anna", "2000-01-02", null);
    }

    @Test
    void savesTheEmailInLowercase() {
        when(accountRepository.updateDetails("anna", null, "anna@example.com")).thenReturn(Optional.of(user("anna")));

        service.updateDetails("anna", new UserUpdateRequest(null, "  Anna@Example.COM "));

        verify(accountRepository).updateDetails("anna", null, "anna@example.com");
    }

    @Test
    void requiresAtLeastOneField() {
        assertThatThrownBy(() -> service.updateDetails("anna", new UserUpdateRequest(null, "  ")))
                .isInstanceOf(InvalidDataException.class);
        verifyNoInteractions(accountRepository);
    }

    @Test
    void aMissingUserIsNotFound() {
        when(accountRepository.updateDetails(anyString(), any(), any())).thenReturn(Optional.empty());
        when(userRepository.findByUsername("nessuno")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateDetails("nessuno", new UserUpdateRequest(null, "a@b.it")))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.changePassword("nessuno", new PasswordChangeRequest("x", "nuovapassword")))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void changesThePasswordWhenTheOldOneIsRight() {
        User anna = user("anna");
        anna.setPasswordHash(PasswordHasher.hash("vecchiapassword"));
        when(userRepository.findByUsername("anna")).thenReturn(Optional.of(anna));
        when(accountRepository.replacePasswordHash(eq("anna"), eq(anna.getPasswordHash()), anyString()))
                .thenReturn(true);

        service.changePassword("Anna", new PasswordChangeRequest("vecchiapassword", "nuovapassword"));

        ArgumentCaptor<String> newHash = ArgumentCaptor.forClass(String.class);
        verify(accountRepository).replacePasswordHash(eq("anna"), eq(anna.getPasswordHash()), newHash.capture());
        assertThat(PasswordHasher.matches("nuovapassword", newHash.getValue())).isTrue();
        assertThat(PasswordHasher.matches("vecchiapassword", newHash.getValue())).isFalse();
    }

    @Test
    void doesNotChangeThePasswordWhenTheOldOneIsWrong() {
        User anna = user("anna");
        anna.setPasswordHash(PasswordHasher.hash("vecchiapassword"));
        when(userRepository.findByUsername("anna")).thenReturn(Optional.of(anna));

        assertThatThrownBy(() -> service.changePassword("anna", new PasswordChangeRequest("sbagliata", "nuovapassword")))
                .isInstanceOf(InvalidCredentialsException.class);
        verify(accountRepository, never()).replacePasswordHash(anyString(), anyString(), anyString());
    }

    @Test
    void rejectsTheSamePasswordAndAConcurrentChange() {
        User anna = user("anna");
        anna.setPasswordHash(PasswordHasher.hash("vecchiapassword"));
        when(userRepository.findByUsername("anna")).thenReturn(Optional.of(anna));
        when(accountRepository.replacePasswordHash(anyString(), anyString(), anyString())).thenReturn(false);

        assertThatThrownBy(() -> service.changePassword("anna",
                new PasswordChangeRequest("vecchiapassword", "vecchiapassword")))
                .isInstanceOf(InvalidDataException.class);
        assertThatThrownBy(() -> service.changePassword("anna",
                new PasswordChangeRequest("vecchiapassword", "nuovapassword")))
                .isInstanceOf(InvalidDataException.class)
                .hasMessageContaining("nel frattempo");
    }

    private static User user(String username) {
        User user = new User();
        user.setUsername(username);
        user.setFullName("Anna Verdi");
        return user;
    }
}
