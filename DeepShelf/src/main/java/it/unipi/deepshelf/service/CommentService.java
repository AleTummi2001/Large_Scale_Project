package it.unipi.deepshelf.service;

import java.util.List;

import it.unipi.deepshelf.dto.CommentsResult;
import it.unipi.deepshelf.model.mongodb.Comment;
import it.unipi.deepshelf.repository.mongodb.BookRepository;
import org.springframework.stereotype.Service;

@Service
public class CommentService {

    public static final int PAGE_SIZE = 20;

    private final BookRepository bookRepository;

    public CommentService(BookRepository bookRepository) {
        this.bookRepository = bookRepository;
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
