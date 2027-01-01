package it.unipi.deepshelf.service;

import java.util.List;
import java.util.Locale;

import it.unipi.deepshelf.dto.CommentsResult;
import it.unipi.deepshelf.model.mongodb.Comment;
import it.unipi.deepshelf.repository.mongodb.BookRepository;
import it.unipi.deepshelf.repository.mongodb.UserRepository;
import org.springframework.stereotype.Service;

@Service
public class CommentService {

    public static final int PAGE_SIZE = 20;

    private final BookRepository bookRepository;
    private final UserRepository userRepository;

    public CommentService(BookRepository bookRepository, UserRepository userRepository) {
        this.bookRepository = bookRepository;
        this.userRepository = userRepository;
    }

    public Comment addComment(String bookId, String username, String text) {
        String name = username.strip().toLowerCase(Locale.ROOT);
        if (!userRepository.existsByUsername(name)) {
            throw new NotFoundException("Utente non trovato");
        }
        Comment comment = new Comment(name, text.strip());
        if (!bookRepository.addComment(bookId, comment)) {
            throw new NotFoundException("Libro non trovato");
        }
        return comment;
    }

    public CommentsResult getComments(String bookId, int offset) {
        if (offset < 0) {
            throw new InvalidOffsetException();
        }
        List<Comment> found = bookRepository.findComments(bookId, offset, PAGE_SIZE + 1)
                .orElseThrow(() -> new NotFoundException("Libro non trovato"));
        return new CommentsResult(found.stream().limit(PAGE_SIZE).toList(), found.size() > PAGE_SIZE);
    }
}
