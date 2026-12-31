package it.unipi.deepshelf.service;

public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}