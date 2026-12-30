package it.unipi.deepshelf.service;

public class InvalidCredentialsException extends RuntimeException {

    /** Il messaggio è lo stesso per username sbagliato e password sbagliata: non si rivela quale dei due. */
    public InvalidCredentialsException() {
        super("Username o password non corretti");
    }
}
