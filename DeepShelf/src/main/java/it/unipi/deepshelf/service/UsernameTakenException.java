package it.unipi.deepshelf.service;

public class UsernameTakenException extends RuntimeException {

    public UsernameTakenException(String username) {
        super("Lo username «" + username + "» è già in uso");
    }
}
