package it.unipi.deepshelf.service;

import it.unipi.deepshelf.dto.GenreDTO;
import it.unipi.deepshelf.model.mongodb.Genre;
import it.unipi.deepshelf.repository.mongodb.GenreRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
public class GenreAdminService {

    private final GenreRepository genreRepository;

    public GenreAdminService(GenreRepository genreRepository) {
        this.genreRepository = genreRepository;
    }

    public GenreDTO addGenre(GenreDTO request) {
        try {
            return new GenreDTO(genreRepository.insert(new Genre(request.name())).getName());
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("Il genere esiste già: " + request.name());
        }
    }
}
