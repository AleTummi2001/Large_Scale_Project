package it.unipi.deepshelf.controller;

import it.unipi.deepshelf.dto.BookSearchRequest;
import it.unipi.deepshelf.dto.BookSearchResult;
import it.unipi.deepshelf.service.BookSearchService;
import it.unipi.deepshelf.service.InvalidSearchException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/books")
public class BookController {

    private final BookSearchService bookSearchService;

    public BookController(BookSearchService bookSearchService) {
        this.bookSearchService = bookSearchService;
    }

    @GetMapping
    public BookSearchResult search(@ModelAttribute BookSearchRequest request) {
        return bookSearchService.search(request);
    }

    @ExceptionHandler(InvalidSearchException.class)
    public ProblemDetail handleInvalidSearch(InvalidSearchException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }
}
