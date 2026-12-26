package it.unipi.deepshelf.service;

public class InvalidOffsetException extends RuntimeException {

    public InvalidOffsetException() {
        super("L'offset non può essere negativo");
    }
}
