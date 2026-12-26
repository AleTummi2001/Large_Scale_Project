package it.unipi.deepshelf.service;

import it.unipi.deepshelf.dto.AuthorDTO;
import it.unipi.deepshelf.repository.mongodb.AuthorRepository;
import org.springframework.stereotype.Service;

@Service
public class AuthorService {

    private final AuthorRepository authorRepository;

    public AuthorService(AuthorRepository authorRepository) {
        this.authorRepository = authorRepository;
    }

    public AuthorDTO getAuthor(String authorId) {
        return authorRepository.findById(authorId)
                .map(AuthorDTO::fromAuthor)
                .orElseThrow(() -> new NotFoundException("Autore non trovato"));
    }
}
