package it.unipi.deepshelf.service;

import java.time.LocalDate;

import it.unipi.deepshelf.dto.AuthorCreateRequest;
import it.unipi.deepshelf.dto.AuthorDTO;
import it.unipi.deepshelf.model.mongodb.Author;
import it.unipi.deepshelf.model.mongodb.BookAuthor;
import it.unipi.deepshelf.repository.mongodb.AuthorRepository;
import org.springframework.stereotype.Service;

@Service
public class AuthorAdminService {

    private final AuthorRepository authorRepository;

    public AuthorAdminService(AuthorRepository authorRepository) {
        this.authorRepository = authorRepository;
    }

    public AuthorDTO addAuthor(AuthorCreateRequest request) {
        if (BookAuthor.UNKNOWN.equalsIgnoreCase(request.name())) {
            throw new InvalidDataException("«unknown» indica un autore non noto: non si aggiunge come autore");
        }
        if (request.born() != null && request.died() != null && request.died().isBefore(request.born())) {
            throw new InvalidDataException("La data di morte non può precedere la data di nascita");
        }

        Author author = new Author();
        author.setName(request.name());
        author.setGender(request.gender());
        author.setAbout(request.about());
        author.setBorn(toText(request.born()));
        author.setDied(toText(request.died()));
        author.setWebsite(request.website());
        author.setCountry(request.country());
        return AuthorDTO.fromAuthor(authorRepository.insert(author));
    }

    private static String toText(LocalDate date) {
        return date == null ? null : date.toString();
    }
}
