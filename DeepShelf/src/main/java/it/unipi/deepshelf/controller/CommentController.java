package it.unipi.deepshelf.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import it.unipi.deepshelf.dto.CommentCreateRequest;
import it.unipi.deepshelf.dto.CommentsResult;
import it.unipi.deepshelf.model.mongodb.Comment;
import it.unipi.deepshelf.service.CommentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/books/{bookId}/comments")
@Tag(name = "Commenti")
public class CommentController {

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @Operation(summary = "Commenti di un libro",
            description = "Restituisce 20 commenti per volta, dal più recente.")
    @ApiResponse(responseCode = "200", description = "Commenti del libro")
    @ApiResponse(responseCode = "400", description = "Offset non valido",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Libro non trovato",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping
    public CommentsResult getComments(
            @PathVariable String bookId,
            @Parameter(description = "Commenti da saltare: 20 per il primo show more, poi 40, 60...")
            @RequestParam(defaultValue = "0") int offset) {
        return commentService.getComments(bookId, offset);
    }

    @Operation(summary = "Commenta un libro",
            description = "Testo di al massimo 1000 caratteri. Chi lo scrive non può modificarlo né cancellarlo.")
    @ApiResponse(responseCode = "201", description = "Commento aggiunto")
    @ApiResponse(responseCode = "400", description = "Username o testo mancante, o testo troppo lungo",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "Utente o libro non trovato",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Comment addComment(@PathVariable String bookId, @Valid @RequestBody CommentCreateRequest request) {
        return commentService.addComment(bookId, request.username(), request.text());
    }
}
