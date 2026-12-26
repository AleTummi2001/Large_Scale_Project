package it.unipi.deepshelf.service;

public class InvalidUsernameException extends RuntimeException {

    public InvalidUsernameException() {
        super("Lo username non può essere vuoto né contenere spazi, due punti o graffe");
    }
}
