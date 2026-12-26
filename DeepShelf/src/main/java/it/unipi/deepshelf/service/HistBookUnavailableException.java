package it.unipi.deepshelf.service;

public class HistBookUnavailableException extends RuntimeException {

    public HistBookUnavailableException() {
        super("La cronologia non è disponibile in questo momento");
    }
}
