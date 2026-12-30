package it.unipi.deepshelf.dto;

import java.time.Instant;

import it.unipi.deepshelf.model.mongodb.User;

/** Il profilo che si restituisce: mai la password cifrata. */
public record UserProfileDTO(
        String username,
        String fullName,
        String birthDate,
        String email,
        Instant registrationDate,
        String role) {

    public static UserProfileDTO fromUser(User user) {
        return new UserProfileDTO(user.getUsername(), user.getFullName(), user.getBirthDate(), user.getEmail(),
                user.getRegistrationDate(), user.getRole());
    }
}
